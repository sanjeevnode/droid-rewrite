package com.sanjeevnode.droid_rewrite.data.remote.anthropic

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
import com.sanjeevnode.droid_rewrite.domain.model.Provider
import com.sanjeevnode.droid_rewrite.domain.model.RewriteError
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder
import java.util.concurrent.ConcurrentHashMap

/**
 * Anthropic Messages API client (`api.anthropic.com/v1`), authenticated with `x-api-key` and
 * `anthropic-version: 2023-06-01`. The personality prompt is the top-level `system` field.
 *
 * Rewrites ask for [MAX_TOKENS] output tokens. Older models allow fewer and answer HTTP 400 naming `max_tokens`;
 * the request is then sent once more with [FALLBACK_MAX_TOKENS], and the model is remembered for the rest of the
 * process. A stream that ends because it reached the limit (`stop_reason: max_tokens`) fails with
 * [RewriteError.Truncated] rather than passing for a whole rewrite.
 */
class AnthropicClient(
    transport: HttpTransport,
    private val listTimeoutMillis: Int = MODEL_LIST_TIMEOUT_MILLIS,
) : LlmClient {
    private val http = ProviderHttp(Provider.ANTHROPIC, transport)

    /** Models that rejected [MAX_TOKENS] in this process. */
    private val lowOutputLimitModels: MutableSet<String> = ConcurrentHashMap.newKeySet()

    override suspend fun listModels(apiKey: String): List<String> {
        val models = mutableListOf<AnthropicModelInfo>()
        var afterId: String? = null
        var pages = 0
        do {
            val url = MODELS_URL + afterId?.let { "&after_id=${URLEncoder.encode(it, Charsets.UTF_8.name())}" }.orEmpty()
            val page = http.getJson(url, headers(apiKey), listTimeoutMillis, apiKey)
            page.optJSONArray("data").objects().mapNotNullTo(models) { model ->
                model.stringOrNull("id")?.let { AnthropicModelInfo(type = model.stringOrNull("type"), id = it) }
            }
            afterId = page.stringOrNull("last_id")?.takeIf { page.optBoolean("has_more") && it.isNotBlank() }
            pages++
        } while (afterId != null && pages < MAX_PAGES)
        return AnthropicModelFilter.filter(models)
    }

    override fun rewrite(apiKey: String, model: String, system: String, text: String, timeoutMillis: Int): Flow<String> =
        flow {
            val response = openRewrite(apiKey, model, system, text, timeoutMillis)
            http.emitDeltas(this, response, model, apiKey, timeoutMillis) { event -> textOf(event, model, apiKey) }
        }

    /** Opens the rewrite stream, asking again with [FALLBACK_MAX_TOKENS] when the model rejects [MAX_TOKENS]. */
    private suspend fun openRewrite(apiKey: String, model: String, system: String, text: String, timeoutMillis: Int): StreamingResponse {
        val headers = headers(apiKey)
        if (model in lowOutputLimitModels) {
            return http.openStream(MESSAGES_URL, headers, requestBody(model, system, text, FALLBACK_MAX_TOKENS), timeoutMillis)
        }
        val first = http.openStream(MESSAGES_URL, headers, requestBody(model, system, text, MAX_TOKENS), timeoutMillis)
        if (first.status != HTTP_BAD_REQUEST || first.errorBody?.contains(MAX_TOKENS_FIELD) != true) return first
        first.close()
        lowOutputLimitModels += model
        return http.openStream(MESSAGES_URL, headers, requestBody(model, system, text, FALLBACK_MAX_TOKENS), timeoutMillis)
    }

    /**
     * The text of a `content_block_delta` / `text_delta` event; an `error` event throws, and so does a
     * `message_delta` that says the output limit cut the rewrite off.
     */
    private fun textOf(event: SseEvent, model: String, apiKey: String): String? {
        val data = parseJsonObject(event.data) ?: return null
        return when (data.stringOrNull("type") ?: event.event) {
            "error" -> throw RemoteErrorMapper.fromStreamError(Provider.ANTHROPIC, event.data, model, apiKey)
            "content_block_delta" -> data.optJSONObject("delta")
                ?.takeIf { it.stringOrNull("type") == "text_delta" }
                ?.stringOrNull("text")
            "message_delta" -> {
                if (data.optJSONObject("delta")?.stringOrNull("stop_reason") == MAX_TOKENS_FIELD) {
                    throw RewriteError.Truncated(Provider.ANTHROPIC, model)
                }
                null
            }
            else -> null
        }
    }

    private fun requestBody(model: String, system: String, text: String, maxTokens: Int): String {
        val body = JSONObject()
            .put("model", model)
            .put("max_tokens", maxTokens)
        if (system.isNotBlank()) body.put("system", system)
        return body
            .put("messages", JSONArray().put(JSONObject().put("role", "user").put("content", text)))
            .put("stream", true)
            .toString()
    }

    private fun headers(apiKey: String) = mapOf(API_KEY_HEADER to apiKey, VERSION_HEADER to API_VERSION)

    companion object {
        const val BASE_URL = "https://api.anthropic.com/v1"
        const val MODELS_URL = "$BASE_URL/models?limit=1000"
        const val MESSAGES_URL = "$BASE_URL/messages"
        const val API_KEY_HEADER = "x-api-key"
        const val VERSION_HEADER = "anthropic-version"
        const val API_VERSION = "2023-06-01"
        /** The output limit a rewrite asks for: about 6,000 words. */
        const val MAX_TOKENS = 8192

        /** The output limit for older models that allow no more than this. */
        const val FALLBACK_MAX_TOKENS = 4096
        private const val MAX_TOKENS_FIELD = "max_tokens"
        private const val HTTP_BAD_REQUEST = 400
        private const val MAX_PAGES = 20
    }
}
