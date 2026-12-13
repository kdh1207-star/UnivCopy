package com.noteon.app.ai

import com.anthropic.client.AnthropicClient
import com.anthropic.client.okhttp.AnthropicOkHttpClient
import com.anthropic.core.JsonValue
import com.anthropic.errors.AnthropicServiceException
import com.anthropic.errors.AnthropicIoException
import com.anthropic.errors.RateLimitException
import com.anthropic.errors.UnauthorizedException
import com.anthropic.models.beta.AnthropicBeta
import com.anthropic.models.beta.messages.BetaBase64PdfSource
import com.anthropic.models.beta.messages.BetaContentBlockParam
import com.anthropic.models.beta.messages.BetaJsonOutputFormat
import com.anthropic.models.beta.messages.BetaOutputConfig
import com.anthropic.models.beta.messages.BetaRequestDocumentBlock
import com.anthropic.models.beta.messages.MessageCreateParams

/** 한 번의 대화 차례. role은 "user" 또는 "assistant". */
data class Turn(val role: String, val text: String)

/** 질문의 바탕이 되는 학습 자료. PDF가 있으면 원본 그대로 보낸다. */
data class Source(val title: String, val text: String, val pdfBase64: String? = null)

class ClaudeError(message: String) : Exception(message)

/**
 * Claude API 호출. 안드로이드 의존성이 없어서 JVM에서 따로 컴파일해 볼 수 있다.
 * 모든 호출은 스트리밍이고, 거절(refusal) 시 서버 쪽 대체 모델로 넘어가도록 fallbacks를 켠다.
 */
class ClaudeClient(apiKey: String, private val model: String = DEFAULT_MODEL) {
    private val client: AnthropicClient = AnthropicOkHttpClient.builder().apiKey(apiKey).build()

    /** 대화형 답변. onText에는 지금까지의 전체 답변이 계속 전달된다. */
    fun chat(system: String, source: Source?, turns: List<Turn>, onText: (String) -> Unit = {}): String =
        run(system, source, turns, null, onText)

    /** JSON 스키마에 맞는 답을 문자열로 받는다. */
    fun json(system: String, source: Source?, prompt: String, schema: Map<String, Any?>): String =
        run(system, source, listOf(Turn("user", prompt)), schema) {}

    private fun run(
        system: String,
        source: Source?,
        turns: List<Turn>,
        schema: Map<String, Any?>?,
        onText: (String) -> Unit,
    ): String {
        require(turns.isNotEmpty() && turns.last().role == "user")
        val b = MessageCreateParams.builder()
            .model(model)
            .maxTokens(64000L)
            .system(system)
            .addBeta(AnthropicBeta.SERVER_SIDE_FALLBACK_2026_07_01)
            .fallbacksDefault()

        val oc = BetaOutputConfig.builder().effort(BetaOutputConfig.Effort.MEDIUM)
        if (schema != null) {
            val s = BetaJsonOutputFormat.Schema.builder()
            schema.forEach { (k, v) -> s.putAdditionalProperty(k, JsonValue.from(v)) }
            oc.format(BetaJsonOutputFormat.builder().schema(s.build()).build())
        }
        b.outputConfig(oc.build())

        turns.forEachIndexed { i, t ->
            if (t.role == "user") {
                val blocks = mutableListOf<BetaContentBlockParam>()
                if (i == 0 && source != null) {
                    if (source.pdfBase64 != null) {
                        blocks += BetaContentBlockParam.ofDocument(
                            BetaRequestDocumentBlock.builder()
                                .source(BetaBase64PdfSource.builder().data(source.pdfBase64).build())
                                .title(source.title)
                                .build()
                        )
                    }
                    if (source.text.isNotBlank()) {
                        blocks += BetaContentBlockParam.ofText("<자료 제목=\"${source.title}\">\n${source.text}\n</자료>")
                    }
                }
                blocks += BetaContentBlockParam.ofText(t.text)
                b.addUserMessageOfContentBlockParams(blocks)
            } else {
                b.addAssistantMessage(t.text)
            }
        }

        val out = StringBuilder()
        var stop: String? = null
        try {
            client.beta().messages().createStreaming(b.build()).use { stream ->
                stream.stream().forEach { ev ->
                    ev.contentBlockDelta().flatMap { it.delta().text() }.ifPresent {
                        out.append(it.text())
                        onText(out.toString())
                    }
                    ev.messageDelta().flatMap { it.delta().stopReason() }.ifPresent { stop = it.toString() }
                }
            }
        } catch (e: UnauthorizedException) {
            throw ClaudeError("API 키가 올바르지 않습니다. 설정에서 다시 입력해 주세요.")
        } catch (e: RateLimitException) {
            throw ClaudeError("요청이 너무 많습니다. 잠시 후 다시 시도해 주세요.")
        } catch (e: AnthropicServiceException) {
            throw ClaudeError("Claude 오류 (${e.statusCode()}): ${e.message}")
        } catch (e: AnthropicIoException) {
            throw ClaudeError("네트워크에 연결할 수 없습니다.")
        }
        if (stop == "refusal") throw ClaudeError("Claude가 이 요청에 답하지 않았습니다.")
        if (stop == "max_tokens") out.append("\n\n(답변이 길어서 중간에 끊겼습니다)")
        return out.toString()
    }

    companion object {
        const val DEFAULT_MODEL = "claude-opus-5-5"
    }
}
