package com.noteon.app.data

import android.graphics.Typeface
import android.text.Editable
import android.text.Layout
import android.text.Spannable
import android.text.SpannableStringBuilder
import android.text.Spanned
import android.text.style.AlignmentSpan
import android.text.style.BackgroundColorSpan
import android.text.style.ForegroundColorSpan
import android.text.style.RelativeSizeSpan
import android.text.style.StrikethroughSpan
import android.text.style.StyleSpan
import android.text.style.UnderlineSpan

/** 서식 있는 글 ↔ 안드로이드 Spannable 변환과 서식 편집 도구. */
object RichText {
    const val BULLET = "• "
    const val CHECK_OFF = "☐ "
    const val CHECK_ON = "☑ "
    private val NUMBERED = Regex("^(\\d+)\\. ")

    fun toSpannable(doc: RichDoc): SpannableStringBuilder {
        val sb = SpannableStringBuilder(doc.text)
        for (s in doc.spans) {
            val start = s.start.coerceIn(0, sb.length)
            val end = s.end.coerceIn(start, sb.length)
            val span = make(s.type, s.value) ?: continue
            val flags = if (s.type == "align") Spanned.SPAN_PARAGRAPH else Spanned.SPAN_EXCLUSIVE_INCLUSIVE
            if (s.type == "align") {
                // 문단 서식은 문단 경계에 걸려야 한다.
                val ps = paragraphStart(sb, start)
                val pe = paragraphEnd(sb, end)
                runCatching { sb.setSpan(span, ps, pe, flags) }
            } else if (end > start) {
                sb.setSpan(span, start, end, flags)
            }
        }
        return sb
    }

    fun fromSpanned(text: Spanned): RichDoc {
        val out = mutableListOf<SpanData>()
        for (span in text.getSpans(0, text.length, Any::class.java)) {
            // 입력기가 글자를 조합하는 동안 붙이는 임시 서식은 저장하지 않는다.
            if (text.getSpanFlags(span) and Spanned.SPAN_COMPOSING != 0) continue
            val (type, value) = describe(span) ?: continue
            val s = text.getSpanStart(span)
            val e = text.getSpanEnd(span)
            if (e > s || type == "align") out += SpanData(type, s, e, value)
        }
        return RichDoc(text.toString(), out.sortedBy { it.start })
    }

    fun make(type: String, value: Long): Any? = when (type) {
        "b" -> StyleSpan(Typeface.BOLD)
        "i" -> StyleSpan(Typeface.ITALIC)
        "u" -> UnderlineSpan()
        "s" -> StrikethroughSpan()
        "fg" -> ForegroundColorSpan(value.toInt())
        "bg" -> BackgroundColorSpan(value.toInt())
        "size" -> RelativeSizeSpan(value / 100f)
        "align" -> AlignmentSpan.Standard(
            when (value) {
                1L -> Layout.Alignment.ALIGN_CENTER
                2L -> Layout.Alignment.ALIGN_OPPOSITE
                else -> Layout.Alignment.ALIGN_NORMAL
            }
        )
        else -> null
    }

    fun describe(span: Any): Pair<String, Long>? = when (span) {
        is StyleSpan -> when (span.style) {
            Typeface.BOLD -> "b" to 0L
            Typeface.ITALIC -> "i" to 0L
            else -> null
        }
        is UnderlineSpan -> if (span.javaClass == UnderlineSpan::class.java) "u" to 0L else null // 입력기 밑줄은 제외
        is StrikethroughSpan -> "s" to 0L
        is ForegroundColorSpan -> "fg" to span.foregroundColor.toLong()
        is BackgroundColorSpan -> "bg" to span.backgroundColor.toLong()
        is RelativeSizeSpan -> "size" to (span.sizeChange * 100).toLong()
        is AlignmentSpan.Standard -> "align" to when (span.alignment) {
            Layout.Alignment.ALIGN_CENTER -> 1L
            Layout.Alignment.ALIGN_OPPOSITE -> 2L
            else -> 0L
        }
        else -> null
    }

    private fun spansOf(t: Spanned, s: Int, e: Int, type: String) =
        t.getSpans(s, e, Any::class.java).filter { describe(it)?.first == type }

    /** [s,e) 전체에 이 서식이 있는지. */
    fun has(t: Spanned, s: Int, e: Int, type: String): Boolean {
        if (s == e) {
            return spansOf(t, s, e, type).any {
                val ss = t.getSpanStart(it); val se = t.getSpanEnd(it)
                (ss < s && s <= se) || (ss == s && se == s)
            }
        }
        var pos = s
        val spans = spansOf(t, s, e, type).sortedBy { t.getSpanStart(it) }
        for (sp in spans) {
            if (t.getSpanStart(sp) > pos) return false
            pos = maxOf(pos, t.getSpanEnd(sp))
            if (pos >= e) return true
        }
        return pos >= e
    }

    /** [s,e)에서 이 서식을 지운다(걸쳐 있는 구간은 잘라서 남김). */
    fun remove(t: Spannable, s: Int, e: Int, type: String) {
        for (sp in spansOf(t, s, e, type)) {
            val ss = t.getSpanStart(sp)
            val se = t.getSpanEnd(sp)
            val v = describe(sp)!!.second
            if (s == e) {
                // 커서 위치: 여기서부터 늘어나지 않게 끊는다.
                t.removeSpan(sp)
                if (s > ss) t.setSpan(make(type, v), ss, s, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                if (se > s) t.setSpan(make(type, v), s, se, Spanned.SPAN_EXCLUSIVE_INCLUSIVE)
                continue
            }
            if (se <= s || ss >= e) continue
            t.removeSpan(sp)
            if (ss < s) t.setSpan(make(type, v), ss, s, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            if (se > e) t.setSpan(make(type, v), e, se, Spanned.SPAN_EXCLUSIVE_INCLUSIVE)
        }
    }

    /** 서식을 넣는다. 선택이 없으면 이어서 쓰는 글에 적용되도록 길이 0인 구간을 둔다. */
    fun apply(t: Spannable, s: Int, e: Int, type: String, value: Long = 0) {
        remove(t, s, e, type)
        t.setSpan(make(type, value), s, e, Spanned.SPAN_EXCLUSIVE_INCLUSIVE)
    }

    fun toggle(t: Spannable, s: Int, e: Int, type: String) {
        if (has(t, s, e, type)) remove(t, s, e, type) else apply(t, s, e, type)
    }

    fun paragraphStart(t: CharSequence, pos: Int): Int {
        var i = pos.coerceIn(0, t.length)
        while (i > 0 && t[i - 1] != '\n') i--
        return i
    }

    fun paragraphEnd(t: CharSequence, pos: Int): Int {
        var i = pos.coerceIn(0, t.length)
        while (i < t.length && t[i] != '\n') i++
        return if (i < t.length) i + 1 else i
    }

    fun setAlign(t: Spannable, s: Int, e: Int, align: Long) {
        val ps = paragraphStart(t, s)
        val pe = paragraphEnd(t, maxOf(e, s))
        for (sp in t.getSpans(ps, pe, AlignmentSpan::class.java)) t.removeSpan(sp)
        if (align != 0L && pe > ps) t.setSpan(make("align", align), ps, pe, Spanned.SPAN_PARAGRAPH)
    }

    /** 줄 앞 목록 표시(글머리표, 번호, 체크박스)의 길이. 없으면 0. */
    fun prefixLen(line: CharSequence): Int {
        val s = line.toString()
        return when {
            s.startsWith(BULLET) -> BULLET.length
            s.startsWith(CHECK_OFF) -> CHECK_OFF.length
            s.startsWith(CHECK_ON) -> CHECK_ON.length
            else -> NUMBERED.find(s)?.value?.length ?: 0
        }
    }

    enum class ListKind { BULLET, NUMBER, CHECK }

    /** 선택한 줄들의 목록 형식을 바꾼다. 모두 그 형식이면 해제. */
    fun toggleList(t: Editable, s: Int, e: Int, kind: ListKind) {
        val starts = mutableListOf<Int>()
        var p = paragraphStart(t, s)
        while (true) {
            starts += p
            val pe = paragraphEnd(t, p)
            if (pe >= t.length || pe > e || pe == p) break
            if (t[pe - 1] != '\n') break
            p = pe
        }
        fun isKind(i: Int): Boolean {
            val line = t.subSequence(i, paragraphEnd(t, i)).toString()
            return when (kind) {
                ListKind.BULLET -> line.startsWith(BULLET)
                ListKind.NUMBER -> NUMBERED.containsMatchIn(line)
                ListKind.CHECK -> line.startsWith(CHECK_OFF) || line.startsWith(CHECK_ON)
            }
        }
        val allSame = starts.all { isKind(it) }
        // 뒤에서부터 고쳐야 앞 줄 위치가 안 밀린다.
        starts.withIndex().reversed().forEach { (idx, i) ->
            val old = prefixLen(t.subSequence(i, paragraphEnd(t, i)))
            t.replace(i, i + old, "")
            if (!allSame) {
                val pre = when (kind) {
                    ListKind.BULLET -> BULLET
                    ListKind.NUMBER -> "${idx + 1}. "
                    ListKind.CHECK -> CHECK_OFF
                }
                t.insert(i, pre)
            }
        }
    }

    /** 체크박스 줄이면 체크 상태를 바꾸고 true. */
    fun toggleCheck(t: Editable, lineStart: Int): Boolean {
        val end = minOf(lineStart + 2, t.length)
        val head = t.subSequence(lineStart, end).toString()
        val lineEnd = paragraphEnd(t, lineStart).let { if (it > lineStart && it <= t.length && t[it - 1] == '\n') it - 1 else it }
        return when (head) {
            CHECK_OFF -> {
                t.replace(lineStart, lineStart + 1, "☑")
                if (lineEnd > lineStart + 2) t.setSpan(StrikethroughSpan(), lineStart + 2, lineEnd, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                true
            }
            CHECK_ON -> {
                t.replace(lineStart, lineStart + 1, "☐")
                remove(t, lineStart + 2, maxOf(lineEnd, lineStart + 2), "s")
                true
            }
            else -> false
        }
    }

    /** Enter를 쳤을 때 목록을 이어 가거나, 빈 항목이면 목록을 끝낸다. newlineAt은 방금 들어간 '\n'의 위치. */
    fun continueList(t: Editable, newlineAt: Int) {
        val ls = paragraphStart(t, newlineAt)
        val line = t.subSequence(ls, newlineAt).toString()
        val plen = prefixLen(line)
        if (plen == 0) return
        if (line.length == plen) {
            // 빈 항목에서 Enter: 표시를 지우고 줄바꿈도 없앤다.
            t.replace(ls, newlineAt + 1, "")
            return
        }
        val next = when {
            line.startsWith(BULLET) -> BULLET
            line.startsWith(CHECK_OFF) || line.startsWith(CHECK_ON) -> CHECK_OFF
            else -> NUMBERED.find(line)?.groupValues?.get(1)?.toIntOrNull()?.let { "${it + 1}. " } ?: return
        }
        t.insert(newlineAt + 1, next)
        // 새 항목에 앞 줄의 취소선이 번지지 않게.
        remove(t, newlineAt + 1, newlineAt + 1 + next.length, "s")
    }
}
