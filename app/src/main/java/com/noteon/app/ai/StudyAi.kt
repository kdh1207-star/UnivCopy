package com.noteon.app.ai

import androidx.compose.runtime.mutableStateMapOf
import com.noteon.app.data.ChatMsg
import com.noteon.app.data.Flashcard
import com.noteon.app.data.Kind
import com.noteon.app.data.Material
import com.noteon.app.data.MindNode
import com.noteon.app.data.QuizItem
import com.noteon.app.data.Store
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable

/** 학습 기능별 프롬프트와 결과 처리. */
object StudyAi {
    /** 스트리밍 중인 답변(작업 키 → 지금까지의 글). 끝나면 자료에 저장하고 지운다. */
    val live = mutableStateMapOf<String, String>()

    private const val MAX_PDF_BYTES = 30L * 1024 * 1024

    private val FORMAT = """
        답은 한국어로 쓴다. 서식은 다음만 쓴다: 제목은 '# ' 또는 '## ', 목록은 '- ' 또는 '1. ', 강조는 **굵게**.
        표, 코드 블록, 이모지는 쓰지 않는다. 수식은 일반 글자로 쓴다(예: x^2 + 3x).
    """.trimIndent()

    private val BASE = """
        너는 대학생의 시험 공부를 돕는 학습 도우미다. 학생이 올린 학습 자료(강의 PDF, 받아쓴 강의, 직접 쓴 메모 등)를 바탕으로 돕는다.
        자료에 있는 내용을 우선으로 하고, 자료에 없는 내용을 보탤 때는 자료 밖의 내용이라고 짧게 밝힌다.
        $FORMAT
    """.trimIndent()

    fun hasKey() = Store.apiKey.isNotBlank()

    private fun client(): ClaudeClient {
        if (!hasKey()) throw ClaudeError("설정에서 Claude API 키를 먼저 입력해 주세요.")
        return ClaudeClient(Store.apiKey, Store.model)
    }

    fun key(m: Material, what: String) = "${m.id}:$what"

    /** 자료를 Claude에게 보낼 형태로. */
    fun sourceOf(m: Material): Source {
        val pdf = m.pdfFile?.let { name ->
            val f = Store.pdfFile(name)
            if (!f.exists()) null
            else if (f.length() > MAX_PDF_BYTES) throw ClaudeError("PDF가 30MB보다 커서 AI에 보낼 수 없습니다.")
            else Store.pdfBase64(name)
        }
        val text = buildString {
            if (m.kind == Kind.YOUTUBE && m.youtubeUrl != null) append("유튜브 영상: ${m.youtubeUrl}\n")
            if (m.doc.text.isNotBlank()) append(if (pdf != null) "학생 메모:\n${m.doc.text}" else m.doc.text)
        }
        if (pdf == null && m.doc.text.isBlank()) throw ClaudeError("자료 내용이 비어 있습니다. 먼저 내용을 써 넣거나 붙여넣어 주세요.")
        return Source(m.title, text, pdf)
    }

    // ---------- 요약 / 핵심 정리 ----------

    fun summarize(m: Material) = textJob(
        m, "summary",
        "이 자료를 시험 공부용으로 요약해 줘. 맨 위에 세 줄 요약, 그 아래에 주제별로 나눈 요약을 써 줘.",
    ) { a, t -> a.copy(summary = t) }

    fun keyNotes(m: Material) = textJob(
        m, "keyNotes",
        "이 자료의 핵심 개념 정리 노트를 만들어 줘. 개념마다 '## 개념 이름' 아래에 정의, 왜 중요한지, 자주 헷갈리는 점, 시험에 나올 만한 포인트를 정리해 줘. 마지막에 꼭 외울 용어 목록을 붙여 줘.",
    ) { a, t -> a.copy(keyNotes = t) }

    private fun textJob(m: Material, what: String, prompt: String, put: (com.noteon.app.data.AiResults, String) -> com.noteon.app.data.AiResults) {
        val k = key(m, what)
        Store.launchJob(k) {
            try {
                val text = withContext(Dispatchers.IO) {
                    client().chat(BASE, sourceOf(m), listOf(Turn("user", prompt))) { live[k] = it }
                }
                Store.updateAi(m.id) { put(it, text) }
            } finally {
                live.remove(k)
            }
        }
    }

    // ---------- 퀴즈 ----------

    @Serializable private data class QuizOut(val questions: List<QuizQ>)
    @Serializable private data class QuizQ(val question: String, val choices: List<String>, val answer: Int, val explanation: String)

    fun makeQuiz(m: Material, count: Int) {
        Store.launchJob(key(m, "quiz")) {
            val raw = withContext(Dispatchers.IO) {
                client().json(
                    BASE, sourceOf(m),
                    "이 자료로 객관식 문제 ${count}개를 만들어 줘. 각 문제는 보기 4개, 정답은 보기 번호(0부터 시작)로 answer에 넣고, " +
                        "explanation에는 정답인 이유와 다른 보기가 틀린 이유를 짧게 써 줘. 단순 암기와 개념 이해 문제를 섞고 난이도는 실제 대학 시험 수준으로.",
                    obj(
                        "questions" to arr(
                            obj(
                                "question" to str(), "choices" to arr(str()),
                                "answer" to mapOf("type" to "integer"), "explanation" to str(),
                            )
                        )
                    ),
                )
            }
            val out = Store.json.decodeFromString(QuizOut.serializer(), raw)
            val items = out.questions.filter { it.choices.size >= 2 && it.answer in it.choices.indices }
                .map { QuizItem(it.question, it.choices, it.answer, it.explanation) }
            if (items.isEmpty()) throw ClaudeError("문제를 만들지 못했습니다. 다시 시도해 주세요.")
            Store.updateAi(m.id) { it.copy(quiz = items) }
        }
    }

    // ---------- 플래시카드 ----------

    @Serializable private data class CardsOut(val cards: List<CardQ>)
    @Serializable private data class CardQ(val front: String, val back: String)

    fun makeCards(m: Material) {
        Store.launchJob(key(m, "cards")) {
            val raw = withContext(Dispatchers.IO) {
                client().json(
                    BASE, sourceOf(m),
                    "이 자료로 암기용 플래시카드를 15~25장 만들어 줘. front는 용어나 질문(짧게), back은 답이나 설명(1~3문장).",
                    obj("cards" to arr(obj("front" to str(), "back" to str()))),
                )
            }
            val out = Store.json.decodeFromString(CardsOut.serializer(), raw)
            if (out.cards.isEmpty()) throw ClaudeError("카드를 만들지 못했습니다. 다시 시도해 주세요.")
            Store.updateAi(m.id) { it.copy(cards = out.cards.map { c -> Flashcard(c.front, c.back) }) }
        }
    }

    // ---------- 마인드맵 ----------

    @Serializable private data class MapOut(val nodes: List<MapN>)
    @Serializable private data class MapN(val id: String, val parent: String, val label: String)

    fun makeMindmap(m: Material) {
        Store.launchJob(key(m, "mindmap")) {
            val raw = withContext(Dispatchers.IO) {
                client().json(
                    BASE, sourceOf(m),
                    "이 자료의 내용을 마인드맵으로 정리해 줘. 노드마다 고유한 id, 부모 노드의 id(parent), 짧은 label(15자 안팎)을 준다. " +
                        "중심 주제 노드는 하나이고 parent는 빈 문자열이다. 깊이는 3~4단계, 전체 노드는 20~45개.",
                    obj("nodes" to arr(obj("id" to str(), "parent" to str(), "label" to str()))),
                )
            }
            val out = Store.json.decodeFromString(MapOut.serializer(), raw)
            if (out.nodes.none { it.parent.isEmpty() }) throw ClaudeError("마인드맵을 만들지 못했습니다. 다시 시도해 주세요.")
            Store.updateAi(m.id) { it.copy(mindmap = out.nodes.map { n -> MindNode(n.id, n.parent, n.label) }) }
        }
    }

    // ---------- AI 튜터 ----------

    private val TUTOR = """
        $BASE
        너는 이 자료를 함께 공부하는 튜터다. 학생의 질문에 단계별로 설명하고, 필요하면 쉬운 예시를 든다.
        학생이 문제 풀이를 물으면 바로 답만 주지 말고 풀이 과정을 보여 준다. 답은 휴대폰 화면에서 읽기 좋게 짧은 문단으로 쓴다.
    """.trimIndent()

    fun askTutor(m: Material, question: String) {
        val now = System.currentTimeMillis()
        Store.updateAi(m.id) { it.copy(chat = it.chat + ChatMsg("user", question, now)) }
        val k = key(m, "chat")
        Store.launchJob(k) {
            try {
                val history = (Store.material(m.id)?.ai?.chat ?: emptyList()).takeLast(30)
                    .dropWhile { it.role != "user" }
                    .map { Turn(it.role, it.text) }
                val answer = withContext(Dispatchers.IO) {
                    client().chat(TUTOR, sourceOf(m), history) { live[k] = it }
                }
                Store.updateAi(m.id) { it.copy(chat = it.chat + ChatMsg("assistant", answer, System.currentTimeMillis())) }
            } finally {
                live.remove(k)
            }
        }
    }

    // ---------- 노트에서 즉석 질문 ----------

    /** 저장하지 않는 한 번짜리 질문. 호출한 쪽에서 IO 스레드로 부른다. */
    fun quickAsk(noteTitle: String, noteText: String, selection: String, question: String, onText: (String) -> Unit): String {
        val prompt = buildString {
            if (selection.isNotBlank()) append("노트에서 선택한 부분:\n\"\"\"\n$selection\n\"\"\"\n\n")
            append("질문: $question")
        }
        val sys = "$BASE\n학생이 노트를 쓰다가 바로 묻는 질문이다. 핵심부터 짧고 정확하게 답한다."
        return client().chat(sys, Source(noteTitle.ifBlank { "노트" }, noteText), listOf(Turn("user", prompt)), onText)
    }

    // ---------- 스키마 도우미 ----------

    private fun str() = mapOf("type" to "string")
    private fun arr(items: Map<String, Any?>) = mapOf("type" to "array", "items" to items)
    private fun obj(vararg props: Pair<String, Map<String, Any?>>) = mapOf(
        "type" to "object",
        "properties" to props.toMap(),
        "required" to props.map { it.first },
        "additionalProperties" to false,
    )
}
