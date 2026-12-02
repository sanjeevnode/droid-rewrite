package com.sanjeevnode.droid_rewrite.data.remote.http

import java.io.Closeable

/**
 * The minimal HTTP client the provider clients need. The real one is [UrlConnectionTransport]; tests use a fake.
 *
 * Implementations are main-safe, decode bodies as UTF-8, use [timeoutMillis] for both connect and read, and
 * throw [java.io.IOException] for transport failures (a stall is [java.net.SocketTimeoutException]).
 * Cancelling the calling coroutine aborts the request.
 */
interface HttpTransport {
    /** Sends a GET. Returns the status and the body (the error body for a non-2xx status). */
    suspend fun get(url: String, headers: Map<String, String>, timeoutMillis: Int): HttpResponse

    /**
     * Sends a POST with a JSON [body] (`Content-Type: application/json`) and returns as soon as the response
     * headers arrive. For a 2xx status the body stays open for streaming; the caller must [StreamingResponse.close] it.
     */
    suspend fun postStream(url: String, headers: Map<String, String>, body: String, timeoutMillis: Int): StreamingResponse
}

/** A fully read response. */
class HttpResponse(val status: Int, val body: String) {
    val isSuccessful: Boolean get() = status in 200..299
}

/** A response whose body is read line by line, for server-sent events. */
interface StreamingResponse : Closeable {
    val status: Int

    /** The whole response body when [status] is not 2xx, else null. */
    val errorBody: String?

    /** The body's lines. Empty for a non-2xx status. */
    val lines: LineSource

    /** Ends the request and frees the connection. Safe to call from any thread, more than once. */
    override fun close()

    val isSuccessful: Boolean get() = status in 200..299
}

/** A source of text lines without their line terminators. */
fun interface LineSource {
    /** The next line, or null at the end of the stream. Cancelling the caller aborts a pending read. */
    suspend fun readLine(): String?
}
