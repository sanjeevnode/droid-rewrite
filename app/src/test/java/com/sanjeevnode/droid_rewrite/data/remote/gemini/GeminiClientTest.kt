package com.sanjeevnode.droid_rewrite.data.remote.gemini

import android.app.Application
import com.sanjeevnode.droid_rewrite.data.local.ModelQuirksDataSource
import com.sanjeevnode.droid_rewrite.data.remote.FakeHttpTransport
import com.sanjeevnode.droid_rewrite.data.remote.FakeStreamingResponse
import com.sanjeevnode.droid_rewrite.data.remote.FakeStreamingResponse.HangMode
import com.sanjeevnode.droid_rewrite.data.remote.rewriteErrorOf
import com.sanjeevnode.droid_rewrite.data.remote.sseData
import com.sanjeevnode.droid_rewrite.domain.model.Provider
import com.sanjeevnode.droid_rewrite.domain.model.RewriteError
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.net.SocketTimeoutException
import java.net.UnknownHostException

/** Robolectric for the real org.json (the JVM unit-test android.jar only has stubs). */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class)
class GeminiClientTest {
    private val transport = FakeHttpTransport()
    private val quirks = FakeModelQuirks()
    private val client = GeminiClient(transport, quirks)

    private val key = "AIzaSyTestKeyTestKeyTestKey123456789"
    private val model = "gemini-2.5-flash"
    private val streamUrl = "https://generativelanguage.googleapis.com/v1beta/models/gemini-2.5-flash:streamGenerateContent?alt=sse"

    private fun chunk(vararg texts: String): String {
        val parts = texts.joinToString(",") { JSONObject().put("text", it).toString() }
        return """{"candidates": [{"content": {"parts": [$parts], "role": "model"}, "index": 0}]}"""
    }

    private val budgetRejected =
        """{"error": {"code": 400, "message": "Unable to submit request because thinking is not supported by this model.", "status": "INVALID_ARGUMENT"}}"""

    private suspend fun rewrite() = client.rewrite(key, model, "Be plain.", "Some text", 30_000).toList()

    private suspend fun rewriteError(): RewriteError = rewriteErrorOf { rewrite() }

    private fun body(index: Int) = JSONObject(transport.requests[index].body.orEmpty())

    @Test
    fun rewriteRequestPutsThePromptInSystemInstructionAndAsksForNoThinking() = runTest {
        transport.enqueueStream(200, sseData(chunk("Done")))

        rewrite()

        val request = transport.requests.single()
        assertEquals("POST", request.method)
        assertEquals(streamUrl, request.url)
        assertEquals(key, request.headers["x-goog-api-key"])
        assertEquals(30_000, request.timeoutMillis)
        assertFalse(request.url.contains(key))
        val body = body(0)
        assertEquals("Be plain.", body.getJSONObject("systemInstruction").getJSONArray("parts").getJSONObject(0).getString("text"))
        val content = body.getJSONArray("contents").getJSONObject(0)
        assertEquals("user", content.getString("role"))
        assertEquals("Some text", content.getJSONArray("parts").getJSONObject(0).getString("text"))
        assertEquals(0, body.getJSONObject("generationConfig").getJSONObject("thinkingConfig").getInt("thinkingBudget"))
    }

    @Test
    fun blankSystemPromptIsLeftOut() = runTest {
        transport.enqueueStream(200, sseData(chunk("Done")))
        client.rewrite(key, model, " ", "Some text", 30_000).toList()
        assertFalse(body(0).has("systemInstruction"))
    }

    @Test
    fun streamsTheTextOfEveryPartInOrder() = runTest {
        val thought = """{"candidates": [{"content": {"parts": [{"text": "thinking…", "thought": true}, {"text": "!"}]}}]}"""
        val final = """{"candidates": [{"content": {"parts": [{"text": " Bye"}]}, "finishReason": "STOP"}], "usageMetadata": {}}"""
        val response = transport.enqueueStream(200, ": keep-alive\n\n" + sseData(chunk("Hel", "lo"), chunk(""), thought, final))

        assertEquals(listOf("Hello", "!", " Bye"), rewrite())
        assertEquals(1, response.closeCount)
    }

    @Test
    fun thinkingBudgetRejectionRetriesOnceWithoutGenerationConfigAndRemembersTheModel() = runTest {
        val rejected = transport.enqueueStream(400, budgetRejected)
        transport.enqueueStream(200, sseData(chunk("Fine")))

        assertEquals(listOf("Fine"), rewrite())

        assertEquals(2, transport.requests.size)
        assertTrue(body(0).has("generationConfig"))
        assertFalse(body(1).has("generationConfig"))
        assertEquals("Be plain.", body(1).getJSONObject("systemInstruction").getJSONArray("parts").getJSONObject(0).getString("text"))
        assertEquals(setOf(model), quirks.marked)
        assertEquals(1, rejected.closeCount)
    }

    @Test
    fun keyErrorIsNotRetried() = runTest {
        transport.enqueueStream(400, """{"error": {"code": 400, "message": "API key not valid. Please pass a valid API key.", "details": [{"reason": "API_KEY_INVALID"}]}}""")

        val error = rewriteError()

        assertEquals(RewriteError.InvalidKey(Provider.GEMINI, "API key not valid. Please pass a valid API key.", 400), error)
        assertEquals(1, transport.requests.size)
        assertTrue(quirks.marked.isEmpty())
    }

    @Test
    fun rememberedModelIsAskedWithoutGenerationConfigFirst() = runTest {
        quirks.marked += model
        transport.enqueueStream(200, sseData(chunk("Fine")))

        assertEquals(listOf("Fine"), rewrite())

        assertEquals(1, transport.requests.size)
        assertFalse(body(0).has("generationConfig"))
    }

    @Test
    fun rememberedModelIsNotRetriedOn400() = runTest {
        quirks.marked += model
        transport.enqueueStream(400, budgetRejected)

        assertTrue(rewriteError() is RewriteError.BadRequest)
        assertEquals(1, transport.requests.size)
    }

    @Test
    fun retryThatFailsWith400TooIsNotRememberedAndSurfacesTheError() = runTest {
        transport.enqueueStream(400, budgetRejected)
        transport.enqueueStream(400, """{"error": {"code": 400, "message": "Developer instruction is not enabled.", "status": "INVALID_ARGUMENT"}}""")

        assertEquals(RewriteError.BadRequest(Provider.GEMINI, "Developer instruction is not enabled.", 400), rewriteError())
        assertEquals(2, transport.requests.size)
        assertTrue(quirks.marked.isEmpty())
    }

    @Test
    fun blockedPromptIsBadRequestWithTheReason() = runTest {
        transport.enqueueStream(200, sseData("""{"promptFeedback": {"blockReason": "SAFETY", "safetyRatings": []}}"""))

        val error = rewriteError()

        assertTrue(error is RewriteError.BadRequest)
        assertTrue(error.detail.orEmpty(), error.detail.orEmpty().contains("blockReason: SAFETY"))
    }

    @Test
    fun safetyFinishIsBadRequestWithTheReason() = runTest {
        transport.enqueueStream(200, sseData("""{"candidates": [{"finishReason": "SAFETY", "index": 0, "safetyRatings": []}]}"""))

        val error = rewriteError()

        assertTrue(error is RewriteError.BadRequest)
        assertTrue(error.detail.orEmpty(), error.detail.orEmpty().contains("finishReason: SAFETY"))
    }

    @Test
    fun aResponseCutOffByTheOutputLimitIsTruncatedNotAResult() = runTest {
        val cutOff = """{"candidates": [{"content": {"parts": [{"text": " and then"}], "role": "model"}, "finishReason": "MAX_TOKENS"}]}"""
        transport.enqueueStream(200, sseData(chunk("The start of a long"), cutOff))

        assertEquals(RewriteError.Truncated(Provider.GEMINI, model), rewriteError())
    }

    @Test
    fun streamWithoutTextIsEmptyResponse() = runTest {
        transport.enqueueStream(200, sseData("""{"candidates": [{"content": {"parts": [], "role": "model"}, "finishReason": "STOP"}]}"""))
        assertEquals(RewriteError.EmptyResponse(Provider.GEMINI), rewriteError())
    }

    @Test
    fun errorChunkInsideTheStreamIsMapped() = runTest {
        transport.enqueueStream(200, sseData(chunk("Hal"), """{"error": {"code": 503, "message": "The model is overloaded.", "status": "UNAVAILABLE"}}"""))
        assertEquals(RewriteError.Overloaded(Provider.GEMINI, model, "The model is overloaded.", 503), rewriteError())
    }

    @Test
    fun notFoundIsModelUnavailableWithTheApiMessage() = runTest {
        transport.enqueueStream(404, """{"error": {"code": 404, "message": "This model is no longer available to new users.", "status": "NOT_FOUND"}}""")
        assertEquals(RewriteError.ModelUnavailable(Provider.GEMINI, model, "This model is no longer available to new users."), rewriteError())
        assertEquals(1, transport.requests.size)
    }

    @Test
    fun readStallIsTimeout() = runTest {
        transport.enqueueStream(FakeStreamingResponse(200, null, listOf("data: ${chunk("Hel")}", ""), failure = SocketTimeoutException("Read timed out")))
        assertEquals(RewriteError.Timeout(Provider.GEMINI, 30), rewriteError())
    }

    @Test
    fun connectionFailureIsNetwork() = runTest {
        transport.enqueueStreamFailure(UnknownHostException("generativelanguage.googleapis.com"))
        assertTrue(rewriteError() is RewriteError.Network)
    }

    @Test
    fun cancellingTheCollectorClosesTheStream() = runTest {
        val response = transport.enqueueStream(FakeStreamingResponse(200, null, listOf("data: ${chunk("Hel")}", ""), atEnd = HangMode.Hang))
        val received = mutableListOf<String>()

        val job = launch { client.rewrite(key, model, "Be plain.", "Some text", 30_000).collect { received += it } }
        runCurrent()
        assertEquals(listOf("Hel"), received)
        assertEquals(0, response.closeCount)

        job.cancel()
        runCurrent()

        assertTrue(job.isCancelled)
        assertEquals(1, response.closeCount)
    }

    @Test
    fun listModelsFollowsPagesAndFilters() = runTest {
        transport.enqueueGet(
            200,
            """{"models": [
                {"name": "models/gemini-2.5-pro", "supportedGenerationMethods": ["generateContent", "countTokens"]},
                {"name": "models/gemini-embedding-001", "supportedGenerationMethods": ["embedContent"]},
                {"name": "models/gemini-2.5-flash-preview-tts", "supportedGenerationMethods": ["generateContent"]}
            ], "nextPageToken": "page two/="}""",
        )
        transport.enqueueGet(
            200,
            """{"models": [
                {"name": "models/gemma-3-27b-it", "supportedGenerationMethods": ["generateContent"]},
                {"name": "models/gemini-2.5-flash", "supportedGenerationMethods": ["generateContent"]}
            ]}""",
        )

        assertEquals(listOf("gemini-2.5-flash", "gemini-2.5-pro", "gemma-3-27b-it"), client.listModels(key))

        assertEquals(
            listOf(
                "https://generativelanguage.googleapis.com/v1beta/models?pageSize=1000",
                "https://generativelanguage.googleapis.com/v1beta/models?pageSize=1000&pageToken=page%20two%2F%3D",
            ),
            transport.requests.map { it.url },
        )
        assertTrue(transport.requests.all { it.method == "GET" && it.headers["x-goog-api-key"] == key })
    }

    @Test
    fun listModelsWithAnInvalidKeyIsInvalidKey() = runTest {
        transport.enqueueGet(400, """{"error": {"code": 400, "message": "API key not valid. Please pass a valid API key.", "status": "INVALID_ARGUMENT"}}""")
        try {
            client.listModels(key)
            fail("Expected InvalidKey")
        } catch (e: RewriteError.InvalidKey) {
            assertEquals(400, e.httpStatus)
        }
    }

    @Test
    fun listModelsWithAnUnreadableBodyIsServerError() = runTest {
        transport.enqueueGet(200, "<html>captive portal</html>")
        try {
            client.listModels(key)
            fail("Expected Server")
        } catch (e: RewriteError.Server) {
            assertEquals(200, e.httpStatus)
        }
    }

    @Test
    fun gemmaGetsThePromptBeforeTheTextAndNoGenerationConfig() = runTest {
        transport.enqueueStream(200, sseData(chunk("Fine")))

        assertEquals(listOf("Fine"), client.rewrite(key, "gemma-3-27b-it", "Be plain.", "Some text", 30_000).toList())

        val request = transport.requests.single()
        assertEquals("https://generativelanguage.googleapis.com/v1beta/models/gemma-3-27b-it:streamGenerateContent?alt=sse", request.url)
        val body = body(0)
        assertFalse(body.has("systemInstruction"))
        assertFalse(body.has("generationConfig"))
        val content = body.getJSONArray("contents").getJSONObject(0)
        assertEquals("user", content.getString("role"))
        assertEquals("Be plain.\n\nSome text", content.getJSONArray("parts").getJSONObject(0).getString("text"))
        assertEquals(0, quirks.reads)
        assertTrue(quirks.marked.isEmpty())
    }

    @Test
    fun gemmaWithABlankPromptSendsOnlyTheText() = runTest {
        transport.enqueueStream(200, sseData(chunk("Fine")))

        client.rewrite(key, "gemma-3-27b-it", " ", "Some text", 30_000).toList()

        val parts = body(0).getJSONArray("contents").getJSONObject(0).getJSONArray("parts")
        assertEquals("Some text", parts.getJSONObject(0).getString("text"))
    }

    @Test
    fun unreadableQuirksStillRewriteWithTheThinkingBudget() = runTest {
        quirks.failure = IllegalStateException("store unavailable")
        transport.enqueueStream(200, sseData(chunk("Fine")))

        assertEquals(listOf("Fine"), rewrite())
        assertTrue(body(0).has("generationConfig"))
    }

    @Test
    fun unwritableQuirksStillReturnTheRetriedRewrite() = runTest {
        transport.enqueueStream(400, budgetRejected)
        val retry = transport.enqueueStream(200, sseData(chunk("Fine")))
        quirks.failure = IllegalStateException("store unavailable")

        assertEquals(listOf("Fine"), rewrite())
        assertEquals(2, transport.requests.size)
        assertEquals(1, retry.closeCount)
    }

    private class FakeModelQuirks : ModelQuirksDataSource {
        val marked = mutableSetOf<String>()
        var reads = 0
            private set

        /** When set, every call throws it (a broken store). */
        var failure: Exception? = null

        override suspend fun rejectsThinkingBudget(model: String): Boolean {
            reads++
            failure?.let { throw it }
            return model in marked
        }

        override suspend fun markRejectsThinkingBudget(model: String) {
            failure?.let { throw it }
            marked += model
        }
    }
}
