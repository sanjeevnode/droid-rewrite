package com.sanjeevnode.droid_rewrite.data.remote.openai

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
import com.sanjeevnode.droid_rewrite.domain.model.RewriteError
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import org.json.JSONArray
import org.json.JSONObject

/**
 * OpenAI client on the Chat Completions API (`api.openai.com/v1`), authenticated with `Authorization: Bearer`.
 * The personality prompt is the `system` message; nothing else (no tools, no reasoning settings) is sent.
 */
class OpenAiClient(
    transport: HttpTransport,
    private val listTimeoutMillis: Int = MODEL_LIST_TIMEOUT_MILLIS,
) : LlmClient {
    private val http = ProviderHttp(Provider.OPENAI, transport)

    override suspend fun listModels(apiKey: String): List<String> {
        val page = http.getJson(MODELS_URL, headers(apiKey), listTimeoutMillis, apiKey)
        val ids = page.optJSONArray("data").objects().mapNotNull { it.stringOrNull("id") }
        return OpenAiModelFilter.filter(ids)
    }

    override fun rewrite(apiKey: String, model: String, system: String, text: String, timeoutMillis: Int): Flow<String> =
        flow {
            val response = http.openStream(CHAT_COMPLETIONS_URL, headers(apiKey), requestBody(model, system, text), timeoutMillis)
            http.emitDeltas(this, response, model, apiKey, timeoutMillis) { event -> textOf(event, model, apiKey) }
        }

    /**
     * `choices[0].delta.content` of one chunk. An `error` chunk throws, and so does `finish_reason: length`: the
     * output limit cut the rewrite off.
     */
    private fun textOf(event: SseEvent, model: String, apiKey: String): String? {
        val chunk = parseJsonObject(event.data) ?: return null
        if (!chunk.isNull("error")) throw RemoteErrorMapper.fromStreamError(Provider.OPENAI, event.data, model, apiKey)
        val choice = chunk.optJSONArray("choices").objects().firstOrNull() ?: return null
        if (choice.stringOrNull("finish_reason") == LENGTH_FINISH_REASON) throw RewriteError.Truncated(Provider.OPENAI, model)
        return choice.optJSONObject("delta")?.stringOrNull("content")
    }

    private fun requestBody(model: String, system: String, text: String): String {
        val messages = JSONArray()
        if (system.isNotBlank()) messages.put(message("system", system))
        messages.put(message("user", text))
        return JSONObject()
            .put("model", model)
            .put("messages", messages)
            .put("stream", true)
            .toString()
    }

    private fun message(role: String, content: String) = JSONObject().put("role", role).put("content", content)

    private fun headers(apiKey: String) = mapOf(AUTHORIZATION_HEADER to "Bearer $apiKey")

    companion object {
        const val BASE_URL = "https://api.openai.com/v1"
        const val MODELS_URL = "$BASE_URL/models"
        const val CHAT_COMPLETIONS_URL = "$BASE_URL/chat/completions"
        const val AUTHORIZATION_HEADER = "Authorization"
        private const val LENGTH_FINISH_REASON = "length"
    }
}
