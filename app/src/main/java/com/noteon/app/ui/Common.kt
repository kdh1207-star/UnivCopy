package com.noteon.app.ui

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

val Blue = Color(0xFF1F5AE0)

@Composable
fun NoteOnTheme(content: @Composable () -> Unit) {
    val dark = isSystemInDarkTheme()
    val scheme = if (dark) darkColorScheme(
        primary = Color(0xFF8DB0FF), onPrimary = Color(0xFF0A1F55),
        primaryContainer = Color(0xFF1C3A85), onPrimaryContainer = Color(0xFFDCE6FF),
        secondary = Color(0xFFFFC531), background = Color(0xFF111318), surface = Color(0xFF111318),
        surfaceVariant = Color(0xFF1D2028), surfaceContainer = Color(0xFF1A1D24),
    ) else lightColorScheme(
        primary = Blue, onPrimary = Color.White,
        primaryContainer = Color(0xFFDCE6FF), onPrimaryContainer = Color(0xFF0A1F55),
        secondary = Color(0xFFF5A524), background = Color.White, surface = Color.White,
        surfaceVariant = Color(0xFFF2F4F8), surfaceContainer = Color(0xFFF4F6FA),
    )
    MaterialTheme(colorScheme = scheme, content = content)
}

fun formatDate(ms: Long): String = SimpleDateFormat("M월 d일 HH:mm", Locale.KOREA).format(Date(ms))

fun toast(ctx: Context, msg: String) = Toast.makeText(ctx, msg, Toast.LENGTH_SHORT).show()

/** API 키가 없을 때: 질문을 Claude 앱(없으면 공유 메뉴)으로 넘긴다. 내 구독 플랜으로 답을 받는다. */
fun sendToClaudeApp(ctx: Context, text: String) {
    val send = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_TEXT, text)
    }
    try {
        ctx.startActivity(Intent(send).setPackage("com.anthropic.claude"))
    } catch (e: ActivityNotFoundException) {
        ctx.startActivity(Intent.createChooser(send, "질문 보내기"))
    }
}

/** 간단한 마크다운(제목, 목록, **굵게**)을 화면용 글로. */
@Composable
fun Markdown(text: String, modifier: Modifier = Modifier) {
    val primary = MaterialTheme.colorScheme.primary
    Column(modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        text.lines().forEach { raw ->
            val line = raw.trimEnd()
            when {
                line.isBlank() -> Spacer(Modifier.height(2.dp))
                line.startsWith("### ") -> Text(inline(line.drop(4)), fontWeight = FontWeight.Bold, fontSize = 17.sp)
                line.startsWith("## ") -> Text(inline(line.drop(3)), fontWeight = FontWeight.Bold, fontSize = 19.sp, color = primary, modifier = Modifier.padding(top = 8.dp))
                line.startsWith("# ") -> Text(inline(line.drop(2)), fontWeight = FontWeight.ExtraBold, fontSize = 23.sp, modifier = Modifier.padding(top = 6.dp))
                Regex("^\\s*[-*] ").containsMatchIn(line) -> {
                    val indent = line.takeWhile { it == ' ' }.length / 2
                    Row(Modifier.padding(start = (indent * 16).dp)) {
                        Text("•  ", color = primary, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                        Text(inline(line.trimStart().drop(2)), fontSize = 16.sp, lineHeight = 24.sp)
                    }
                }
                Regex("^\\s*\\d+\\. ").containsMatchIn(line) -> {
                    val t = line.trimStart()
                    val num = t.substringBefore(". ")
                    Row {
                        Text("$num.  ", color = primary, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                        Text(inline(t.substringAfter(". ")), fontSize = 16.sp, lineHeight = 24.sp)
                    }
                }
                else -> Text(inline(line), fontSize = 16.sp, lineHeight = 25.sp)
            }
        }
    }
}

private fun inline(s: String): AnnotatedString = buildAnnotatedString {
    val parts = s.split("**")
    parts.forEachIndexed { i, p -> if (i % 2 == 1) withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append(p) } else append(p) }
}

/** AI 결과가 아직 없을 때 보여 주는 안내와 만들기 버튼. */
@Composable
fun EmptyAi(title: String, body: String, busy: Boolean, error: String?, button: String, onMake: () -> Unit) {
    Column(
        Modifier.fillMaxSize().padding(28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(title, fontSize = 22.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
        Spacer(Modifier.height(8.dp))
        Text(body, fontSize = 16.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
        Spacer(Modifier.height(20.dp))
        if (busy) {
            CircularProgressIndicator(Modifier.size(36.dp))
            Spacer(Modifier.height(10.dp))
            Text("Claude가 만드는 중입니다. 다른 화면에 가도 계속됩니다.", fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
        } else {
            Button(onClick = onMake, modifier = Modifier.height(48.dp)) { Text(button, fontSize = 16.sp) }
        }
        if (error != null) {
            Spacer(Modifier.height(12.dp))
            Text(error, color = MaterialTheme.colorScheme.error, fontSize = 14.sp, textAlign = TextAlign.Center)
        }
    }
}

/** 결과 화면 위쪽의 "다시 만들기" 줄. */
@Composable
fun RegenRow(busy: Boolean, error: String?, label: String = "다시 만들기", onClick: () -> Unit) {
    Column(Modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End, verticalAlignment = Alignment.CenterVertically) {
            if (busy) {
                CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                Text("  만드는 중…", fontSize = 14.sp)
            } else OutlinedButton(onClick = onClick) { Text(label) }
        }
        if (error != null) Text(error, color = MaterialTheme.colorScheme.error, fontSize = 14.sp)
    }
}
