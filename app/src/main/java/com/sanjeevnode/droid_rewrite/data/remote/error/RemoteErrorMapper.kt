package com.sanjeevnode.droid_rewrite.data.remote.error

import com.sanjeevnode.droid_rewrite.data.remote.parseJsonObject
import com.sanjeevnode.droid_rewrite.data.remote.stringOrNull
import com.sanjeevnode.droid_rewrite.domain.model.Provider
import com.sanjeevnode.droid_rewrite.domain.model.RewriteError
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import java.io.IOException
import java.net.ConnectException
import java.net.NoRouteToHostException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import javax.net.ssl.SSLException

/**
 * The one place that turns provider failures into [RewriteError]s: HTTP error responses, `error` events inside
 * a stream, and network exceptions. Details are the provider's own `error.message`, trimmed to
 * [MAX_DETAIL_LENGTH] characters, with anything that looks like an API key removed.
 */
object RemoteErrorMapper {
    const val MAX_DETAIL_LENGTH = 300

    /** Maps a non-2xx response. [model] is the model the request was for, if any. */
    fun fromHttp(
        provider: Provider,
        httpStatus: Int,
        errorBody: String?,
        model: String?,
        apiKey: String? = null,
    ): RewriteError {
        val error = ProviderError.parse(errorBody)
        val detail = cleanDetail(error.message ?: plainTextOf(errorBody), apiKey)
        return when {
            httpStatus == 401 || httpStatus == 403 -> RewriteError.InvalidKey(provider, detail, httpStatus)
            provider == Provider.GEMINI && httpStatus == 400 && isGeminiKeyError(errorBody) ->
                RewriteError.InvalidKey(provider, detail, httpStatus)
            httpStatus == 404 -> RewriteError.ModelUnavailable(provider, model, detail)
            httpStatus == 429 -> RewriteError.QuotaExceeded(provider, model, detail)
            httpStatus == 503 || httpStatus == 529 || error.type == OVERLOADED_TYPE ->
                RewriteError.Overloaded(provider, model, detail, httpStatus)
            httpStatus in 400..499 -> RewriteError.BadRequest(provider, detail, httpStatus)
            else -> RewriteError.Server(provider, detail, httpStatus)
        }
    }

    /**
     * Maps an error that arrives inside a 2xx event stream (Anthropic `error` events, Gemini and OpenAI
     * `{"error": …}` chunks). The status comes from the error's numeric `code` when that is an HTTP error status,
     * else from its `type`; unknown errors count as 500.
     */
    fun fromStreamError(provider: Provider, data: String, model: String?, apiKey: String? = null): RewriteError {
        val error = ProviderError.parse(data)
        val status = error.code?.takeIf { it in HTTP_ERROR_STATUSES } ?: error.type?.let(STATUS_BY_TYPE::get) ?: 500
        return fromHttp(provider, status, data, model, apiKey)
    }

    /** Maps a transport failure. A stall is [RewriteError.Timeout]; the rest is [RewriteError.Network]. */
    fun fromIOException(provider: Provider, exception: IOException, timeoutMillis: Int): RewriteError =
        when (exception) {
            is SocketTimeoutException -> RewriteError.Timeout(provider, (timeoutMillis + 999) / 1000)
            // Fixed messages: exception messages can contain host names or URLs.
            is UnknownHostException -> RewriteError.Network(provider, "Could not find the server. Check your connection.")
            is ConnectException, is NoRouteToHostException ->
                RewriteError.Network(provider, "Could not connect to the server.")
            is SSLException -> RewriteError.Network(provider, "The secure connection failed.")
            else -> RewriteError.Network(provider, "The connection failed (${exception.javaClass.simpleName}).")
        }

    /** True when a Gemini 400 body is about the API key rather than the request. */
    fun isGeminiKeyError(errorBody: String?): Boolean =
        errorBody != null && GEMINI_KEY_ERROR_MARKERS.any { errorBody.contains(it, ignoreCase = true) }

    /** Trims, collapses whitespace, removes key-like tokens and limits the length. Blank becomes null. */
    fun cleanDetail(text: String?, apiKey: String? = null): String? {
        if (text.isNullOrBlank()) return null
        var cleaned = text
        if (apiKey != null && apiKey.length >= MIN_SECRET_LENGTH) cleaned = cleaned.replace(apiKey, REDACTED)
        cleaned = KEY_PATTERNS.fold(cleaned) { acc, pattern -> pattern.replace(acc, REDACTED) }
        cleaned = WHITESPACE.replace(cleaned, " ").trim()
        if (cleaned.isEmpty()) return null
        return if (cleaned.length <= MAX_DETAIL_LENGTH) cleaned else cleaned.take(MAX_DETAIL_LENGTH - 1).trimEnd() + "…"
    }

    /** A non-JSON body is used as the detail only when it is plain text, not an HTML error page. */
    private fun plainTextOf(body: String?): String? =
        body?.trim()?.takeUnless { it.isEmpty() || it.startsWith("<") || it.startsWith("{") || it.startsWith("[") }

    private val HTTP_ERROR_STATUSES = 400..599
    private const val OVERLOADED_TYPE = "overloaded_error"
    private const val REDACTED = "[redacted]"
    private const val MIN_SECRET_LENGTH = 8

    private val GEMINI_KEY_ERROR_MARKERS = listOf("API_KEY_INVALID", "API key not valid", "API_KEY_EXPIRED", "API key expired")

    private val KEY_PATTERNS = listOf(
        Regex("""sk-[A-Za-z0-9_*\-]{8,}"""),
        Regex("""AIza[0-9A-Za-z_\-]{20,}"""),
    )

    private val WHITESPACE = Regex("""\s+""")

    /** Error `type` strings (Anthropic, OpenAI) to the HTTP status they stand for. */
    private val STATUS_BY_TYPE = mapOf(
        "invalid_request_error" to 400,
        "authentication_error" to 401,
        "invalid_api_key" to 401,
        "permission_error" to 403,
        "not_found_error" to 404,
        "request_too_large" to 413,
        "rate_limit_error" to 429,
        "rate_limit_exceeded" to 429,
        "insufficient_quota" to 429,
        "api_error" to 500,
        "server_error" to 500,
        "overloaded_error" to 529,
    )
}

/** The fields of a provider's JSON error that the mapper uses. */
private class ProviderError(val message: String?, val type: String?, val code: Int?) {
    companion object {
        private val EMPTY = ProviderError(null, null, null)

        /**
         * Reads `{"error": {"message", "type", "code"}}` (OpenAI, Anthropic, Gemini; Gemini sometimes wraps it
         * in an array) or a bare `{"message"}`.
         */
        fun parse(body: String?): ProviderError {
            val root = rootObject(body) ?: return EMPTY
            val error = root.optJSONObject("error")
            if (error == null) {
                val message = root.stringOrNull("error") ?: root.stringOrNull("message")
                return ProviderError(message, null, null)
            }
            val code = (error.opt("code") as? Number)?.toInt()
            val type = error.stringOrNull("type") ?: (error.opt("code") as? String)
            return ProviderError(error.stringOrNull("message"), type, code)
        }

        private fun rootObject(body: String?): JSONObject? {
            val trimmed = body?.trim() ?: return null
            if (!trimmed.startsWith("[")) return parseJsonObject(trimmed)
            return try {
                JSONArray(trimmed).optJSONObject(0)
            } catch (_: JSONException) {
                null
            }
        }
    }
}
