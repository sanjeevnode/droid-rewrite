package com.sanjeevnode.droid_rewrite.data.remote.error

import android.app.Application
import com.sanjeevnode.droid_rewrite.domain.model.Provider
import com.sanjeevnode.droid_rewrite.domain.model.RewriteError
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.IOException
import java.net.ConnectException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import javax.net.ssl.SSLHandshakeException

/** Robolectric for the real org.json (the JVM unit-test android.jar only has stubs). */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class)
class RemoteErrorMapperTest {
    private val gemini = Provider.GEMINI
    private val openAi = Provider.OPENAI
    private val anthropic = Provider.ANTHROPIC

    private val geminiInvalidKey = """
        {"error": {"code": 400, "message": "API key not valid. Please pass a valid API key.", "status": "INVALID_ARGUMENT",
          "details": [{"@type": "type.googleapis.com/google.rpc.ErrorInfo", "reason": "API_KEY_INVALID", "domain": "googleapis.com"}]}}
    """.trimIndent()

    @Test
    fun gemini400ApiKeyNotValidIsInvalidKey() {
        val error = RemoteErrorMapper.fromHttp(gemini, 400, geminiInvalidKey, "gemini-2.5-flash")
        assertEquals(RewriteError.InvalidKey(gemini, "API key not valid. Please pass a valid API key.", 400), error)
    }

    @Test
    fun gemini400WithOnlyTheApiKeyInvalidReasonIsInvalidKey() {
        val body = """{"error": {"code": 400, "message": "Bad key.", "details": [{"reason": "API_KEY_INVALID"}]}}"""
        assertEquals(RewriteError.InvalidKey(gemini, "Bad key.", 400), RemoteErrorMapper.fromHttp(gemini, 400, body, null))
    }

    @Test
    fun gemini400AboutTheRequestIsBadRequest() {
        val body = """{"error": {"code": 400, "message": "Thinking budget is not supported for this model.", "status": "INVALID_ARGUMENT"}}"""
        assertEquals(
            RewriteError.BadRequest(gemini, "Thinking budget is not supported for this model.", 400),
            RemoteErrorMapper.fromHttp(gemini, 400, body, "gemma-3-27b-it"),
        )
    }

    @Test
    fun geminiErrorWrappedInAnArrayIsRead() {
        val body = """[{"error": {"code": 400, "message": "API key not valid. Please pass a valid API key."}}]"""
        assertEquals(
            RewriteError.InvalidKey(gemini, "API key not valid. Please pass a valid API key.", 400),
            RemoteErrorMapper.fromHttp(gemini, 400, body, null),
        )
    }

    @Test
    fun anApiKeyMessageFromAnotherProviderOn400IsBadRequest() {
        val body = """{"error": {"message": "API key not valid", "type": "invalid_request_error"}}"""
        assertEquals(RewriteError.BadRequest(openAi, "API key not valid", 400), RemoteErrorMapper.fromHttp(openAi, 400, body, null))
    }

    @Test
    fun notFoundIsModelUnavailableWithTheApiMessage() {
        val message = "This model models/gemini-2.0-flash is no longer available to new users. Please update your code to use a newer model."
        val body = """{"error": {"code": 404, "message": "$message", "status": "NOT_FOUND"}}"""
        assertEquals(
            RewriteError.ModelUnavailable(gemini, "gemini-2.0-flash", message),
            RemoteErrorMapper.fromHttp(gemini, 404, body, "gemini-2.0-flash"),
        )
    }

    @Test
    fun tooManyRequestsIsQuotaExceeded() {
        val body = """{"error": {"code": 429, "message": "You exceeded your current quota.", "status": "RESOURCE_EXHAUSTED"}}"""
        assertEquals(
            RewriteError.QuotaExceeded(gemini, "gemini-2.5-pro", "You exceeded your current quota."),
            RemoteErrorMapper.fromHttp(gemini, 429, body, "gemini-2.5-pro"),
        )
    }

    @Test
    fun serviceUnavailableIsOverloaded() {
        val body = """{"error": {"code": 503, "message": "The model is overloaded. Please try again later.", "status": "UNAVAILABLE"}}"""
        assertEquals(
            RewriteError.Overloaded(gemini, "gemini-2.5-flash", "The model is overloaded. Please try again later.", 503),
            RemoteErrorMapper.fromHttp(gemini, 503, body, "gemini-2.5-flash"),
        )
    }

    @Test
    fun anthropic529IsOverloaded() {
        val body = """{"type": "error", "error": {"type": "overloaded_error", "message": "Overloaded"}}"""
        assertEquals(
            RewriteError.Overloaded(anthropic, "claude-sonnet-4-5", "Overloaded", 529),
            RemoteErrorMapper.fromHttp(anthropic, 529, body, "claude-sonnet-4-5"),
        )
    }

    @Test
    fun openAi401IsInvalidKeyWithoutTheKey() {
        val body = """
            {"error": {"message": "Incorrect API key provided: sk-proj-abcd************************wxyz. You can find your API key at https://platform.openai.com/account/api-keys.",
              "type": "invalid_request_error", "param": null, "code": "invalid_api_key"}}
        """.trimIndent()
        val error = RemoteErrorMapper.fromHttp(openAi, 401, body, null)
        assertTrue(error is RewriteError.InvalidKey)
        assertEquals(401, error.httpStatus)
        val detail = error.detail.orEmpty()
        assertTrue(detail, detail.startsWith("Incorrect API key provided: [redacted]."))
        assertFalse(detail, detail.contains("sk-"))
    }

    @Test
    fun forbiddenIsInvalidKey() {
        val body = """{"type": "error", "error": {"type": "permission_error", "message": "Your API key does not have permission."}}"""
        assertEquals(
            RewriteError.InvalidKey(anthropic, "Your API key does not have permission.", 403),
            RemoteErrorMapper.fromHttp(anthropic, 403, body, null),
        )
    }

    @Test
    fun otherClientErrorsAreBadRequest() {
        val body = """{"type": "error", "error": {"type": "invalid_request_error", "message": "max_tokens: too large"}}"""
        assertEquals(RewriteError.BadRequest(anthropic, "max_tokens: too large", 422), RemoteErrorMapper.fromHttp(anthropic, 422, body, null))
    }

    @Test
    fun otherServerErrorsAreServer() {
        val body = """{"error": {"message": "The server had an error while processing your request.", "type": "server_error"}}"""
        assertEquals(
            RewriteError.Server(openAi, "The server had an error while processing your request.", 500),
            RemoteErrorMapper.fromHttp(openAi, 500, body, "gpt-5"),
        )
    }

    @Test
    fun htmlErrorPagesGiveNoDetail() {
        val error = RemoteErrorMapper.fromHttp(openAi, 502, "<html><body>502 Bad Gateway</body></html>", null)
        assertEquals(RewriteError.Server(openAi, null, 502), error)
    }

    @Test
    fun plainTextBodiesAreUsedAsDetail() {
        assertEquals(RewriteError.Server(gemini, "upstream connect error", 500), RemoteErrorMapper.fromHttp(gemini, 500, " upstream connect error\n", null))
    }

    @Test
    fun emptyBodiesGiveNoDetail() {
        assertEquals(RewriteError.Overloaded(openAi, "gpt-5", null, 503), RemoteErrorMapper.fromHttp(openAi, 503, "", "gpt-5"))
        assertEquals(RewriteError.Overloaded(openAi, "gpt-5", null, 503), RemoteErrorMapper.fromHttp(openAi, 503, null, "gpt-5"))
    }

    @Test
    fun detailIsTrimmedToTheLimit() {
        val body = """{"error": {"message": "${"word ".repeat(200)}"}}"""
        val detail = RemoteErrorMapper.fromHttp(gemini, 400, body, null).detail.orEmpty()
        assertEquals(RemoteErrorMapper.MAX_DETAIL_LENGTH, detail.length)
        assertTrue(detail.endsWith("…"))
    }

    @Test
    fun theExactApiKeyAndKeyLikeTokensAreRemovedFromDetails() {
        val key = "AIzaSyExampleExampleExample1234567"
        val body = """{"error": {"message": "Key $key rejected; also sk-ant-api03-secretsecret and my-own-key-123456 here."}}"""
        val detail = RemoteErrorMapper.fromHttp(gemini, 400, body, null, apiKey = "my-own-key-123456").detail.orEmpty()
        assertEquals("Key [redacted] rejected; also [redacted] and [redacted] here.", detail)
    }

    @Test
    fun anthropicOverloadedStreamErrorIsOverloaded() {
        val data = """{"type": "error", "error": {"type": "overloaded_error", "message": "Overloaded"}}"""
        assertEquals(
            RewriteError.Overloaded(anthropic, "claude-sonnet-4-5", "Overloaded", 529),
            RemoteErrorMapper.fromStreamError(anthropic, data, "claude-sonnet-4-5"),
        )
    }

    @Test
    fun anthropicRateLimitStreamErrorIsQuotaExceeded() {
        val data = """{"type": "error", "error": {"type": "rate_limit_error", "message": "Rate limited"}}"""
        assertEquals(RewriteError.QuotaExceeded(anthropic, "m", "Rate limited"), RemoteErrorMapper.fromStreamError(anthropic, data, "m"))
    }

    @Test
    fun geminiStreamErrorUsesItsCode() {
        val data = """{"error": {"code": 500, "message": "An internal error has occurred.", "status": "INTERNAL"}}"""
        assertEquals(RewriteError.Server(gemini, "An internal error has occurred.", 500), RemoteErrorMapper.fromStreamError(gemini, data, "m"))
    }

    @Test
    fun streamErrorCodeThatIsNotAnHttpStatusFallsBackToTheType() {
        val data = """{"error": {"code": 1, "type": "overloaded_error", "message": "Overloaded"}}"""
        assertEquals(RewriteError.Overloaded(anthropic, "m", "Overloaded", 529), RemoteErrorMapper.fromStreamError(anthropic, data, "m"))
        assertEquals(RewriteError.Server(openAi, "Oops", 500), RemoteErrorMapper.fromStreamError(openAi, """{"error": {"code": 0, "message": "Oops"}}""", "m"))
    }

    @Test
    fun unknownStreamErrorsAreServerErrors() {
        assertEquals(RewriteError.Server(openAi, "Oops", 500), RemoteErrorMapper.fromStreamError(openAi, """{"error": {"message": "Oops"}}""", "m"))
    }

    @Test
    fun socketTimeoutIsTimeoutInSeconds() {
        assertEquals(
            RewriteError.Timeout(gemini, 30),
            RemoteErrorMapper.fromIOException(gemini, SocketTimeoutException("Read timed out"), 30_000),
        )
    }

    @Test
    fun networkFailuresAreNetworkErrorsWithoutHostsOrUrls() {
        val failures = listOf(
            UnknownHostException("Unable to resolve host \"generativelanguage.googleapis.com\": No address associated with hostname"),
            ConnectException("Failed to connect to api.openai.com/1.2.3.4:443"),
            SSLHandshakeException("Handshake failed for api.anthropic.com"),
            IOException("unexpected end of stream on https://api.openai.com/v1/chat/completions?key=sk-secretsecret"),
        )
        failures.forEach { failure ->
            val error = RemoteErrorMapper.fromIOException(openAi, failure, 30_000)
            assertTrue(error is RewriteError.Network)
            assertEquals(openAi, error.provider)
            val detail = error.detail.orEmpty()
            assertTrue(detail.isNotBlank())
            assertFalse(detail, detail.contains("http") || detail.contains(".com") || detail.contains("sk-"))
        }
    }

    @Test
    fun geminiKeyErrorDetection() {
        assertTrue(RemoteErrorMapper.isGeminiKeyError(geminiInvalidKey))
        assertTrue(RemoteErrorMapper.isGeminiKeyError("""{"error": {"message": "API key expired. Please renew the API key."}}"""))
        assertFalse(RemoteErrorMapper.isGeminiKeyError("""{"error": {"message": "Invalid JSON payload received."}}"""))
        assertFalse(RemoteErrorMapper.isGeminiKeyError(null))
    }

    @Test
    fun cleanDetailCollapsesWhitespaceAndTurnsBlankIntoNull() {
        assertEquals("a b c", RemoteErrorMapper.cleanDetail("  a\n  b\t c "))
        assertNull(RemoteErrorMapper.cleanDetail("   "))
    }
}
