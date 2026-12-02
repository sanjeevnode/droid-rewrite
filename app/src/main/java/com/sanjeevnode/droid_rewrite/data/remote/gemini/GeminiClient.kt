package com.sanjeevnode.droid_rewrite.data.remote.gemini

import com.sanjeevnode.droid_rewrite.data.local.ModelQuirksDataSource
import com.sanjeevnode.droid_rewrite.data.remote.LlmClient
import com.sanjeevnode.droid_rewrite.data.remote.MODEL_LIST_TIMEOUT_MILLIS
import com.sanjeevnode.droid_rewrite.data.remote.ProviderHttp
import com.sanjeevnode.droid_rewrite.data.remote.error.RemoteErrorMapper
import com.sanjeevnode.droid_rewrite.data.remote.http.HttpTransport
import com.sanjeevnode.droid_rewrite.data.remote.http.StreamingResponse
import com.sanjeevnode.droid_rewrite.data.remote.objects
import com.sanjeevnode.droid_rewrite.data.remote.parseJsonObject
import com.sanjeevnode.droid_rewrite.data.remote.sse.SseEvent
import com.sanjeevnode.droid_rewrite.data.remote.stringOrNull
import com.sanjeevnode.droid_rewrite.data.remote.strings
import com.sanjeevnode.droid_rewrite.domain.model.Provider
import com.sanjeevnode.droid_rewrite.domain.model.RewriteError
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder

/**
 * Gemini API client (`generativelanguage.googleapis.com/v1beta`), authenticated with `x-goog-api-key`.
 *
 * Rewrites first ask for `thinkingBudget: 0` (fast answers). Some models reject that with HTTP 400; on a 400
 * that is not a key error the request is retried once without `generationConfig`, and the model is remembered
 * in [quirks] (unless the retry fails with 400 too, which shows the config was not the problem). [quirks] is a
 * hint only: if it cannot be read or written, the rewrite goes on as if the model were not remembered.
 *
 * Gemma models reject `systemInstruction` ("Developer instruction is not enabled") and thinking settings, so
 * for them the personality prompt goes before the text in the user turn and no `generationConfig` is sent.
 */
class GeminiClient(
    transport: HttpTransport,
    private val quirks: ModelQuirksDataSource,
    private val listTimeoutMillis: Int = MODEL_LIST_TIMEOUT_MILLIS,
) : LlmClient {
    private val http = ProviderHttp(Provider.GEMINI, transport)

    override suspend fun listModels(apiKey: String): List<String> {
        val models = mutableListOf<GeminiModelInfo>()
        var pageToken: String? = null
        var pages = 0
        do {
            val url = MODELS_URL + pageToken?.let { "&pageToken=${encode(it)}" }.orEmpty()
            val page = http.getJson(url, headers(apiKey), listTimeoutMillis, apiKey)
            page.optJSONArray("models").objects().mapTo(models) { model ->
                GeminiModelInfo(
                    name = model.optString("name"),
                    supportedGenerationMethods = model.optJSONArray("supportedGenerationMethods").strings(),
                )
            }
            pageToken = page.stringOrNull("nextPageToken")?.takeIf(String::isNotBlank)
            pages++
        } while (pageToken != null && pages < MAX_PAGES)
        return GeminiModelFilter.filter(models)
    }

    override fun rewrite(apiKey: String, model: String, system: String, text: String, timeoutMillis: Int): Flow<String> =
        flow {
            val response = openRewrite(apiKey, model, system, text, timeoutMillis)
            http.emitDeltas(this, response, model, apiKey, timeoutMillis) { event -> textOf(event, model, apiKey) }
        }

    /** Opens the rewrite stream, falling back to no `generationConfig` for models that reject the thinking budget. */
    private suspend fun openRewrite(apiKey: String, model: String, system: String, text: String, timeoutMillis: Int): StreamingResponse {
        val url = "$BASE_URL/models/${encode(model)}:streamGenerateContent?alt=sse"
        val headers = headers(apiKey)
        if (model.startsWith(GEMMA_PREFIX)) {
            val body = requestBody(system, text, thinkingBudget = false, systemInstruction = false)
            return http.openStream(url, headers, body, timeoutMillis)
        }
        if (rememberedAsRejectingThinkingBudget(model)) {
            return http.openStream(url, headers, requestBody(system, text, thinkingBudget = false), timeoutMillis)
        }
        val first = http.openStream(url, headers, requestBody(system, text, thinkingBudget = true), timeoutMillis)
        if (first.status != 400 || RemoteErrorMapper.isGeminiKeyError(first.errorBody)) return first

        first.close()
        val retry = http.openStream(url, headers, requestBody(system, text, thinkingBudget = false), timeoutMillis)
        try {
            if (retry.status != 400) rememberRejectsThinkingBudget(model)
        } catch (e: Throwable) {
            retry.close()
            throw e
        }
        return retry
    }

    private suspend fun rememberedAsRejectingThinkingBudget(model: String): Boolean =
        try {
            quirks.rejectsThinkingBudget(model)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            false
        }

    private suspend fun rememberRejectsThinkingBudget(model: String) {
        try {
            quirks.markRejectsThinkingBudget(model)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            // Not remembered: the next rewrite with this model costs one extra request, nothing more.
        }
    }

    /**
     * The text of one stream chunk; throws for a blocked prompt or response, for error chunks, and for
     * `finishReason: MAX_TOKENS` (the output limit cut the rewrite off).
     */
    private fun textOf(event: SseEvent, model: String, apiKey: String): String? {
        val chunk = parseJsonObject(event.data) ?: return null
        if (chunk.optJSONObject("error") != null) {
            throw RemoteErrorMapper.fromStreamError(Provider.GEMINI, event.data, model, apiKey)
        }
        chunk.optJSONObject("promptFeedback")?.stringOrNull("blockReason")?.let { reason ->
            throw RewriteError.BadRequest(Provider.GEMINI, "Gemini blocked the request (blockReason: $reason).", null)
        }
        val candidate = chunk.optJSONArray("candidates").objects().firstOrNull() ?: return null
        val text = candidate.optJSONObject("content")?.optJSONArray("parts").objects()
            .filterNot { it.optBoolean("thought") }
            .mapNotNull { it.stringOrNull("text") }
            .joinToString("")
        val finishReason = candidate.stringOrNull("finishReason")
        if (finishReason in BLOCKED_FINISH_REASONS) {
            throw RewriteError.BadRequest(Provider.GEMINI, "Gemini blocked the response (finishReason: $finishReason).", null)
        }
        if (finishReason == MAX_TOKENS_FINISH_REASON) throw RewriteError.Truncated(Provider.GEMINI, model)
        return text
    }

    /**
     * The request body. With [systemInstruction] the prompt goes in `systemInstruction`; without it, it goes
     * before the text in the user turn, separated by a blank line. A blank prompt is left out either way.
     */
    private fun requestBody(system: String, text: String, thinkingBudget: Boolean, systemInstruction: Boolean = true): String {
        val body = JSONObject()
        val userText = when {
            system.isBlank() -> text
            systemInstruction -> {
                body.put("systemInstruction", JSONObject().put("parts", textParts(system)))
                text
            }
            else -> "$system\n\n$text"
        }
        body.put("contents", JSONArray().put(JSONObject().put("role", "user").put("parts", textParts(userText))))
        if (thinkingBudget) {
            body.put("generationConfig", JSONObject().put("thinkingConfig", JSONObject().put("thinkingBudget", 0)))
        }
        return body.toString()
    }

    private fun textParts(text: String) = JSONArray().put(JSONObject().put("text", text))

    private fun headers(apiKey: String) = mapOf(API_KEY_HEADER to apiKey)

    private fun encode(value: String) = URLEncoder.encode(value, Charsets.UTF_8.name()).replace("+", "%20")

    companion object {
        const val BASE_URL = "https://generativelanguage.googleapis.com/v1beta"
        const val MODELS_URL = "$BASE_URL/models?pageSize=1000"
        const val API_KEY_HEADER = "x-goog-api-key"
        private const val GEMMA_PREFIX = "gemma-"
        private const val MAX_PAGES = 20

        /** Finish reasons that mean Gemini withheld the output (safety and policy filters). */
        private val BLOCKED_FINISH_REASONS = setOf("SAFETY", "PROHIBITED_CONTENT", "BLOCKLIST", "SPII")

        /** The finish reason of a response the output limit cut off. */
        private const val MAX_TOKENS_FINISH_REASON = "MAX_TOKENS"
    }
}
