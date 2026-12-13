package com.noteon.app.ui

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.noteon.app.Nav
import com.noteon.app.Screen
import com.noteon.app.Shared
import com.noteon.app.data.Kind
import com.noteon.app.data.Material
import com.noteon.app.data.RichDoc
import com.noteon.app.data.Store
import com.noteon.app.data.Subject
import com.noteon.app.data.SubjectColors
import kotlinx.coroutines.launch

// ======================= 홈 =======================

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen() {
    val lib = Store.library
    var query by remember { mutableStateOf("") }
    var addSubject by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("노트온", fontWeight = FontWeight.ExtraBold, fontSize = 26.sp) },
                actions = { IconButton(onClick = { Nav.go(Screen.Settings) }) { Icon(Icons.Filled.Settings, "설정") } },
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(onClick = { addSubject = true }, icon = { Icon(Icons.Filled.Add, null) }, text = { Text("과목 추가") })
        },
    ) { pad ->
        LazyColumn(
            Modifier.fillMaxSize().padding(pad),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item {
                OutlinedTextField(
                    value = query, onValueChange = { query = it },
                    modifier = Modifier.fillMaxWidth(),
                    placeholder = { Text("모든 노트에서 검색") },
                    leadingIcon = { Icon(Icons.Filled.Search, null) },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                )
            }
            if (query.isNotBlank()) {
                val q = query.trim()
                val hits = lib.materials.filter { it.title.contains(q, true) || it.doc.text.contains(q, true) }
                item { SectionTitle("검색 결과 ${hits.size}개") }
                items(hits, key = { it.id }) { m -> MaterialRow(m, lib.subjects.find { it.id == m.subjectId }, snippetFor = q) }
                return@LazyColumn
            }

            if (lib.subjects.isEmpty()) {
                item { Welcome { addSubject = true } }
            } else {
                item { SectionTitle("과목") }
                items(lib.subjects.chunked(2)) { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        row.forEach { s -> SubjectCard(s, lib.materials.count { it.subjectId == s.id }, Modifier.weight(1f)) }
                        if (row.size == 1) Spacer(Modifier.weight(1f))
                    }
                }
                val recent = lib.materials.sortedByDescending { it.updatedAt }.take(8)
                if (recent.isNotEmpty()) {
                    item { SectionTitle("최근 자료") }
                    items(recent, key = { "r" + it.id }) { m -> MaterialRow(m, lib.subjects.find { it.id == m.subjectId }) }
                }
            }
        }
    }

    if (addSubject) NameDialog("새 과목", "예: 일반화학", "") { name ->
        addSubject = false
        if (name != null && name.isNotBlank()) Store.addSubject(name)
    }
    SharedImport()
}

@Composable
private fun Welcome(onAdd: () -> Unit) {
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(MaterialTheme.colorScheme.primary).padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text("과목을 만들고 자료를 모아 보세요", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold)
        Text(
            "강의 PDF, 직접 쓴 메모, 수업 받아쓰기, 유튜브 강의를 과목별로 모으면 Claude가 요약, 핵심 정리, 퀴즈, 플래시카드, 마인드맵을 만들어 주고 튜터처럼 질문에 답해 줍니다.",
            color = Color.White.copy(alpha = 0.92f), fontSize = 16.sp, lineHeight = 24.sp,
        )
        TextButton(onClick = onAdd) { Text("+ 첫 과목 만들기", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold) }
    }
}

@Composable
fun SectionTitle(t: String) = Text(t, fontSize = 18.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 14.dp, bottom = 2.dp))

@Composable
private fun SubjectCard(s: Subject, count: Int, modifier: Modifier) {
    Column(
        modifier.height(110.dp).clip(RoundedCornerShape(18.dp)).background(Color(s.color))
            .clickable { Nav.go(Screen.Subject(s.id)) }.padding(16.dp),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(s.name, color = Color.White, fontSize = 19.sp, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
        Text("자료 ${count}개", color = Color.White.copy(alpha = 0.85f), fontSize = 14.sp)
    }
}

/** 자료 한 줄. 종류, 제목, AI 결과 표시. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun MaterialRow(m: Material, subject: Subject?, snippetFor: String? = null, onLongPress: (() -> Unit)? = null) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .combinedClickable(onClick = { Nav.go(Screen.Material(m.id)) }, onLongClick = onLongPress)
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier.size(44.dp).clip(RoundedCornerShape(12.dp)).background(Color(subject?.color ?: 0xFF888888)),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                when (m.kind) { Kind.NOTE -> "메모"; Kind.PDF -> "PDF"; Kind.LECTURE -> "강의"; Kind.YOUTUBE -> "영상" },
                color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold,
            )
        }
        Column(Modifier.weight(1f).padding(start = 12.dp)) {
            Text(m.title.ifBlank { "제목 없음" }, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            val sub = if (snippetFor != null) snippet(m.doc.text, snippetFor) else listOfNotNull(
                subject?.name,
                formatDate(m.updatedAt),
                aiBadges(m).takeIf { it.isNotEmpty() },
            ).joinToString(" · ")
            Text(sub, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
    }
}

private fun aiBadges(m: Material) = listOfNotNull(
    "요약".takeIf { m.ai.summary != null },
    "퀴즈".takeIf { m.ai.quiz != null },
    "카드".takeIf { m.ai.cards != null },
    "마인드맵".takeIf { m.ai.mindmap != null },
).joinToString(" ")

private fun snippet(text: String, q: String): String {
    val i = text.indexOf(q, ignoreCase = true)
    if (i < 0) return text.take(80)
    val s = (i - 30).coerceAtLeast(0)
    return (if (s > 0) "…" else "") + text.substring(s, (i + q.length + 50).coerceAtMost(text.length)).replace('\n', ' ')
}

@Composable
fun NameDialog(title: String, hint: String, initial: String, done: (String?) -> Unit) {
    var v by remember { mutableStateOf(initial) }
    AlertDialog(
        onDismissRequest = { done(null) },
        title = { Text(title) },
        text = { OutlinedTextField(v, { v = it }, placeholder = { Text(hint) }, singleLine = true, modifier = Modifier.fillMaxWidth()) },
        confirmButton = { TextButton(onClick = { done(v) }, enabled = v.isNotBlank()) { Text("확인") } },
        dismissButton = { TextButton(onClick = { done(null) }) { Text("취소") } },
    )
}

/** 공유받은 PDF/글을 어느 과목에 넣을지 고른다. */
@Composable
private fun SharedImport() {
    val shared = Nav.shared.value ?: return
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val subjects = Store.library.subjects
    AlertDialog(
        onDismissRequest = { Nav.shared.value = null },
        title = { Text(if (shared is Shared.Pdf) "PDF를 어느 과목에 넣을까요?" else "공유받은 글을 어느 과목에 넣을까요?") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                (subjects.ifEmpty { listOf(null) }).forEach { s ->
                    Row(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).clickable {
                            val target = s ?: Store.addSubject("새 과목")
                            Nav.shared.value = null
                            scope.launch {
                                val m = when (shared) {
                                    is Shared.Pdf -> runCatching {
                                        val f = Store.importPdf(ctx, shared.uri)
                                        Store.addMaterial(target.id, Kind.PDF, displayName(ctx, shared.uri) ?: shared.name, pdfFile = f)
                                    }.onFailure { toast(ctx, "PDF를 가져오지 못했습니다") }.getOrNull()
                                    is Shared.Text -> {
                                        val url = Regex("https?://(www\\.)?(youtube\\.com|youtu\\.be)/\\S+").find(shared.text)?.value
                                        if (url != null) Store.addMaterial(target.id, Kind.YOUTUBE, shared.subject ?: "유튜브 강의", youtubeUrl = url)
                                        else Store.addMaterial(target.id, Kind.NOTE, shared.subject ?: shared.text.lineSequence().first().take(30), RichDoc(shared.text))
                                    }
                                }
                                if (m != null) Nav.go(Screen.Material(m.id))
                            }
                        }.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(Modifier.size(14.dp).clip(CircleShape).background(Color(s?.color ?: SubjectColors[0])))
                        Text("  " + (s?.name ?: "새 과목 만들기"), fontSize = 16.sp)
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = { Nav.shared.value = null }) { Text("취소") } },
    )
}

fun displayName(ctx: Context, uri: Uri): String? = runCatching {
    ctx.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
        if (c.moveToFirst()) c.getString(0)?.removeSuffix(".pdf") else null
    }
}.getOrNull()

// ======================= 과목 =======================

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SubjectScreen(id: String) {
    val subject = Store.library.subjects.find { it.id == id }
    if (subject == null) {
        androidx.compose.runtime.LaunchedEffect(Unit) { Nav.back() }
        return
    }
    val materials = Store.library.materials.filter { it.subjectId == id }
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var menu by remember { mutableStateOf(false) }
    var rename by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    var addSheet by remember { mutableStateOf(false) }
    var youtube by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<Material?>(null) }

    val pickPdf = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) scope.launch {
            runCatching {
                val f = Store.importPdf(ctx, uri)
                val m = Store.addMaterial(id, Kind.PDF, displayName(ctx, uri) ?: "PDF 자료", pdfFile = f)
                Nav.go(Screen.Material(m.id))
            }.onFailure { toast(ctx, "PDF를 가져오지 못했습니다") }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(subject.name, fontWeight = FontWeight.Bold) },
                navigationIcon = { IconButton(onClick = { Nav.back() }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "뒤로") } },
                actions = {
                    Box {
                        IconButton(onClick = { menu = true }) { Icon(Icons.Filled.MoreVert, "과목 메뉴") }
                        DropdownMenu(menu, { menu = false }) {
                            DropdownMenuItem(text = { Text("이름·색 바꾸기") }, onClick = { menu = false; rename = true })
                            DropdownMenuItem(text = { Text("과목 삭제") }, onClick = { menu = false; confirmDelete = true })
                        }
                    }
                },
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(onClick = { addSheet = true }, icon = { Icon(Icons.Filled.Add, null) }, text = { Text("자료 추가") })
        },
    ) { pad ->
        if (materials.isEmpty()) {
            Column(Modifier.fillMaxSize().padding(pad).padding(28.dp), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
                Text("아직 자료가 없어요", fontSize = 20.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(6.dp))
                Text("오른쪽 아래 '자료 추가'로 메모, PDF, 강의 받아쓰기, 유튜브 강의를 넣어 보세요.", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 16.sp)
            }
        } else {
            LazyColumn(
                Modifier.fillMaxSize().padding(pad),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 96.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                item { Text("길게 누르면 이름 바꾸기·이동·삭제", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                items(materials.sortedByDescending { it.updatedAt }, key = { it.id }) { m -> MaterialRow(m, subject) { editing = m } }
            }
        }
    }

    if (addSheet) {
        ModalBottomSheet(onDismissRequest = { addSheet = false }) {
            Column(Modifier.padding(start = 16.dp, end = 16.dp, bottom = 32.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("자료 추가", fontSize = 20.sp, fontWeight = FontWeight.Bold)
                AddOption("새 메모", "직접 타이핑해서 필기") {
                    addSheet = false
                    val m = Store.addMaterial(id, Kind.NOTE, "새 메모")
                    Nav.go(Screen.Material(m.id))
                }
                AddOption("PDF 가져오기", "강의 자료·교재 PDF") { addSheet = false; pickPdf.launch(arrayOf("application/pdf")) }
                AddOption("강의 받아쓰기", "수업을 들으며 실시간으로 글로 받아 적기") { addSheet = false; Nav.go(Screen.Lecture(id)) }
                AddOption("유튜브 강의", "영상 링크와 자막(스크립트)을 붙여넣기") { addSheet = false; youtube = true }
            }
        }
    }

    if (youtube) YoutubeDialog { title, url ->
        youtube = false
        if (url != null) {
            val m = Store.addMaterial(id, Kind.YOUTUBE, title.ifBlank { "유튜브 강의" }, youtubeUrl = url)
            Nav.go(Screen.Material(m.id))
        }
    }

    if (rename) {
        var name by remember { mutableStateOf(subject.name) }
        var color by remember { mutableStateOf(subject.color) }
        AlertDialog(
            onDismissRequest = { rename = false },
            title = { Text("과목 편집") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedTextField(name, { name = it }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        SubjectColors.forEach { c ->
                            Box(
                                Modifier.size(30.dp).clip(CircleShape).background(Color(c))
                                    .then(if (c == color) Modifier.border(3.dp, MaterialTheme.colorScheme.onSurface, CircleShape) else Modifier)
                                    .clickable { color = c }
                            )
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { Store.renameSubject(id, name, color); rename = false }, enabled = name.isNotBlank()) { Text("저장") } },
            dismissButton = { TextButton(onClick = { rename = false }) { Text("취소") } },
        )
    }

    if (confirmDelete) AlertDialog(
        onDismissRequest = { confirmDelete = false },
        title = { Text("'${subject.name}' 과목을 삭제할까요?") },
        text = { Text("안에 있는 자료 ${materials.size}개와 AI 결과도 함께 지워지고 되돌릴 수 없습니다.") },
        confirmButton = { TextButton(onClick = { confirmDelete = false; Nav.back(); Store.deleteSubject(id) }) { Text("삭제", color = MaterialTheme.colorScheme.error) } },
        dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("취소") } },
    )

    editing?.let { m -> MaterialActions(m) { editing = null } }
}

@Composable
private fun AddOption(title: String, body: String, onClick: () -> Unit) {
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(MaterialTheme.colorScheme.surfaceVariant)
            .clickable(onClick = onClick).padding(16.dp)
    ) {
        Text(title, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
        Text(body, fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun YoutubeDialog(done: (String, String?) -> Unit) {
    var title by remember { mutableStateOf("") }
    var url by remember { mutableStateOf("") }
    val ok = Regex("https?://(www\\.|m\\.)?(youtube\\.com|youtu\\.be)/").containsMatchIn(url.trim())
    AlertDialog(
        onDismissRequest = { done("", null) },
        title = { Text("유튜브 강의 추가") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(url, { url = it }, label = { Text("영상 링크") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(title, { title = it }, label = { Text("제목") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Text(
                    "다음 화면에서 영상의 자막(유튜브 '스크립트 표시')을 복사해 붙여넣으면 Claude가 그 내용으로 요약과 퀴즈를 만듭니다.",
                    fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
        confirmButton = { TextButton(onClick = { done(title, url.trim()) }, enabled = ok) { Text("추가") } },
        dismissButton = { TextButton(onClick = { done("", null) }) { Text("취소") } },
    )
}

/** 자료 이름 바꾸기, 다른 과목으로 이동, 삭제. */
@Composable
fun MaterialActions(m: Material, close: () -> Unit) {
    var mode by remember { mutableStateOf("menu") }
    when (mode) {
        "rename" -> NameDialog("이름 바꾸기", "", m.title) { n -> if (n != null && n.isNotBlank()) Store.updateMaterial(m.id) { it.copy(title = n.trim()) }; close() }
        "move" -> AlertDialog(
            onDismissRequest = close,
            title = { Text("어느 과목으로 옮길까요?") },
            text = {
                Column {
                    Store.library.subjects.filter { it.id != m.subjectId }.forEach { s ->
                        Text(s.name, Modifier.fillMaxWidth().clickable { Store.moveMaterial(m.id, s.id); close() }.padding(14.dp), fontSize = 16.sp)
                    }
                }
            },
            confirmButton = { TextButton(onClick = close) { Text("취소") } },
        )
        "delete" -> AlertDialog(
            onDismissRequest = close,
            title = { Text("'${m.title}'을(를) 삭제할까요?") },
            text = { Text("메모와 AI 결과가 모두 지워지고 되돌릴 수 없습니다.") },
            confirmButton = { TextButton(onClick = { Store.deleteMaterial(m.id); close() }) { Text("삭제", color = MaterialTheme.colorScheme.error) } },
            dismissButton = { TextButton(onClick = close) { Text("취소") } },
        )
        else -> AlertDialog(
            onDismissRequest = close,
            title = { Text(m.title, maxLines = 1, overflow = TextOverflow.Ellipsis) },
            text = {
                Column {
                    listOf("rename" to "이름 바꾸기", "move" to "다른 과목으로 이동", "delete" to "삭제").forEach { (k, label) ->
                        Text(label, Modifier.fillMaxWidth().clickable { mode = k }.padding(14.dp), fontSize = 16.sp,
                            color = if (k == "delete") MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface)
                    }
                }
            },
            confirmButton = { TextButton(onClick = close) { Text("닫기") } },
        )
    }
}

@Composable
fun Dot(color: Long) = Box(Modifier.width(10.dp).height(10.dp).clip(CircleShape).background(Color(color)))
