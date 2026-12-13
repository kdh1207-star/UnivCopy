package com.noteon.app.ui

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.noteon.app.Nav
import com.noteon.app.Screen
import com.noteon.app.data.Kind
import com.noteon.app.data.RichDoc
import com.noteon.app.data.Store
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * 강의 받아쓰기. 폰의 음성 인식으로 말을 실시간으로 글로 바꾼다.
 * 인식기는 문장 단위로 끝나므로 끝날 때마다 다시 시작해 계속 듣는다.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LectureScreen(subjectId: String) {
    val ctx = LocalContext.current
    var title by remember { mutableStateOf("강의 " + SimpleDateFormat("M/d HH:mm", Locale.KOREA).format(Date())) }
    var finalText by remember { mutableStateOf("") }
    var partial by remember { mutableStateOf("") }
    var listening by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf("시작을 누르면 받아쓰기를 시작합니다.") }
    var startedAt by remember { mutableLongStateOf(0L) }
    var elapsed by remember { mutableLongStateOf(0L) }
    var granted by remember { mutableStateOf(ContextCompat.checkSelfPermission(ctx, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) }
    val available = remember { SpeechRecognizer.isRecognitionAvailable(ctx) }
    val scroll = rememberScrollState()

    val recognizer = remember { if (available) SpeechRecognizer.createSpeechRecognizer(ctx) else null }
    val intent = remember {
        Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "ko-KR")
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, 4000L)
            putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS, 4000L)
        }
    }
    val listeningRef = remember { booleanArrayOf(false) }

    fun startOnce() = runCatching { recognizer?.startListening(intent) }

    DisposableEffect(recognizer) {
        recognizer?.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(p: Bundle?) { status = "듣는 중…" }
            override fun onBeginningOfSpeech() {}
            override fun onRmsChanged(v: Float) {}
            override fun onBufferReceived(b: ByteArray?) {}
            override fun onEndOfSpeech() {}
            override fun onEvent(t: Int, p: Bundle?) {}
            override fun onPartialResults(r: Bundle?) {
                partial = r?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull() ?: partial
            }
            override fun onResults(r: Bundle?) {
                val text = r?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull().orEmpty().trim()
                if (text.isNotEmpty()) finalText = (if (finalText.isEmpty()) "" else "$finalText ") + text.endSentence()
                partial = ""
                if (listeningRef[0]) startOnce()
            }
            override fun onError(code: Int) {
                partial = ""
                when (code) {
                    SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> { listeningRef[0] = false; listening = false; status = "마이크 권한이 필요합니다." }
                    SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT -> status = "네트워크가 불안정합니다. 계속 시도하는 중…"
                    else -> {}
                }
                // 말이 없거나 인식기가 바쁠 때는 잠깐 쉬었다가 다시 듣는다.
                if (listeningRef[0]) android.os.Handler(android.os.Looper.getMainLooper()).postDelayed({ if (listeningRef[0]) startOnce() }, 300)
            }
        })
        val activity = ctx as? ComponentActivity
        onDispose {
            listeningRef[0] = false
            recognizer?.destroy()
            activity?.window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }

    LaunchedEffect(listening) {
        val w = (ctx as? ComponentActivity)?.window
        if (listening) w?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON) else w?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        while (listening) {
            elapsed = System.currentTimeMillis() - startedAt
            delay(1000)
        }
    }
    LaunchedEffect(finalText, partial) { scroll.animateScrollTo(scroll.maxValue) }

    val askMic = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        granted = ok
        if (!ok) status = "마이크 권한이 없어 받아쓸 수 없습니다."
    }

    fun toggle() {
        if (!granted) { askMic.launch(Manifest.permission.RECORD_AUDIO); return }
        if (listening) {
            listening = false; listeningRef[0] = false
            recognizer?.stopListening()
            status = "멈췄습니다. 다시 시작하거나 저장하세요."
        } else {
            if (startedAt == 0L || elapsed == 0L) startedAt = System.currentTimeMillis() else startedAt = System.currentTimeMillis() - elapsed
            listening = true; listeningRef[0] = true
            startOnce()
        }
    }

    fun save() {
        listeningRef[0] = false; listening = false
        recognizer?.cancel()
        val body = (finalText + if (partial.isNotBlank()) " $partial" else "").trim()
        val m = Store.addMaterial(subjectId, Kind.LECTURE, title.ifBlank { "강의" }, RichDoc(paragraphs(body)))
        Nav.replace(Screen.Material(m.id))
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("강의 받아쓰기", fontWeight = FontWeight.Bold) },
                navigationIcon = { IconButton(onClick = { Nav.back() }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "뒤로") } },
            )
        },
    ) { pad ->
        Column(Modifier.fillMaxSize().padding(pad).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            OutlinedTextField(title, { title = it }, label = { Text("제목") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            if (!available) {
                Text("이 폰에서 음성 인식을 쓸 수 없습니다. 설정 > 일반 > 음성 입력에서 Google 또는 삼성 음성 인식을 켜 주세요.", color = MaterialTheme.colorScheme.error)
            }
            Box(
                Modifier.weight(1f).fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(MaterialTheme.colorScheme.surfaceVariant).padding(16.dp)
            ) {
                Column(Modifier.verticalScroll(scroll)) {
                    if (finalText.isEmpty() && partial.isEmpty()) Text("받아쓴 내용이 여기에 나옵니다.", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 16.sp)
                    Text(finalText, fontSize = 17.sp, lineHeight = 27.sp)
                    if (partial.isNotEmpty()) Text(partial, fontSize = 17.sp, lineHeight = 27.sp, color = MaterialTheme.colorScheme.primary)
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (listening) Box(Modifier.size(12.dp).clip(CircleShape).background(Color(0xFFE5484D)))
                Text("  ${clock(elapsed)}   $status", fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Text("화면을 켠 채로 두세요. 폰의 음성 인식 엔진을 쓰므로 인터넷 연결이 필요할 수 있습니다. 녹음 파일은 저장되지 않고 글만 남습니다.", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Button(
                    onClick = { toggle() }, enabled = available, modifier = Modifier.weight(1f).height(54.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = if (listening) Color(0xFFE5484D) else MaterialTheme.colorScheme.primary),
                ) { Text(if (listening) "멈추기" else if (finalText.isEmpty()) "받아쓰기 시작" else "이어서 받아쓰기", fontSize = 17.sp) }
                OutlinedButton(onClick = { save() }, enabled = finalText.isNotBlank() || partial.isNotBlank(), modifier = Modifier.height(54.dp)) { Text("저장", fontSize = 17.sp) }
            }
            Spacer(Modifier.height(4.dp))
        }
    }
}

private fun String.endSentence(): String = if (lastOrNull() in listOf('.', '?', '!')) this else "$this."

/** 받아쓴 글을 대여섯 문장마다 문단으로 나눈다. */
private fun paragraphs(text: String): String {
    val sentences = text.split(Regex("(?<=[.?!])\\s+"))
    return sentences.chunked(5).joinToString("\n\n") { it.joinToString(" ") }
}

private fun clock(ms: Long): String {
    val s = ms / 1000
    return "%02d:%02d:%02d".format(s / 3600, (s / 60) % 60, s % 60)
}
