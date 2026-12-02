package com.sanjeevnode.droid_rewrite.data.remote.openai

import android.app.Application
import com.sanjeevnode.droid_rewrite.data.remote.FakeHttpTransport
import com.sanjeevnode.droid_rewrite.data.remote.rewriteErrorOf
import com.sanjeevnode.droid_rewrite.data.remote.sseData
import com.sanjeevnode.droid_rewrite.domain.model.Provider
import com.sanjeevnode.droid_rewrite.domain.model.RewriteError
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.runTest
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Robolectric for the real org.json (the JVM unit-test android.jar only has stubs). */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class)
class OpenAiClientTest {
    private val transport = FakeHttpTransport()
    private val client = OpenAiClient(transport)

    private val key = "sk-proj-testtesttesttest"
    private val model = "gpt-5.1"

    private fun delta(content: String?): String {
        val delta = JSONObject().put("content", content ?: JSONObject.NULL)
        return JSONObject().put("choices", JSONArray().put(JSONObject().put("index", 0).put("delta", delta))).toString()
    }

    private suspend fun rewrite() = client.rewrite(key, model, "Be plain.", "Some text", 15_000).toList()

    @Test
    fun rewriteRequestIsAChatCompletionWithSystemAndUserMessages() = runTest {
        transport.enqueueStream(200, sseData(delta("Done"), "[DONE]"))

        rewrite()

        val request = transport.requests.single()
        assertEquals("POST", request.method)
        assertEquals("https://api.openai.com/v1/chat/completions", request.url)
        assertEquals("Bearer $key", request.headers["Authorization"])
        assertEquals(15_000, request.timeoutMillis)
        val body = JSONObject(request.body.orEmpty())
        assertEquals(setOf("model", "messages", "stream"), body.keys().asSequence().toSet())
        assertEquals(model, body.getString("model"))
        assertTrue(body.getBoolean("stream"))
        val messages = body.getJSONArray("messages")
        assertEquals(2, messages.length())
        assertEquals("system", messages.getJSONObject(0).getString("role"))
        assertEquals("Be plain.", messages.getJSONObject(0).getString("content"))
        assertEquals("user", messages.getJSONObject(1).getString("role"))
        assertEquals("Some text", messages.getJSONObject(1).getString("content"))
    }

    @Test
    fun blankSystemPromptSendsOnlyTheUserMessage() = runTest {
        transport.enqueueStream(200, sseData(delta("Done")))
        client.rewrite(key, model, "", "Some text", 15_000).toList()
        val messages = JSONObject(transport.requests.single().body.orEmpty()).getJSONArray("messages")
        assertEquals(1, messages.length())
        assertEquals("user", messages.getJSONObject(0).getString("role"))
    }

    @Test
    fun streamsDeltaContentUntilDone() = runTest {
        val roleOnly = """{"choices": [{"index": 0, "delta": {"role": "assistant", "content": ""}}]}"""
        val finish = """{"choices": [{"index": 0, "delta": {}, "finish_reason": "stop"}]}"""
        val response = transport.enqueueStream(200, sseData(roleOnly, delta("Hel"), delta(null), delta("lo"), finish, "[DONE]", delta("ignored")))

        assertEquals(listOf("Hel", "lo"), rewrite())
        assertEquals(1, response.closeCount)
    }

    @Test
    fun aStreamCutOffByTheOutputLimitIsTruncatedNotAResult() = runTest {
        val cutOff = """{"choices": [{"index": 0, "delta": {}, "finish_reason": "length"}]}"""
        transport.enqueueStream(200, sseData(delta("The start of a long"), cutOff, "[DONE]"))

        assertEquals(RewriteError.Truncated(Provider.OPENAI, model), rewriteErrorOf { rewrite() })
    }

    @Test
    fun streamWithoutContentIsEmptyResponse() = runTest {
        transport.enqueueStream(200, sseData("""{"choices": [{"index": 0, "delta": {"role": "assistant"}}]}""", "[DONE]"))
        assertEquals(RewriteError.EmptyResponse(Provider.OPENAI), rewriteErrorOf { rewrite() })
    }

    @Test
    fun errorChunkInsideTheStreamIsMapped() = runTest {
        transport.enqueueStream(200, sseData("""{"error": {"message": "The server had an error.", "type": "server_error"}}"""))
        assertEquals(RewriteError.Server(Provider.OPENAI, "The server had an error.", 500), rewriteErrorOf { rewrite() })
    }

    @Test
    fun chunkWithANullErrorFieldIsReadAsText() = runTest {
        transport.enqueueStream(200, sseData("""{"error": null, "choices": [{"index": 0, "delta": {"content": "Hi"}}]}""", "[DONE]"))
        assertEquals(listOf("Hi"), rewrite())
    }

    @Test
    fun unauthorizedIsInvalidKey() = runTest {
        transport.enqueueStream(401, """{"error": {"message": "Incorrect API key provided: sk-proj-****test.", "type": "invalid_request_error", "code": "invalid_api_key"}}""")

        val error = rewriteErrorOf { rewrite() }

        assertTrue(error is RewriteError.InvalidKey)
        assertEquals(401, error.httpStatus)
        assertFalse(error.detail.orEmpty().contains("sk-"))
    }

    @Test
    fun tooManyRequestsIsQuotaExceeded() = runTest {
        transport.enqueueStream(429, """{"error": {"message": "You exceeded your current quota.", "type": "insufficient_quota"}}""")
        assertEquals(RewriteError.QuotaExceeded(Provider.OPENAI, model, "You exceeded your current quota."), rewriteErrorOf { rewrite() })
    }

    @Test
    fun keyThatCannotBeSentIsInvalidKeyWithoutTheKeyAndWithoutARequest() = runTest {
        val pasted = "sk-proj-secretsecret\n"

        val rewriteError = rewriteErrorOf { client.rewrite(pasted, model, "Be plain.", "Some text", 15_000).toList() }
        val listError = rewriteErrorOf { client.listModels("sk-proj-secr\u00e9tsecret") }

        listOf(rewriteError, listError).forEach { error ->
            assertTrue(error is RewriteError.InvalidKey)
            assertFalse(error.detail.orEmpty(), error.detail.orEmpty().contains("secret"))
        }
        assertTrue(transport.requests.isEmpty())
    }

    @Test
    fun listModelsKeepsChatModelsSorted() = runTest {
        transport.enqueueGet(
            200,
            """{"object": "list", "data": [
                {"id": "gpt-5", "object": "model"}, {"id": "whisper-1", "object": "model"},
                {"id": "gpt-4o-realtime-preview", "object": "model"}, {"id": "o3-pro", "object": "model"},
                {"id": "o4-mini", "object": "model"}, {"id": "gpt-4.1", "object": "model"}
            ]}""",
        )

        assertEquals(listOf("gpt-4.1", "gpt-5", "o4-mini"), client.listModels(key))

        val request = transport.requests.single()
        assertEquals("GET", request.method)
        assertEquals("https://api.openai.com/v1/models", request.url)
        assertEquals("Bearer $key", request.headers["Authorization"])
    }

    @Test
    fun listModelsWithABadKeyIsInvalidKey() = runTest {
        transport.enqueueGet(401, """{"error": {"message": "Incorrect API key provided.", "code": "invalid_api_key"}}""")
        assertEquals(RewriteError.InvalidKey(Provider.OPENAI, "Incorrect API key provided.", 401), rewriteErrorOf { client.listModels(key) })
    }
}
