package com.noteon.app.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.ParcelFileDescriptor
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.noteon.app.Nav
import com.noteon.app.ai.ClaudeError
import com.noteon.app.ai.StudyAi
import com.noteon.app.data.Kind
import com.noteon.app.data.Material
import com.noteon.app.data.Store
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

private val Tabs = listOf("노트", "요약", "핵심 정리", "퀴즈", "플래시카드", "마인드맵", "AI 튜터")

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MaterialScreen(id: String) {
    val m = Store.material(id)
    if (m == null) {
        LaunchedEffect(Unit) { Nav.back() }
        return
    }
    var tab by rememberSaveable(id) { mutableIntStateOf(0) }
    var menu by remember { mutableStateOf(false) }
    var actions by remember { mutableStateOf(false) }
    var asking by remember { mutableStateOf(false) }
    val handle = remember(id) { EditorHandle() }
    val subject = Store.library.subjects.find { it.id == m.subjectId }

    Scaffold(
        topBar = {
            Column {
                TopAppBar(
                    title = {
                        Column {
                            Text(m.title.ifBlank { "제목 없음" }, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text("${subject?.name ?: ""} · ${m.kind.label}", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    },
                    navigationIcon = { IconButton(onClick = { Nav.back() }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "뒤로") } },
                    actions = {
                        Box {
                            IconButton(onClick = { menu = true }) { Icon(Icons.Filled.MoreVert, "자료 메뉴") }
                            DropdownMenu(menu, { menu = false }) {
                                DropdownMenuItem(text = { Text("이름 바꾸기·이동·삭제") }, onClick = { menu = false; actions = true })
                            }
                        }
                    },
                )
                ScrollableTabRow(selectedTabIndex = tab, edgePadding = 8.dp) {
                    Tabs.forEachIndexed { i, t -> Tab(selected = tab == i, onClick = { tab = i }, text = { Text(t, fontSize = 15.sp) }) }
                }
            }
        },
    ) { pad ->
        Box(Modifier.fillMaxSize().padding(pad).imePadding()) {
            when (tab) {
                0 -> SourceTab(m, handle) { asking = true }
                1 -> TextResult(m, "summary", m.ai.summary, "요약", "자료 전체를 세 줄 요약과 주제별 요약으로 정리합니다.", "요약 만들기") { StudyAi.summarize(m) }
                2 -> TextResult(m, "keyNotes", m.ai.keyNotes, "핵심 개념 정리 노트", "개념별 정의, 헷갈리는 점, 시험 포인트, 꼭 외울 용어를 정리합니다.", "정리 노트 만들기") { StudyAi.keyNotes(m) }
                3 -> QuizTab(m)
                4 -> CardsTab(m)
                5 -> MindmapTab(m)
                6 -> TutorTab(m)
            }
        }
    }

    if (actions) MaterialActions(m) { actions = false }
    if (asking) AskSheet(m, handle) { asking = false }
}

// ---------------- 노트(원본) ----------------

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SourceTab(m: Material, handle: EditorHandle, onAsk: () -> Unit) {
    val ctx = LocalContext.current
    var showPdf by rememberSaveable(m.id) { mutableStateOf(m.pdfFile != null) }
    Column(Modifier.fillMaxSize()) {
        if (m.pdfFile != null) {
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)) {
                SegmentedButton(showPdf, { showPdf = true }, SegmentedButtonDefaults.itemShape(0, 2)) { Text("PDF") }
                SegmentedButton(!showPdf, { showPdf = false }, SegmentedButtonDefaults.itemShape(1, 2)) { Text("내 메모") }
            }
        }
        if (m.youtubeUrl != null) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp).clip(RoundedCornerShape(12.dp))
                    .background(Color(0xFFE5484D)).clickable {
                        runCatching { ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(m.youtubeUrl))) }
                    }.padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("▶  ", color = Color.White, fontSize = 18.sp)
                Column(Modifier.weight(1f)) {
                    Text("유튜브에서 영상 열기", color = Color.White, fontWeight = FontWeight.Bold)
                    Text(m.youtubeUrl, color = Color.White.copy(alpha = 0.85f), fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
        if (m.pdfFile != null && showPdf) {
            PdfPages(Store.pdfFile(m.pdfFile), Modifier.weight(1f))
            Row(Modifier.fillMaxWidth().padding(12.dp), horizontalArrangement = Arrangement.End) {
                Button(onClick = { showPdf = false; onAsk() }) { Text("✦ 이 PDF에 대해 Claude에게 질문") }
            }
        } else {
            NoteEditor(
                initial = m.doc,
                onSave = { Store.saveDoc(m.id, it) },
                handle = handle,
                onAsk = onAsk,
                modifier = Modifier.weight(1f),
                placeholder = when (m.kind) {
                    Kind.YOUTUBE -> "영상 자막(스크립트)을 붙여넣거나 필기를 쓰세요"
                    Kind.PDF -> "PDF를 보며 메모를 쓰세요"
                    Kind.LECTURE -> "받아쓴 내용을 고치거나 덧붙이세요"
                    Kind.NOTE -> "여기에 메모를 쓰세요"
                },
            )
        }
    }
}

/** PDF 쪽을 그림으로 그려 세로로 보여 준다. */
@Composable
private fun PdfPages(file: File, modifier: Modifier) {
    val ctx = LocalContext.current
    val width = remember { ctx.resources.displayMetrics.widthPixels.coerceAtMost(1600) }
    val renderer by produceState<PdfRenderer?>(null, file) {
        value = withContext(Dispatchers.IO) {
            runCatching { PdfRenderer(ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)) }.getOrNull()
        }
    }
    val r = renderer
    if (r == null) {
        Box(modifier.fillMaxWidth(), contentAlignment = Alignment.Center) { Text("PDF를 여는 중이거나 열 수 없습니다.") }
        return
    }
    androidx.compose.runtime.DisposableEffect(r) { onDispose { r.close() } }
    val lock = remember(r) { Any() }
    LazyColumn(
        modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surfaceVariant),
        contentPadding = PaddingValues(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        items(r.pageCount) { i ->
            val bmp by produceState<Bitmap?>(null, i) {
                value = withContext(Dispatchers.IO) {
                    runCatching {
                        synchronized(lock) {
                            r.openPage(i).use { p ->
                                val h = (width.toFloat() * p.height / p.width).toInt()
                                Bitmap.createBitmap(width, h, Bitmap.Config.ARGB_8888).also {
                                    it.eraseColor(android.graphics.Color.WHITE)
                                    p.render(it, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                                }
                            }
                        }
                    }.getOrNull()
                }
            }
            val b = bmp
            if (b != null) Image(b.asImageBitmap(), "${i + 1}쪽", Modifier.fillMaxWidth().clip(RoundedCornerShape(6.dp)), contentScale = ContentScale.FillWidth)
            else Box(Modifier.fillMaxWidth().aspectRatio(0.707f).background(Color.White))
        }
    }
}

// ---------------- 요약 / 정리 노트 ----------------

@Composable
private fun TextResult(m: Material, what: String, text: String?, title: String, body: String, button: String, make: () -> Unit) {
    val k = StudyAi.key(m, what)
    val busy = Store.busy[k] == true
    val live = StudyAi.live[k]
    val err = Store.errors[k]
    if (text == null && live == null) {
        EmptyAi(title, body, busy, err, button, make)
        return
    }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(18.dp)) {
        RegenRow(busy, err, onClick = make)
        Spacer(Modifier.height(8.dp))
        SelectionContainer { Markdown(live ?: text ?: "") }
        Spacer(Modifier.height(40.dp))
    }
}

// ---------------- 즉석 질문 ----------------

private val QuickPrompts = listOf("쉽게 설명해줘", "핵심만 요약해줘", "예시를 들어줘", "시험 문제로 내줘", "틀린 내용 있어?")

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AskSheet(m: Material, handle: EditorHandle, close: () -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val selection = remember { handle.selectedText() }
    val noteText = remember { handle.view?.let { handle.fullText() } ?: m.doc.text }
    var question by remember { mutableStateOf("") }
    var answer by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    var job by remember { mutableStateOf<Job?>(null) }
    var running by remember { mutableStateOf(false) }
    val hasKey = StudyAi.hasKey()

    fun ask(q: String) {
        if (q.isBlank()) return
        question = q
        answer = ""
        error = null
        if (!hasKey) {
            val text = buildString {
                append("[${m.title}] 노트를 공부하다가 질문이 있어.\n\n")
                if (selection.isNotBlank()) append("선택한 부분:\n$selection\n\n") else if (noteText.isNotBlank()) append("노트 내용:\n${noteText.take(6000)}\n\n")
                append("질문: $q")
            }
            sendToClaudeApp(ctx, text)
            close()
            return
        }
        running = true
        job = scope.launch {
            try {
                // PDF 자료는 원본까지 보내야 해서 튜터 경로를 쓴다.
                if (m.pdfFile != null && selection.isBlank()) {
                    val src = withContext(Dispatchers.IO) { StudyAi.sourceOf(m) }
                    withContext(Dispatchers.IO) {
                        com.noteon.app.ai.ClaudeClient(Store.apiKey, Store.model).chat(
                            "너는 대학생의 공부를 돕는 학습 도우미다. 한국어로 핵심부터 짧고 정확하게 답한다. 서식은 '- ' 목록과 **굵게**만 쓴다.",
                            src, listOf(com.noteon.app.ai.Turn("user", q)),
                        ) { answer = it }
                    }
                } else {
                    withContext(Dispatchers.IO) { StudyAi.quickAsk(m.title, noteText, selection, q) { answer = it } }
                }
            } catch (e: ClaudeError) {
                error = e.message
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                error = e.message ?: "오류가 났습니다."
            } finally {
                running = false
            }
        }
    }

    ModalBottomSheet(onDismissRequest = { job?.cancel(); close() }, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(
            Modifier.fillMaxWidth().heightIn(max = 640.dp).verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp).padding(bottom = 18.dp).navigationBarsPadding().imePadding(),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text("✦ Claude에게 질문", fontSize = 20.sp, fontWeight = FontWeight.Bold)
            Text(
                when {
                    selection.isNotBlank() -> "선택한 부분을 바탕으로 답합니다."
                    m.pdfFile != null -> "PDF와 메모 전체를 바탕으로 답합니다."
                    else -> "노트 전체를 바탕으로 답합니다. 특정 부분을 물으려면 글을 길게 눌러 선택한 뒤 여세요."
                },
                fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (selection.isNotBlank()) {
                Text(
                    selection, maxLines = 5, overflow = TextOverflow.Ellipsis, fontSize = 15.sp,
                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(MaterialTheme.colorScheme.surfaceVariant).padding(12.dp),
                )
            }
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                QuickPrompts.forEach { p -> AssistChip(onClick = { ask(p) }, label = { Text(p) }, enabled = !running) }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    question, { question = it }, Modifier.weight(1f),
                    placeholder = { Text("궁금한 것을 물어보세요") }, maxLines = 4,
                )
                Spacer(Modifier.padding(4.dp))
                FilledIconButton(onClick = { ask(question) }, enabled = question.isNotBlank() && !running) {
                    Icon(Icons.AutoMirrored.Filled.Send, "보내기")
                }
            }
            if (!hasKey) Text(
                "API 키가 없어서 질문을 Claude 앱으로 보냅니다(내 구독 플랜 사용). 앱 안에서 바로 답을 받으려면 설정에서 API 키를 넣으세요.",
                fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (running && answer.isEmpty()) Row(verticalAlignment = Alignment.CenterVertically) {
                CircularProgressIndicator(Modifier.height(20.dp), strokeWidth = 2.dp); Text("  생각하는 중…")
            }
            error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            if (answer.isNotEmpty()) {
                Column(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)).padding(14.dp)
                ) { SelectionContainer { Markdown(answer) } }
                if (!running) Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (handle.view != null) OutlinedButton(onClick = { handle.append("Q. ${question}\n${answer}"); toast(ctx, "노트 끝에 붙였습니다"); close() }) { Text("노트에 붙이기") }
                    OutlinedButton(onClick = { copy(ctx, answer) }) { Text("복사") }
                }
            }
        }
    }
}

fun copy(ctx: Context, text: String) {
    (ctx.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager).setPrimaryClip(ClipData.newPlainText("답변", text))
    toast(ctx, "복사했습니다")
}

// ---------------- AI 튜터 ----------------

@Composable
private fun TutorTab(m: Material) {
    val ctx = LocalContext.current
    val k = StudyAi.key(m, "chat")
    val busy = Store.busy[k] == true
    val live = StudyAi.live[k]
    val err = Store.errors[k]
    var input by remember { mutableStateOf("") }
    val list = rememberLazyListState()
    val chat = m.ai.chat
    LaunchedEffect(chat.size, live?.length) { if (chat.isNotEmpty() || live != null) list.animateScrollToItem(chat.size + 1) }

    Column(Modifier.fillMaxSize()) {
        LazyColumn(Modifier.weight(1f).fillMaxWidth(), state = list, contentPadding = PaddingValues(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            item {
                Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(MaterialTheme.colorScheme.surfaceVariant).padding(14.dp)) {
                    Text("AI 튜터", fontWeight = FontWeight.Bold, fontSize = 17.sp)
                    Text("이 자료를 읽은 튜터에게 개념, 문제 풀이, 헷갈리는 부분을 물어보세요. 대화는 이 자료에 저장됩니다.", fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    if (chat.isNotEmpty()) TextButton(onClick = { Store.updateAi(m.id) { it.copy(chat = emptyList()) } }) { Text("대화 지우기") }
                }
            }
            items(chat) { msg -> Bubble(msg.role == "user", msg.text) }
            item {
                if (live != null) Bubble(false, live)
                else if (busy) Row(verticalAlignment = Alignment.CenterVertically) { CircularProgressIndicator(Modifier.height(20.dp), strokeWidth = 2.dp); Text("  생각하는 중…") }
                err?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            }
        }
        Row(Modifier.fillMaxWidth().padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(input, { input = it }, Modifier.weight(1f), placeholder = { Text("튜터에게 질문") }, maxLines = 4)
            Spacer(Modifier.padding(4.dp))
            FilledIconButton(
                onClick = {
                    val q = input.trim()
                    if (!StudyAi.hasKey()) {
                        sendToClaudeApp(ctx, "[${m.title}] 자료를 공부 중이야.\n\n자료 내용:\n${m.doc.text.take(6000)}\n\n질문: $q")
                    } else StudyAi.askTutor(m, q)
                    input = ""
                },
                enabled = input.isNotBlank() && !busy,
            ) { Icon(Icons.AutoMirrored.Filled.Send, "보내기") }
        }
    }
}

@Composable
private fun Bubble(mine: Boolean, text: String) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = if (mine) Arrangement.End else Arrangement.Start) {
        Box(
            Modifier.fillMaxWidth(if (mine) 0.85f else 1f).clip(RoundedCornerShape(16.dp))
                .background(if (mine) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant)
                .padding(12.dp)
        ) {
            if (mine) Text(text, color = MaterialTheme.colorScheme.onPrimary, fontSize = 16.sp)
            else SelectionContainer { Markdown(text) }
        }
    }
}
