package com.sanjeevnode.droid_rewrite.data.remote

import com.sanjeevnode.droid_rewrite.data.remote.http.HttpResponse
import com.sanjeevnode.droid_rewrite.data.remote.http.HttpTransport
import com.sanjeevnode.droid_rewrite.data.remote.http.LineSource
import com.sanjeevnode.droid_rewrite.data.remote.http.StreamingResponse
import com.sanjeevnode.droid_rewrite.domain.model.RewriteError
import kotlinx.coroutines.awaitCancellation
import java.io.IOException

/** Scripted [HttpTransport]: answers requests in order from queued responses and records every request. */
class FakeHttpTransport : HttpTransport {
    data class Request(
        val method: String,
        val url: String,
        val headers: Map<String, String>,
        val body: String?,
        val timeoutMillis: Int,
    )

    val requests = mutableListOf<Request>()
    private val getAnswers = ArrayDeque<() -> HttpResponse>()
    private val streamAnswers = ArrayDeque<() -> StreamingResponse>()

    fun enqueueGet(status: Int, body: String) = getAnswers.addLast { HttpResponse(status, body) }

    fun enqueueGetFailure(exception: IOException) = getAnswers.addLast { throw exception }

    /** Queues a streamed answer. For a 2xx [status] [body] is the SSE text; otherwise it is the error body. */
    fun enqueueStream(status: Int, body: String): FakeStreamingResponse =
        if (status in 200..299) enqueueStream(FakeStreamingResponse(status, null, body.sseLines()))
        else enqueueStream(FakeStreamingResponse(status, body, emptyList()))

    fun enqueueStream(response: FakeStreamingResponse): FakeStreamingResponse {
        streamAnswers.addLast { response }
        return response
    }

    fun enqueueStreamFailure(exception: IOException) = streamAnswers.addLast { throw exception }

    override suspend fun get(url: String, headers: Map<String, String>, timeoutMillis: Int): HttpResponse {
        requests += Request("GET", url, headers, null, timeoutMillis)
        return getAnswers.removeFirst().invoke()
    }

    override suspend fun postStream(
        url: String,
        headers: Map<String, String>,
        body: String,
        timeoutMillis: Int,
    ): StreamingResponse {
        requests += Request("POST", url, headers, body, timeoutMillis)
        return streamAnswers.removeFirst().invoke()
    }
}

/**
 * A streamed response that serves [lineList], then ends ([HangMode.End]), suspends until cancelled
 * ([HangMode.Hang]) or throws [failure].
 */
class FakeStreamingResponse(
    override val status: Int,
    override val errorBody: String?,
    private val lineList: List<String>,
    private val atEnd: HangMode = HangMode.End,
    private val failure: IOException? = null,
) : StreamingResponse {
    enum class HangMode { End, Hang }

    var closeCount = 0
        private set
    var linesRead = 0
        private set

    override val lines = LineSource {
        if (linesRead < lineList.size) return@LineSource lineList[linesRead++]
        failure?.let { throw it }
        if (atEnd == HangMode.Hang) awaitCancellation()
        null
    }

    override fun close() {
        closeCount++
    }
}

/** Splits SSE text into lines the way BufferedReader.readLine would. */
fun String.sseLines(): List<String> = removeSuffix("\n").split("\n")

/** SSE text with one `data:` event per element. */
fun sseData(vararg data: String): String = data.joinToString("") { "data: $it\n\n" }

/** Runs [block] and returns the [RewriteError] it throws; fails the test when it throws none. */
suspend fun rewriteErrorOf(block: suspend () -> Unit): RewriteError {
    try {
        block()
    } catch (e: RewriteError) {
        return e
    }
    throw AssertionError("Expected a RewriteError")
}
