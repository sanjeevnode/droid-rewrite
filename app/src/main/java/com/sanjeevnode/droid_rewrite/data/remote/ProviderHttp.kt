package com.sanjeevnode.droid_rewrite.data.remote

import com.sanjeevnode.droid_rewrite.data.remote.error.RemoteErrorMapper
import com.sanjeevnode.droid_rewrite.data.remote.http.HttpTransport
import com.sanjeevnode.droid_rewrite.data.remote.http.LineSource
import com.sanjeevnode.droid_rewrite.data.remote.http.StreamingResponse
import com.sanjeevnode.droid_rewrite.data.remote.sse.SseEvent
import com.sanjeevnode.droid_rewrite.data.remote.sse.SseReader
import com.sanjeevnode.droid_rewrite.domain.model.Provider
import com.sanjeevnode.droid_rewrite.domain.model.RewriteError
import kotlinx.coroutines.flow.FlowCollector
import org.json.JSONException
import org.json.JSONObject
import java.io.IOException

/** How long a model-list request may stall before it fails with RewriteError.Timeout. */
internal const val MODEL_LIST_TIMEOUT_MILLIS = 30_000

/**
 * The HTTP plumbing every provider client shares: calls [transport] and turns every failure into a
 * [RewriteError] for [provider] (network and timeout failures, error statuses, unreadable bodies), and streams
 * text deltas out of a server-sent-events response.
 */
internal class ProviderHttp(private val provider: Provider, private val transport: HttpTransport) {

    /** GETs [url] and parses the 2xx body as a JSON object. */
    suspend fun getJson(url: String, headers: Map<String, String>, timeoutMillis: Int, apiKey: String): JSONObject {
        checkHeaderValues(headers)
        val response = mapIo(timeoutMillis) { transport.get(url, headers, timeoutMillis) }
        if (!response.isSuccessful) {
            throw RemoteErrorMapper.fromHttp(provider, response.status, response.body, model = null, apiKey = apiKey)
        }
        return try {
            JSONObject(response.body)
        } catch (_: JSONException) {
            throw RewriteError.Server(provider, UNREADABLE_RESPONSE, response.status)
        }
    }

    /** POSTs [body] and returns the open response, whatever its status. The caller closes it. */
    suspend fun openStream(url: String, headers: Map<String, String>, body: String, timeoutMillis: Int): StreamingResponse {
        checkHeaderValues(headers)
        return mapIo(timeoutMillis) { transport.postStream(url, headers, body, timeoutMillis) }
    }

    /**
     * The API key is the only header value that comes from the user. A pasted key with a line break or a
     * non-ASCII character cannot be sent, and HttpURLConnection would reject it with an exception whose message
     * contains the key, so it fails here as [RewriteError.InvalidKey] without the value.
     */
    private fun checkHeaderValues(headers: Map<String, String>) {
        if (headers.values.any { value -> value.any { it !in HEADER_VALUE_CHARS } }) {
            throw RewriteError.InvalidKey(provider, KEY_NOT_SENDABLE, null)
        }
    }

    /**
     * Emits the text deltas of [response] to [collector] and closes the response when done, failed or
     * cancelled. A non-2xx status throws the mapped error. [parse] returns an event's text (null or empty for
     * events without text) and may throw a [RewriteError]. A stream without any text throws
     * [RewriteError.EmptyResponse].
     */
    suspend fun emitDeltas(
        collector: FlowCollector<String>,
        response: StreamingResponse,
        model: String,
        apiKey: String,
        timeoutMillis: Int,
        parse: (SseEvent) -> String?,
    ) = response.use {
        if (!response.isSuccessful) {
            throw RemoteErrorMapper.fromHttp(provider, response.status, response.errorBody, model, apiKey)
        }
        val lines = LineSource { mapIo(timeoutMillis) { response.lines.readLine() } }
        var emittedText = false
        SseReader.events(lines).collect { event ->
            val text = parse(event)
            if (!text.isNullOrEmpty()) {
                emittedText = true
                collector.emit(text)
            }
        }
        if (!emittedText) throw RewriteError.EmptyResponse(provider)
    }

    private suspend fun <T> mapIo(timeoutMillis: Int, call: suspend () -> T): T =
        try {
            call()
        } catch (e: IOException) {
            throw RemoteErrorMapper.fromIOException(provider, e, timeoutMillis)
        }

    private companion object {
        const val UNREADABLE_RESPONSE = "The server sent a response that could not be read."
        const val KEY_NOT_SENDABLE = "The API key contains a line break or a character that is not allowed. Paste the key again."

        /** Printable ASCII, the characters a header value can safely carry. */
        val HEADER_VALUE_CHARS = ' '..'~'
    }
}
