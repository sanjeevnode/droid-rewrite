package com.sanjeevnode.droid_rewrite.data.remote.http

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.BufferedReader
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URI
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicReference

/**
 * [HttpTransport] on [HttpURLConnection]. Blocking work runs on [ioDispatcher]; cancelling the caller
 * disconnects the connection, which ends a pending connect or read at once.
 */
class UrlConnectionTransport(
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) : HttpTransport {

    override suspend fun get(url: String, headers: Map<String, String>, timeoutMillis: Int): HttpResponse =
        withContext(ioDispatcher) {
            val connection = open(url, "GET", headers, timeoutMillis)
            try {
                abortable(connection::disconnect) {
                    val status = connection.responseCode
                    val stream = if (status in 200..299) connection.inputStream else connection.errorStream
                    HttpResponse(status, stream.readText(Int.MAX_VALUE))
                }
            } finally {
                connection.disconnect()
            }
        }

    override suspend fun postStream(
        url: String,
        headers: Map<String, String>,
        body: String,
        timeoutMillis: Int,
    ): StreamingResponse {
        val opened = AtomicReference<StreamingResponse?>(null)
        try {
            return withContext(ioDispatcher) {
                val bytes = body.toByteArray(Charsets.UTF_8)
                val connection = open(url, "POST", headers + (CONTENT_TYPE to JSON), timeoutMillis).apply {
                    doOutput = true
                    setFixedLengthStreamingMode(bytes.size)
                }
                try {
                    abortable(connection::disconnect) {
                        connection.outputStream.use { it.write(bytes) }
                        val status = connection.responseCode
                        if (status in 200..299) {
                            ConnectionResponse(status, connection, connection.inputStream.bufferedReader(Charsets.UTF_8))
                                .also(opened::set)
                        } else {
                            val errorBody = connection.errorStream.readText(MAX_ERROR_BODY_CHARS)
                            connection.disconnect()
                            FailedResponse(status, errorBody)
                        }
                    }
                } catch (e: Throwable) {
                    connection.disconnect()
                    throw e
                }
            }
        } catch (e: CancellationException) {
            // withContext drops its result when the caller is cancelled just as the response arrives;
            // the open stream would then never be closed and the provider would keep generating.
            opened.get()?.close()
            throw e
        }
    }

    private fun open(url: String, method: String, headers: Map<String, String>, timeoutMillis: Int): HttpURLConnection =
        (URI(url).toURL().openConnection() as HttpURLConnection).apply {
            requestMethod = method
            connectTimeout = timeoutMillis
            readTimeout = timeoutMillis
            useCaches = false
            headers.forEach { (name, value) ->
                try {
                    setRequestProperty(name, value)
                } catch (_: IllegalArgumentException) {
                    // The platform's message repeats the value, which can be an API key.
                    throw IllegalArgumentException("The value of header $name has characters that are not allowed.")
                }
            }
        }

    /** A 2xx response streaming its body from the open [connection]. */
    private inner class ConnectionResponse(
        override val status: Int,
        private val connection: HttpURLConnection,
        private val reader: BufferedReader,
    ) : StreamingResponse {
        private val closed = AtomicBoolean(false)

        override val errorBody: String? = null

        override val lines = LineSource {
            withContext(ioDispatcher) { abortable(::close) { reader.readLine() } }
        }

        override fun close() {
            if (closed.compareAndSet(false, true)) connection.disconnect()
        }
    }

    /** A non-2xx response, already read and disconnected. */
    private class FailedResponse(override val status: Int, override val errorBody: String) : StreamingResponse {
        override val lines = LineSource { null }

        override fun close() = Unit
    }

    private companion object {
        const val CONTENT_TYPE = "Content-Type"
        const val JSON = "application/json"
        const val MAX_ERROR_BODY_CHARS = 64 * 1024

        /** Reads at most [maxChars] characters as UTF-8. A missing stream (no body) reads as "". */
        fun InputStream?.readText(maxChars: Int): String {
            if (this == null) return ""
            return bufferedReader(Charsets.UTF_8).use { reader ->
                val out = StringBuilder()
                val buffer = CharArray(8 * 1024)
                while (out.length < maxChars) {
                    val read = reader.read(buffer)
                    if (read < 0) break
                    out.appendRange(buffer, 0, minOf(read, maxChars - out.length))
                }
                out.toString()
            }
        }
    }
}
