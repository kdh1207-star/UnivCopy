package com.noteon.app.ui

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Color
import android.os.Handler
import android.os.Looper
import android.text.Editable
import android.text.InputType
import android.text.TextWatcher
import android.util.TypedValue
import android.view.Gravity
import android.view.MotionEvent
import android.view.inputmethod.EditorInfo
import android.widget.EditText
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.noteon.app.data.RichDoc
import com.noteon.app.data.RichText
import com.noteon.app.data.RichText.ListKind

/** 선택이 바뀔 때 알려 주는 EditText. */
class NoteEditText(context: Context) : EditText(context) {
    var onSelection: (Int, Int) -> Unit = { _, _ -> }
    override fun onSelectionChanged(selStart: Int, selEnd: Int) {
        super.onSelectionChanged(selStart, selEnd)
        onSelection(selStart, selEnd)
    }
}

/** 되돌리기 기록. 글자 입력은 잠깐 멈췄을 때 한 묶음으로 남긴다. */
private class History {
    val past = ArrayDeque<RichDoc>()
    val future = ArrayDeque<RichDoc>()
    fun push(d: RichDoc) {
        if (past.lastOrNull() == d) return
        past.addLast(d)
        if (past.size > 100) past.removeFirst()
        future.clear()
    }
}

/** 편집기 바깥(질문 창 등)에서 편집기를 다루는 손잡이. */
class EditorHandle {
    internal var view: NoteEditText? = null
    fun selectedText(): String = view?.let { v ->
        val s = minOf(v.selectionStart, v.selectionEnd).coerceAtLeast(0)
        val e = maxOf(v.selectionStart, v.selectionEnd).coerceAtLeast(0)
        v.text.substring(s, e)
    } ?: ""

    fun fullText(): String = view?.text?.toString() ?: ""

    /** 노트 끝에 글을 붙인다. */
    fun append(text: String) {
        val v = view ?: return
        val t = v.text
        val pre = if (t.isEmpty() || t.endsWith("\n")) "" else "\n"
        t.append(pre + text.trim() + "\n")
        v.setSelection(t.length)
    }
}

private val TextColors = listOf(0xFF1A1A1A, 0xFFE5484D, 0xFF1F5AE0, 0xFF12A594, 0xFFF5A524, 0xFF8E4EC6, 0xFF8A8A8A)
private val Highlights = listOf(0xFFFFF08A, 0xFFB8F2C9, 0xFFBFDBFF, 0xFFFFC9D6, 0xFFE3D0FF)
private val Sizes = listOf("작게" to 85L, "보통" to 100L, "크게" to 125L, "제목" to 160L)

/**
 * 서식 있는 메모 편집기.
 * 굵게·기울임·밑줄·취소선, 글자 크기, 글자색, 형광펜, 글머리표·번호·체크리스트, 정렬, 되돌리기/다시 실행, 글자 수.
 */
@SuppressLint("ClickableViewAccessibility")
@Composable
fun NoteEditor(
    initial: RichDoc,
    onSave: (RichDoc) -> Unit,
    handle: EditorHandle,
    onAsk: () -> Unit,
    modifier: Modifier = Modifier,
    placeholder: String = "여기에 메모를 쓰세요",
) {
    val history = remember { History() }
    var sel by remember { mutableStateOf(0 to 0) }
    var tick by remember { mutableIntStateOf(0) } // 서식 상태 다시 그리기용
    var count by remember { mutableIntStateOf(initial.text.length) }
    val handler = remember { Handler(Looper.getMainLooper()) }
    var restoring by remember { mutableStateOf(false) }

    fun current(): RichDoc? = handle.view?.let { RichText.fromSpanned(it.text) }

    val saveTask = remember {
        Runnable {
            current()?.let {
                onSave(it)
                history.push(it)
            }
        }
    }

    fun changed() {
        tick++
        handler.removeCallbacks(saveTask)
        handler.postDelayed(saveTask, 700)
    }

    /** 서식 작업 전후로 기록을 남긴다. */
    fun edit(block: (Editable, Int, Int) -> Unit) {
        val v = handle.view ?: return
        current()?.let { history.push(it) }
        val s = minOf(v.selectionStart, v.selectionEnd).coerceAtLeast(0)
        val e = maxOf(v.selectionStart, v.selectionEnd).coerceAtLeast(0)
        block(v.text, s, e)
        changed()
    }

    fun restore(d: RichDoc) {
        val v = handle.view ?: return
        restoring = true
        val pos = v.selectionStart
        v.setText(RichText.toSpannable(d), android.widget.TextView.BufferType.EDITABLE)
        v.setSelection(pos.coerceIn(0, v.text.length))
        restoring = false
        onSave(d)
        tick++
    }

    DisposableEffect(Unit) {
        history.push(initial)
        onDispose {
            handler.removeCallbacks(saveTask)
            current()?.let(onSave)
            handle.view = null
        }
    }

    Column(modifier) {
        // ---------- 서식 도구 막대 ----------
        val redraw = tick // 서식 상태가 바뀌면 다시 그린다
        if (redraw < 0) return@Column
        val v = handle.view
        val (s, e) = sel
        fun on(type: String) = v != null && s <= v.text.length && e <= v.text.length && RichText.has(v.text, s, e, type)

        Surface(color = MaterialTheme.colorScheme.surface, shadowElevation = 2.dp) {
            Row(
                Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 6.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                ToolText("↶", enabled = history.past.size > 1, desc = "되돌리기") {
                    current()?.let { history.push(it) }
                    if (history.past.size > 1) {
                        history.future.addLast(history.past.removeLast())
                        restore(history.past.last())
                    }
                }
                ToolText("↷", enabled = history.future.isNotEmpty(), desc = "다시 실행") {
                    history.future.removeLastOrNull()?.let { history.past.addLast(it); restore(it) }
                }
                Sep()
                ToolText("B", active = on("b"), weight = FontWeight.Black, desc = "굵게") { edit { t, a, b -> RichText.toggle(t, a, b, "b") } }
                ToolText("I", active = on("i"), italic = true, desc = "기울임") { edit { t, a, b -> RichText.toggle(t, a, b, "i") } }
                ToolText("U", active = on("u"), deco = TextDecoration.Underline, desc = "밑줄") { edit { t, a, b -> RichText.toggle(t, a, b, "u") } }
                ToolText("S", active = on("s"), deco = TextDecoration.LineThrough, desc = "취소선") { edit { t, a, b -> RichText.toggle(t, a, b, "s") } }
                Sep()
                MenuTool("가", "글자 크기") { close ->
                    Sizes.forEach { (label, v100) ->
                        DropdownMenuItem(text = { Text(label, fontSize = (16 * v100 / 100f).sp) }, onClick = {
                            close()
                            edit { t, a, b -> if (v100 == 100L) RichText.remove(t, a, b, "size") else RichText.apply(t, a, b, "size", v100) }
                        })
                    }
                }
                MenuTool("A", "글자색", underline = 0xFFE5484D) { close ->
                    Swatches(TextColors) { c ->
                        close()
                        edit { t, a, b -> if (c == TextColors[0]) RichText.remove(t, a, b, "fg") else RichText.apply(t, a, b, "fg", c) }
                    }
                }
                MenuTool("▌", "형광펜", underline = 0xFFFFE24A) { close ->
                    Swatches(Highlights) { c -> close(); edit { t, a, b -> RichText.apply(t, a, b, "bg", c) } }
                    DropdownMenuItem(text = { Text("형광펜 지우기") }, onClick = { close(); edit { t, a, b -> RichText.remove(t, a, b, "bg") } })
                }
                Sep()
                ToolText("•", desc = "글머리표") { edit { t, a, b -> RichText.toggleList(t, a, b, ListKind.BULLET) } }
                ToolText("1.", desc = "번호 목록") { edit { t, a, b -> RichText.toggleList(t, a, b, ListKind.NUMBER) } }
                ToolText("☑", desc = "체크리스트") { edit { t, a, b -> RichText.toggleList(t, a, b, ListKind.CHECK) } }
                MenuTool("≡", "정렬") { close ->
                    listOf("왼쪽 정렬" to 0L, "가운데 정렬" to 1L, "오른쪽 정렬" to 2L).forEach { (label, a) ->
                        DropdownMenuItem(text = { Text(label) }, onClick = { close(); edit { t, x, y -> RichText.setAlign(t, x, y, a) } })
                    }
                }
                Sep()
                Box(
                    Modifier.clip(RoundedCornerShape(50)).background(MaterialTheme.colorScheme.primary)
                        .clickable { onAsk() }.padding(horizontal = 14.dp, vertical = 8.dp)
                ) { Text("✦ Claude에게 질문", color = MaterialTheme.colorScheme.onPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold) }
            }
        }

        // ---------- 본문 ----------
        val ink = MaterialTheme.colorScheme.onSurface.toArgb()
        val hintColor = MaterialTheme.colorScheme.onSurfaceVariant.toArgb()
        val accent = MaterialTheme.colorScheme.primary.toArgb()
        AndroidView(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            factory = { ctx ->
                NoteEditText(ctx).apply {
                    setBackgroundColor(Color.TRANSPARENT)
                    gravity = Gravity.TOP or Gravity.START
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 17f)
                    setLineSpacing(0f, 1.3f)
                    val pad = (18 * resources.displayMetrics.density).toInt()
                    setPadding(pad, pad, pad, pad * 4)
                    setTextColor(ink)
                    setHintTextColor(hintColor)
                    highlightColor = (accent and 0x00FFFFFF) or 0x44000000
                    hint = placeholder
                    inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE or InputType.TYPE_TEXT_FLAG_CAP_SENTENCES
                    imeOptions = EditorInfo.IME_FLAG_NO_EXTRACT_UI
                    isVerticalScrollBarEnabled = true
                    setText(RichText.toSpannable(initial), android.widget.TextView.BufferType.EDITABLE)
                    onSelection = { a, b -> sel = minOf(a, b) to maxOf(a, b) }

                    var newlineAt = -1
                    var busy = false
                    addTextChangedListener(object : TextWatcher {
                        override fun beforeTextChanged(t: CharSequence?, st: Int, c: Int, a: Int) {}
                        override fun onTextChanged(t: CharSequence?, st: Int, before: Int, c: Int) {
                            newlineAt = if (!busy && c == 1 && before == 0 && t != null && st < t.length && t[st] == '\n') st else -1
                        }
                        override fun afterTextChanged(t: Editable) {
                            if (restoring || busy) return
                            if (newlineAt >= 0) {
                                busy = true
                                RichText.continueList(t, newlineAt)
                                busy = false
                                newlineAt = -1
                            }
                            count = t.length
                            changed()
                        }
                    })

                    // 체크박스를 누르면 체크/해제
                    setOnTouchListener { view, ev ->
                        if (ev.action == MotionEvent.ACTION_UP) {
                            val et = view as EditText
                            val off = et.getOffsetForPosition(ev.x, ev.y)
                            if (off >= 0) {
                                val ls = RichText.paragraphStart(et.text, off)
                                if (off - ls <= 1 && et.layout != null) {
                                    val line = et.layout.getLineForOffset(ls)
                                    val left = et.layout.getPrimaryHorizontal(ls) + et.totalPaddingLeft
                                    val boxEnd = left + et.paint.measureText("☐ ") * 1.4f
                                    if (ev.x <= boxEnd && et.layout.getLineForVertical((ev.y - et.totalPaddingTop + et.scrollY).toInt()) == line) {
                                        current()?.let { history.push(it) }
                                        if (RichText.toggleCheck(et.text, ls)) {
                                            changed()
                                            return@setOnTouchListener true
                                        }
                                    }
                                }
                            }
                        }
                        false
                    }
                    handle.view = this
                }
            },
        )

        HorizontalDivider()
        Text(
            "글자 ${count}자",
            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
            fontSize = 13.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun Sep() = Box(Modifier.padding(horizontal = 4.dp).width(1.dp).height(22.dp).background(MaterialTheme.colorScheme.outlineVariant))

@Composable
private fun ToolText(
    label: String,
    desc: String,
    active: Boolean = false,
    enabled: Boolean = true,
    weight: FontWeight = FontWeight.Medium,
    italic: Boolean = false,
    deco: TextDecoration? = null,
    onClick: () -> Unit,
) {
    val bg = if (active) MaterialTheme.colorScheme.primaryContainer else androidx.compose.ui.graphics.Color.Transparent
    Box(
        Modifier.size(44.dp).clip(RoundedCornerShape(10.dp)).background(bg)
            .clickable(enabled = enabled, onClickLabel = desc, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            label, fontSize = 18.sp, fontWeight = weight,
            fontStyle = if (italic) FontStyle.Italic else FontStyle.Normal,
            textDecoration = deco,
            color = if (enabled) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.outlineVariant,
        )
    }
}

@Composable
private fun MenuTool(label: String, desc: String, underline: Long? = null, content: @Composable (close: () -> Unit) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box {
        Box(
            Modifier.size(44.dp).clip(RoundedCornerShape(10.dp)).clickable(onClickLabel = desc) { open = true },
            contentAlignment = Alignment.Center,
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(label, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                if (underline != null) Box(Modifier.width(18.dp).height(4.dp).clip(RoundedCornerShape(2.dp)).background(androidx.compose.ui.graphics.Color(underline)))
            }
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) { content { open = false } }
    }
}

@Composable
private fun Swatches(colors: List<Long>, pick: (Long) -> Unit) {
    Row(Modifier.padding(horizontal = 12.dp, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        colors.forEach { c ->
            Box(
                Modifier.size(36.dp).clip(CircleShape).background(androidx.compose.ui.graphics.Color(c))
                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant, CircleShape)
                    .clickable { pick(c) }
            )
        }
    }
}
