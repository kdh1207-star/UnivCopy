package com.noteon.app.data

import kotlinx.serialization.Serializable

@Serializable
data class Subject(
    val id: String,
    val name: String,
    val color: Long,
    val createdAt: Long,
)

/** 자료 종류. 모든 자료는 편집 가능한 메모(doc)를 가지며, PDF·유튜브는 원본이 따로 붙는다. */
@Serializable
enum class Kind(val label: String) {
    NOTE("메모"),
    PDF("PDF"),
    LECTURE("강의 받아쓰기"),
    YOUTUBE("유튜브"),
}

/** 서식 있는 글: 글자와 서식 구간. */
@Serializable
data class RichDoc(
    val text: String = "",
    val spans: List<SpanData> = emptyList(),
)

/**
 * 서식 한 구간.
 * type: b(굵게) i(기울임) u(밑줄) s(취소선) fg(글자색) bg(형광펜) size(크기 배율 x100) align(0 왼쪽, 1 가운데, 2 오른쪽)
 */
@Serializable
data class SpanData(val type: String, val start: Int, val end: Int, val value: Long = 0)

@Serializable
data class QuizItem(
    val question: String,
    val choices: List<String>,
    val answer: Int,
    val explanation: String,
    val picked: Int? = null,
)

@Serializable
data class Flashcard(val front: String, val back: String, val known: Boolean? = null)

@Serializable
data class MindNode(val id: String, val parent: String, val label: String)

@Serializable
data class ChatMsg(val role: String, val text: String, val at: Long)

@Serializable
data class AiResults(
    val summary: String? = null,
    val keyNotes: String? = null,
    val quiz: List<QuizItem>? = null,
    val cards: List<Flashcard>? = null,
    val mindmap: List<MindNode>? = null,
    val chat: List<ChatMsg> = emptyList(),
)

@Serializable
data class Material(
    val id: String,
    val subjectId: String,
    val kind: Kind,
    val title: String,
    val createdAt: Long,
    val updatedAt: Long,
    val doc: RichDoc = RichDoc(),
    val pdfFile: String? = null,
    val youtubeUrl: String? = null,
    val ai: AiResults = AiResults(),
)

@Serializable
data class Library(
    val subjects: List<Subject> = emptyList(),
    val materials: List<Material> = emptyList(),
)

/** 백업 파일: 자료 목록과 PDF 원본(base64). */
@Serializable
data class Backup(
    val version: Int = 1,
    val library: Library,
    val pdfs: Map<String, String> = emptyMap(),
)

val SubjectColors = listOf(
    0xFF1F5AE0, 0xFFE5484D, 0xFF12A594, 0xFFF5A524,
    0xFF8E4EC6, 0xFF0091FF, 0xFFD6409F, 0xFF46A758,
)
