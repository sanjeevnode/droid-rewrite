package com.sanjeevnode.droid_rewrite.data.remote.anthropic

import com.sanjeevnode.droid_rewrite.data.remote.LlmClient
import com.sanjeevnode.droid_rewrite.data.remote.MODEL_LIST_TIMEOUT_MILLIS
import com.sanjeevnode.droid_rewrite.data.remote.ProviderHttp
import com.sanjeevnode.droid_rewrite.data.remote.error.RemoteErrorMapper
import com.sanjeevnode.droid_rewrite.data.remote.http.HttpTransport
import com.sanjeevnode.droid_rewrite.data.remote.objects
import com.sanjeevnode.droid_rewrite.data.remote.parseJsonObject
import com.sanjeevnode.droid_rewrite.data.remote.sse.SseEvent
import com.sanjeevnode.droid_rewrite.data.remote.stringOrNull
import com.sanjeevnode.droid_rewrite.domain.model.Provider
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder

/**
 * Anthropic Messages API client (`api.anthropic.com/v1`), authenticated with `x-api-key` and
 * `anthropic-version: 2023-06-01`. The personality prompt is the top-level `system` field.
 */
class AnthropicClient(
    transport: HttpTransport,
    private val listTimeoutMillis: Int = MODEL_LIST_TIMEOUT_MILLIS,
) : LlmClient {
    private val http = ProviderHttp(Provider.ANTHROPIC, transport)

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
            val response = http.openStream(MESSAGES_URL, headers(apiKey), requestBody(model, system, text), timeoutMillis)
            http.emitDeltas(this, response, model, apiKey, timeoutMillis) { event -> textOf(event, model, apiKey) }
        }

    /** The text of a `content_block_delta` / `text_delta` event; an `error` event throws. */
    private fun textOf(event: SseEvent, model: String, apiKey: String): String? {
        val data = parseJsonObject(event.data) ?: return null
        return when (data.stringOrNull("type") ?: event.event) {
            "error" -> throw RemoteErrorMapper.fromStreamError(Provider.ANTHROPIC, event.data, model, apiKey)
            "content_block_delta" -> data.optJSONObject("delta")
                ?.takeIf { it.stringOrNull("type") == "text_delta" }
                ?.stringOrNull("text")
            else -> null
        }
    }

    private fun requestBody(model: String, system: String, text: String): String {
        val body = JSONObject()
            .put("model", model)
            .put("max_tokens", MAX_TOKENS)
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
        /** Fits every Claude model's output limit (older ones allow 4096); about 3,000 words is plenty for a rewrite. */
        const val MAX_TOKENS = 4096
        private const val MAX_PAGES = 20
    }
}
