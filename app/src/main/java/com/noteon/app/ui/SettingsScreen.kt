package com.noteon.app.ui

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.noteon.app.Nav
import com.noteon.app.ai.ClaudeClient
import com.noteon.app.data.Store
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen() {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var key by remember { mutableStateOf(Store.apiKey) }
    var model by remember { mutableStateOf(Store.model) }
    var show by remember { mutableStateOf(false) }

    val export = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) scope.launch {
            runCatching { Store.exportBackup(ctx, uri) }.onSuccess { toast(ctx, "백업을 저장했습니다") }.onFailure { toast(ctx, "백업하지 못했습니다") }
        }
    }
    val import = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) scope.launch {
            runCatching { Store.importBackup(ctx, uri) }.onSuccess { toast(ctx, "자료 ${it}개를 불러왔습니다") }.onFailure { toast(ctx, "백업 파일을 읽지 못했습니다") }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("설정", fontWeight = FontWeight.Bold) },
                navigationIcon = { IconButton(onClick = { Nav.back() }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "뒤로") } },
            )
        },
    ) { pad ->
        Column(
            Modifier.fillMaxSize().padding(pad).verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Card {
                Text("Claude 연결", fontSize = 19.sp, fontWeight = FontWeight.Bold)
                Text(
                    "API 키를 넣으면 요약, 정리 노트, 퀴즈, 플래시카드, 마인드맵, AI 튜터, 즉석 질문이 앱 안에서 바로 동작합니다. API 사용량만큼 Anthropic에 요금이 나갑니다.",
                    fontSize = 15.sp, lineHeight = 22.sp,
                )
                Text(
                    "키가 없으면 질문은 폰의 Claude 앱으로 넘어가서 내 구독 플랜으로 답을 받습니다. 이 경우 요약·퀴즈 같은 자동 생성 기능은 쓸 수 없습니다.",
                    fontSize = 14.sp, lineHeight = 21.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OutlinedTextField(
                    key, { key = it }, Modifier.fillMaxWidth(),
                    label = { Text("API 키 (sk-ant-…)") }, singleLine = true,
                    visualTransformation = if (show) VisualTransformation.None else PasswordVisualTransformation(),
                    trailingIcon = { TextButton(onClick = { show = !show }) { Text(if (show) "숨기기" else "보기") } },
                )
                OutlinedTextField(model, { model = it }, Modifier.fillMaxWidth(), label = { Text("모델") }, singleLine = true)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = { Store.saveApiKey(key); Store.saveModel(model); model = Store.model; toast(ctx, "저장했습니다") }) { Text("저장") }
                    OutlinedButton(onClick = { model = ClaudeClient.DEFAULT_MODEL }) { Text("기본 모델로") }
                }
                TextButton(onClick = { runCatching { ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://console.anthropic.com/settings/keys"))) } }) {
                    Text("API 키 발급받기 (console.anthropic.com)")
                }
                Text("키는 이 폰의 앱 전용 저장공간에만 저장되고 Anthropic 외에는 보내지 않습니다.", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }

            Card {
                Text("백업", fontSize = 19.sp, fontWeight = FontWeight.Bold)
                Text("모든 과목, 메모, PDF, AI 결과를 파일 하나로 저장하거나 불러옵니다. 폰을 바꿀 때 쓰세요.", fontSize = 15.sp, lineHeight = 22.sp)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = { export.launch("노트온-백업-" + SimpleDateFormat("yyyyMMdd", Locale.KOREA).format(Date()) + ".json") }) { Text("백업 저장") }
                    OutlinedButton(onClick = { import.launch(arrayOf("application/json", "*/*")) }) { Text("백업 불러오기") }
                }
            }

            Text(
                "과목 ${Store.library.subjects.size}개 · 자료 ${Store.library.materials.size}개",
                fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun Card(content: @Composable () -> Unit) {
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(MaterialTheme.colorScheme.surfaceVariant).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) { content() }
}
