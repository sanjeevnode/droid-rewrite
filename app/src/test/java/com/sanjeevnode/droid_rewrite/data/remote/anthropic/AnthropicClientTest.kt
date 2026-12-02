package com.sanjeevnode.droid_rewrite.data.remote.anthropic

import android.app.Application
import com.sanjeevnode.droid_rewrite.data.remote.FakeHttpTransport
import com.sanjeevnode.droid_rewrite.data.remote.rewriteErrorOf
import com.sanjeevnode.droid_rewrite.domain.model.Provider
import com.sanjeevnode.droid_rewrite.domain.model.RewriteError
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.runTest
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Robolectric for the real org.json (the JVM unit-test android.jar only has stubs). */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class)
class AnthropicClientTest {
    private val transport = FakeHttpTransport()
    private val client = AnthropicClient(transport)

    private val key = "sk-ant-api03-testtesttest"
    private val model = "claude-sonnet-4-5"

    private fun textDelta(text: String) =
        "event: content_block_delta\n" +
            """data: {"type": "content_block_delta", "index": 0, "delta": {"type": "text_delta", "text": ${JSONObject.quote(text)}}}""" +
            "\n\n"

    private val messageStart =
        "event: message_start\n" +
            """data: {"type": "message_start", "message": {"id": "msg_1", "type": "message", "role": "assistant", "content": [], "model": "claude-sonnet-4-5"}}""" +
            "\n\n" +
            "event: content_block_start\n" +
            """data: {"type": "content_block_start", "index": 0, "content_block": {"type": "text", "text": ""}}""" +
            "\n\n" +
            "event: ping\ndata: {\"type\": \"ping\"}\n\n"

    private val messageEnd =
        "event: content_block_stop\ndata: {\"type\": \"content_block_stop\", \"index\": 0}\n\n" +
            "event: message_delta\n" +
            """data: {"type": "message_delta", "delta": {"stop_reason": "end_turn", "stop_sequence": null}, "usage": {"output_tokens": 15}}""" +
            "\n\n" +
            "event: message_stop\ndata: {\"type\": \"message_stop\"}\n\n"

    private suspend fun rewrite() = client.rewrite(key, model, "Be plain.", "Some text", 60_000).toList()

    @Test
    fun rewriteRequestPutsThePromptInSystemWithMaxTokens() = runTest {
        transport.enqueueStream(200, messageStart + textDelta("Done") + messageEnd)

        rewrite()

        val request = transport.requests.single()
        assertEquals("POST", request.method)
        assertEquals("https://api.anthropic.com/v1/messages", request.url)
        assertEquals(key, request.headers["x-api-key"])
        assertEquals("2023-06-01", request.headers["anthropic-version"])
        assertEquals(60_000, request.timeoutMillis)
        val body = JSONObject(request.body.orEmpty())
        assertEquals(model, body.getString("model"))
        assertEquals(8192, body.getInt("max_tokens"))
        assertEquals("Be plain.", body.getString("system"))
        assertTrue(body.getBoolean("stream"))
        val messages = body.getJSONArray("messages")
        assertEquals(1, messages.length())
        assertEquals("user", messages.getJSONObject(0).getString("role"))
        assertEquals("Some text", messages.getJSONObject(0).getString("content"))
    }

    @Test
    fun aModelWithALowerOutputLimitIsAskedAgainWithFewerTokensAndRemembered() = runTest {
        val tooMany = """{"type": "error", "error": {"type": "invalid_request_error", "message": "max_tokens: 8192 > 4096, which is the maximum allowed number of output tokens for $model"}}"""
        val rejected = transport.enqueueStream(400, tooMany)
        transport.enqueueStream(200, messageStart + textDelta("Done") + messageEnd)
        transport.enqueueStream(200, messageStart + textDelta("Again") + messageEnd)

        assertEquals(listOf("Done"), rewrite())
        assertEquals(listOf("Again"), rewrite())

        assertEquals(1, rejected.closeCount)
        val limits = transport.requests.map { JSONObject(it.body.orEmpty()).getInt("max_tokens") }
        assertEquals(listOf(8192, 4096, 4096), limits)
    }

    @Test
    fun anotherBadRequestIsNotRetried() = runTest {
        transport.enqueueStream(400, """{"type": "error", "error": {"type": "invalid_request_error", "message": "messages: text content blocks must be non-empty"}}""")

        val error = rewriteErrorOf { rewrite() }

        assertTrue(error is RewriteError.BadRequest)
        assertEquals(1, transport.requests.size)
    }

    @Test
    fun aStreamCutOffByTheOutputLimitIsTruncatedNotAResult() = runTest {
        val cutOff = "event: message_delta\n" +
            """data: {"type": "message_delta", "delta": {"stop_reason": "max_tokens", "stop_sequence": null}, "usage": {"output_tokens": 8192}}""" +
            "\n\n"
        transport.enqueueStream(200, messageStart + textDelta("The start of a long") + cutOff)

        assertEquals(RewriteError.Truncated(Provider.ANTHROPIC, model), rewriteErrorOf { rewrite() })
    }

    @Test
    fun streamsTextDeltasOnly() = runTest {
        val jsonDelta = "event: content_block_delta\n" +
            """data: {"type": "content_block_delta", "index": 1, "delta": {"type": "input_json_delta", "partial_json": "{}"}}""" + "\n\n"
        val response = transport.enqueueStream(200, messageStart + textDelta("Hel") + jsonDelta + textDelta("lo \"you\"") + messageEnd)

        assertEquals(listOf("Hel", "lo \"you\""), rewrite())
        assertEquals(1, response.closeCount)
    }

    @Test
    fun crlfStreamIsRead() = runTest {
        transport.enqueueStream(200, (messageStart + textDelta("Hi") + messageEnd).replace("\n", "\r\n"))
        assertEquals(listOf("Hi"), rewrite())
    }

    @Test
    fun errorEventIsMappedThroughTheErrorMapper() = runTest {
        val error = "event: error\n" +
            """data: {"type": "error", "error": {"type": "overloaded_error", "message": "Overloaded"}}""" + "\n\n"
        transport.enqueueStream(200, messageStart + textDelta("Hel") + error)

        assertEquals(RewriteError.Overloaded(Provider.ANTHROPIC, model, "Overloaded", 529), rewriteErrorOf { rewrite() })
    }

    @Test
    fun overloadedStatusIsOverloaded() = runTest {
        transport.enqueueStream(529, """{"type": "error", "error": {"type": "overloaded_error", "message": "Overloaded"}}""")
        assertEquals(RewriteError.Overloaded(Provider.ANTHROPIC, model, "Overloaded", 529), rewriteErrorOf { rewrite() })
    }

    @Test
    fun streamWithoutTextIsEmptyResponse() = runTest {
        transport.enqueueStream(200, messageStart + messageEnd)
        assertEquals(RewriteError.EmptyResponse(Provider.ANTHROPIC), rewriteErrorOf { rewrite() })
    }

    @Test
    fun listModelsPagesWithAfterIdAndKeepsModels() = runTest {
        transport.enqueueGet(
            200,
            """{"data": [
                {"type": "model", "id": "claude-sonnet-4-5-20250929", "display_name": "Claude Sonnet 4.5"},
                {"type": "model", "id": "claude-opus-4-1-20250805", "display_name": "Claude Opus 4.1"}
            ], "has_more": true, "first_id": "claude-sonnet-4-5-20250929", "last_id": "claude-opus-4-1-20250805"}""",
        )
        transport.enqueueGet(
            200,
            """{"data": [{"type": "model", "id": "claude-haiku-4-5-20251001"}], "has_more": false, "last_id": "claude-haiku-4-5-20251001"}""",
        )

        assertEquals(
            listOf("claude-haiku-4-5-20251001", "claude-opus-4-1-20250805", "claude-sonnet-4-5-20250929"),
            client.listModels(key),
        )

        assertEquals(
            listOf(
                "https://api.anthropic.com/v1/models?limit=1000",
                "https://api.anthropic.com/v1/models?limit=1000&after_id=claude-opus-4-1-20250805",
            ),
            transport.requests.map { it.url },
        )
        assertTrue(transport.requests.all { it.headers["x-api-key"] == key && it.headers["anthropic-version"] == "2023-06-01" })
    }

    @Test
    fun listModelsStopsWhenThereAreNoMorePages() = runTest {
        transport.enqueueGet(200, """{"data": [{"type": "model", "id": "claude-sonnet-4-5"}], "has_more": false, "last_id": "claude-sonnet-4-5"}""")
        assertEquals(listOf("claude-sonnet-4-5"), client.listModels(key))
        assertEquals(1, transport.requests.size)
    }
}
