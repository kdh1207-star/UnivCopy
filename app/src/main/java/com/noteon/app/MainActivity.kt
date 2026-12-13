package com.noteon.app

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import com.noteon.app.data.Store
import com.noteon.app.ui.HomeScreen
import com.noteon.app.ui.LectureScreen
import com.noteon.app.ui.MaterialScreen
import com.noteon.app.ui.NoteOnTheme
import com.noteon.app.ui.SettingsScreen
import com.noteon.app.ui.SubjectScreen

sealed interface Screen {
    data object Home : Screen
    data class Subject(val id: String) : Screen
    data class Material(val id: String) : Screen
    data class Lecture(val subjectId: String) : Screen
    data object Settings : Screen
}

/** 다른 앱에서 공유받은 것. */
sealed interface Shared {
    data class Pdf(val uri: Uri, val name: String) : Shared
    data class Text(val text: String, val subject: String?) : Shared
}

object Nav {
    val stack = mutableStateListOf<Screen>(Screen.Home)
    val shared = mutableStateOf<Shared?>(null)
    fun go(s: Screen) { stack.add(s) }
    fun back() { if (stack.size > 1) stack.removeAt(stack.lastIndex) }
    /** 지금 화면을 바꾼다(예: 받아쓰기를 끝내고 자료 화면으로). */
    fun replace(s: Screen) { stack[stack.lastIndex] = s }
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        Store.init(applicationContext)
        handleShare(intent)
        setContent {
            NoteOnTheme {
                Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) { App() }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleShare(intent)
    }

    private fun handleShare(intent: Intent?) {
        if (intent?.action != Intent.ACTION_SEND) return
        if (intent.type == "application/pdf") {
            val uri = if (Build.VERSION.SDK_INT >= 33) intent.getParcelableExtra(Intent.EXTRA_STREAM, Uri::class.java)
            else @Suppress("DEPRECATION") intent.getParcelableExtra(Intent.EXTRA_STREAM)
            if (uri != null) {
                val name = uri.lastPathSegment?.substringAfterLast('/')?.removeSuffix(".pdf") ?: "PDF"
                Nav.shared.value = Shared.Pdf(uri, name)
            }
        } else {
            val text = intent.getStringExtra(Intent.EXTRA_TEXT) ?: return
            Nav.shared.value = Shared.Text(text, intent.getStringExtra(Intent.EXTRA_SUBJECT))
        }
        while (Nav.stack.size > 1) Nav.back()
    }
}

@Composable
fun App() {
    BackHandler(enabled = Nav.stack.size > 1) { Nav.back() }
    when (val s = Nav.stack.last()) {
        Screen.Home -> HomeScreen()
        is Screen.Subject -> SubjectScreen(s.id)
        is Screen.Material -> MaterialScreen(s.id)
        is Screen.Lecture -> LectureScreen(s.subjectId)
        Screen.Settings -> SettingsScreen()
    }
}
