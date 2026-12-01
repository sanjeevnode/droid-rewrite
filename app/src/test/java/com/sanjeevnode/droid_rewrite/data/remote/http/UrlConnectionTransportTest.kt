package com.sanjeevnode.droid_rewrite.data.remote.http

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.io.Closeable
import java.io.IOException
import java.io.InputStream
import java.net.InetAddress
import java.net.ServerSocket
import java.net.Socket
import java.net.SocketTimeoutException
import java.util.concurrent.CompletableFuture
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executor
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.TimeUnit
import kotlin.concurrent.thread

/** Runs the real transport against a one-connection HTTP server on the loopback interface. */
class UrlConnectionTransportTest {
    private val transport = UrlConnectionTransport()
    private var server: OneShotServer? = null

    @After
    fun tearDown() {
        server?.close()
    }

    private fun serve(respond: OneShotServer.(Socket) -> Unit) = OneShotServer(respond).also { server = it }

    @Test
    fun getSendsTheHeadersAndReturnsTheUtf8Body() = runBlocking {
        val server = serve { socket -> socket.respond(200, "{\"text\":\"héllo ✓\"}") }

        val response = transport.get("${server.url}/models?pageSize=1000", mapOf("x-goog-api-key" to "secret"), REQUEST_TIMEOUT_MILLIS)

        assertEquals(200, response.status)
        assertEquals("{\"text\":\"héllo ✓\"}", response.body)
        val request = server.request()
        assertEquals("GET /models?pageSize=1000 HTTP/1.1", request.line)
        assertEquals("secret", request.headers["x-goog-api-key"])
    }

    @Test
    fun getReturnsTheErrorBodyForAnErrorStatus() = runBlocking {
        val server = serve { socket -> socket.respond(404, "{\"error\":{\"message\":\"gone\"}}") }

        val response = transport.get(server.url, emptyMap(), REQUEST_TIMEOUT_MILLIS)

        assertEquals(404, response.status)
        assertEquals("{\"error\":{\"message\":\"gone\"}}", response.body)
    }

    @Test
    fun postStreamSendsJsonAndStreamsTheBodyLineByLine() = runBlocking {
        val server = serve { socket -> socket.respondStream("data: a\n\ndata: ü\r\n\r\n") }

        val response = transport.postStream("${server.url}/v1/messages", mapOf("x-api-key" to "k"), "{\"text\":\"héllo ✓\"}", REQUEST_TIMEOUT_MILLIS)

        assertEquals(200, response.status)
        assertNull(response.errorBody)
        val lines = mutableListOf<String>()
        while (true) lines += response.lines.readLine() ?: break
        assertEquals(listOf("data: a", "", "data: ü", ""), lines)
        response.close()
        response.close()

        val request = server.request()
        assertEquals("POST /v1/messages HTTP/1.1", request.line)
        assertEquals("application/json", request.headers["content-type"])
        assertEquals("k", request.headers["x-api-key"])
        assertEquals("{\"text\":\"héllo ✓\"}", request.body)
    }

    @Test
    fun postStreamReturnsTheErrorBodyForAnErrorStatus() = runBlocking {
        val server = serve { socket -> socket.respond(400, "{\"error\":{\"message\":\"API key not valid\"}}") }

        val response = transport.postStream(server.url, emptyMap(), "{}", REQUEST_TIMEOUT_MILLIS)

        assertEquals(400, response.status)
        assertEquals("{\"error\":{\"message\":\"API key not valid\"}}", response.errorBody)
        assertNull(response.lines.readLine())
        response.close()
    }

    @Test
    fun aStalledReadThrowsSocketTimeout() = runBlocking {
        val server = serve { socket -> socket.respondStream("data: a\n", holdOpen = true) }
        val response = transport.postStream(server.url, emptyMap(), "{}", 300)

        assertEquals("data: a", response.lines.readLine())
        try {
            response.lines.readLine()
            fail("Expected SocketTimeoutException")
        } catch (_: SocketTimeoutException) {
            // Expected: nothing arrived within the timeout.
        } finally {
            response.close()
        }
    }

    @Test
    fun cancellingAPendingReadDisconnectsAtOnce() = runBlocking {
        val server = serve { socket -> socket.respondStream("data: a\n", holdOpen = true) }
        val response = transport.postStream(server.url, emptyMap(), "{}", 20_000)
        assertEquals("data: a", response.lines.readLine())

        val pending = async(Dispatchers.Default, start = CoroutineStart.UNDISPATCHED) { response.lines.readLine() }
        delay(200)
        pending.cancel()

        withTimeout(WAIT_SECONDS * 1_000) { pending.join() }
        assertTrue(pending.isCancelled)
        assertTrue("The server should see the connection close", server.clientClosed.await(WAIT_SECONDS, TimeUnit.SECONDS))
    }

    @Test
    fun cancellingWhileWaitingForTheResponseDisconnectsAtOnce() = runBlocking {
        val server = serve { socket -> awaitClientClose(socket) }

        val pending = async(Dispatchers.Default) { transport.postStream(server.url, emptyMap(), "{}", 20_000) }
        server.request()
        delay(200)
        pending.cancel()

        withTimeout(WAIT_SECONDS * 1_000) { pending.join() }
        assertTrue(pending.isCancelled)
        assertTrue("The server should see the connection close", server.clientClosed.await(WAIT_SECONDS, TimeUnit.SECONDS))
    }

    @Test
    fun cancellingJustAsTheResponseArrivesStillDisconnects() {
        // The server answers only once the caller has suspended. A response that arrived first would be returned on
        // the caller's own task (withContext does not suspend when its block has already finished), and there would
        // be no hand-back to cancel.
        val callerSuspended = CountDownLatch(1)
        val server = serve { socket ->
            check(callerSuspended.await(WAIT_SECONDS, TimeUnit.SECONDS)) { "The caller never suspended" }
            socket.respondStream("data: a\n", holdOpen = true)
        }
        val tasks = LinkedBlockingQueue<Runnable>()
        val caller = Executor(tasks::put).asCoroutineDispatcher()
        val job = CoroutineScope(caller).launch { transport.postStream(server.url, emptyMap(), "{}", 20_000) }

        // Start the caller: it sends the request and suspends while the I/O dispatcher waits for the response.
        tasks.take().run()
        assertTrue("The caller should be waiting for the response", job.isActive)
        callerSuspended.countDown()
        // The next task hands the open response back to the caller. Cancel the caller before it runs.
        val handBack = checkNotNull(tasks.poll(WAIT_SECONDS, TimeUnit.SECONDS)) { "The response never arrived" }
        job.cancel()
        handBack.run()
        while (true) tasks.poll(200, TimeUnit.MILLISECONDS)?.run() ?: break

        assertTrue(job.isCancelled)
        assertTrue("The server should see the connection close", server.clientClosed.await(WAIT_SECONDS, TimeUnit.SECONDS))
    }

    @Test
    fun aRefusedConnectionThrowsIOException() = runBlocking {
        val port = ServerSocket(0, 1, InetAddress.getLoopbackAddress()).use { it.localPort }
        try {
            transport.postStream("http://127.0.0.1:$port/", emptyMap(), "{}", 2_000)
            fail("Expected IOException")
        } catch (_: IOException) {
            // Expected: nothing listens on the port.
        }
    }

    @Test
    fun aHeaderValueThatCannotBeSentFailsWithoutRepeatingTheValue() = runBlocking {
        try {
            transport.get("http://127.0.0.1:9/", mapOf("x-api-key" to "sk-secret-value\n"), 2_000)
            fail("Expected IllegalArgumentException")
        } catch (e: IllegalArgumentException) {
            val message = e.message.orEmpty()
            assertTrue(message, message.contains("x-api-key"))
            assertFalse(message, message.contains("secret"))
        }
    }

    /** What the server received. Header names are lower case. */
    class RecordedRequest(val line: String, val headers: Map<String, String>, val body: String)

    /** Accepts one connection, records its request, then runs [respond]. */
    class OneShotServer(respond: OneShotServer.(Socket) -> Unit) : Closeable {
        private val serverSocket = ServerSocket(0, 1, InetAddress.getLoopbackAddress())
        private val recorded = CompletableFuture<RecordedRequest>()
        val clientClosed = CountDownLatch(1)
        val url = "http://127.0.0.1:${serverSocket.localPort}"

        init {
            thread(isDaemon = true) {
                try {
                    serverSocket.accept().use { socket ->
                        recorded.complete(readRequest(socket.getInputStream()))
                        respond(socket)
                    }
                } catch (_: IOException) {
                    // The test closed the server.
                }
            }
        }

        fun request(): RecordedRequest = recorded.get(WAIT_SECONDS, TimeUnit.SECONDS)

        /** Blocks until the client closes the connection (a read returns end of stream or fails). */
        fun awaitClientClose(socket: Socket) {
            try {
                val input = socket.getInputStream()
                do {
                    val byte = input.read()
                } while (byte >= 0)
            } catch (_: IOException) {
                // A reset also means the client is gone.
            }
            clientClosed.countDown()
        }

        fun Socket.respond(status: Int, body: String) {
            val bytes = body.toByteArray(Charsets.UTF_8)
            val head = "HTTP/1.1 $status X\r\nContent-Type: application/json; charset=utf-8\r\n" +
                "Content-Length: ${bytes.size}\r\nConnection: close\r\n\r\n"
            getOutputStream().apply {
                write(head.toByteArray(Charsets.US_ASCII))
                write(bytes)
                flush()
            }
        }

        /** Sends a 200 event stream without a length; with [holdOpen] it then waits for the client to hang up. */
        fun Socket.respondStream(body: String, holdOpen: Boolean = false) {
            val head = "HTTP/1.1 200 OK\r\nContent-Type: text/event-stream\r\nConnection: close\r\n\r\n"
            getOutputStream().apply {
                write(head.toByteArray(Charsets.US_ASCII))
                write(body.toByteArray(Charsets.UTF_8))
                flush()
            }
            if (holdOpen) awaitClientClose(this)
        }

        override fun close() {
            serverSocket.close()
        }

        private fun readRequest(input: InputStream): RecordedRequest {
            val head = ByteArrayOutputStream()
            while (!head.toString(Charsets.US_ASCII.name()).endsWith("\r\n\r\n")) {
                val byte = input.read()
                if (byte < 0) break
                head.write(byte)
            }
            val lines = head.toString(Charsets.US_ASCII.name()).trimEnd().split("\r\n")
            val headers = lines.drop(1).associate { line ->
                line.substringBefore(':').trim().lowercase() to line.substringAfter(':').trim()
            }
            val length = headers["content-length"]?.toInt() ?: 0
            val body = ByteArray(length)
            var read = 0
            while (read < length) {
                val count = input.read(body, read, length - read)
                if (count < 0) break
                read += count
            }
            return RecordedRequest(lines.first(), headers, String(body, Charsets.UTF_8))
        }
    }

    private companion object {
        /** Generous waits: they only run out when something is broken, and busy CI machines can be slow. */
        const val WAIT_SECONDS = 30L
        const val REQUEST_TIMEOUT_MILLIS = 30_000
    }
}
