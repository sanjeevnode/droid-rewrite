package com.sanjeevnode.droid_rewrite.presentation.rewrite

import android.content.res.Resources
import androidx.test.core.app.ApplicationProvider
import com.sanjeevnode.droid_rewrite.domain.model.Provider
import com.sanjeevnode.droid_rewrite.domain.model.RewriteError
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class RewriteErrorCopyTest {
    private val resources: Resources = ApplicationProvider.getApplicationContext<android.content.Context>().resources

    /** One of every [RewriteError] for every provider, plus the storage reset. */
    private val everyError: List<RewriteError> = Provider.entries.flatMap { provider ->
        listOf(
            RewriteError.MissingKey(provider),
            RewriteError.InvalidKey(provider, "API key not valid. Please pass a valid API key.", 400),
            RewriteError.NoModel(provider),
            RewriteError.QuotaExceeded(provider, "model-a", "Quota exceeded."),
            RewriteError.Overloaded(provider, "model-a", "The model is overloaded.", 503),
            RewriteError.ModelUnavailable(provider, "model-a", "This model is no longer available to new users."),
            RewriteError.BadRequest(provider, "Invalid argument.", 400),
            RewriteError.Server(provider, "Internal error.", 500),
            RewriteError.Network(provider, "Could not connect to the server."),
            RewriteError.Timeout(provider, 45),
            RewriteError.EmptyResponse(provider),
            RewriteError.Truncated(provider, "model-a"),
        )
    } + RewriteError.StorageReset

    @Test
    fun everyErrorHasAHeadlineAndAFix() {
        for (error in everyError) {
            val copy = RewriteErrorCopy.of(error, model = "model-b", userText = USER_TEXT)
            val title = copy.title.resolve(resources)
            val message = copy.message.resolve(resources)
            assertTrue("$error title", title.isNotBlank())
            assertTrue("$error message", message.isNotBlank())
            assertFalse("$error title is not a raw format", title.contains("%"))
            assertFalse("$error message is not a raw format", message.contains("%"))
            error.provider?.let { provider ->
                assertTrue("$error names ${provider.displayName}", "$title $message".contains(provider.displayName))
            }
        }
    }

    @Test
    fun errorTypesHaveTheirOwnCopy() {
        val titles = everyError.filter { it.provider == Provider.GEMINI }.map { RewriteErrorCopy.of(it).title.resolve(resources) }
        assertEquals(titles.size, titles.toSet().size)
    }

    @Test
    fun copyReadsLikeTheDesignSystem() {
        val busy = RewriteErrorCopy.of(RewriteError.Overloaded(Provider.GEMINI, null, null, 503))
        assertEquals("Gemini is busy right now", busy.title.resolve(resources))
        assertEquals("Try again in a moment, or pick another model.", busy.message.resolve(resources))
        assertEquals("Add your Anthropic key", RewriteErrorCopy.of(RewriteError.MissingKey(Provider.ANTHROPIC)).title.resolve(resources))
    }

    @Test
    fun noModelAsksTheUserToChooseOneInSettings() {
        assertEquals("Choose a Gemini model", RewriteErrorCopy.of(RewriteError.NoModel(Provider.GEMINI)).title.resolve(resources))
        assertEquals("Choose an Anthropic model", RewriteErrorCopy.of(RewriteError.NoModel(Provider.ANTHROPIC)).title.resolve(resources))
        val copy = RewriteErrorCopy.of(RewriteError.NoModel(Provider.OPENAI))
        assertEquals("Choose an OpenAI model", copy.title.resolve(resources))
        assertEquals("Rewrite needs a model before it can start. Pick one in Settings.", copy.message.resolve(resources))
        assertTrue(copy.fixInSettings)
        assertNull(copy.details)
    }

    @Test
    fun onlyFailuresThatSettingsFixesSkipRetry() {
        val settingsOnly = everyError.filter { RewriteErrorCopy.of(it).fixInSettings }.map { it::class }.toSet()
        assertEquals(setOf(RewriteError.MissingKey::class, RewriteError.NoModel::class), settingsOnly)
    }

    @Test
    fun timeoutNamesTheSecondsAndTheSetting() {
        val message = RewriteErrorCopy.of(RewriteError.Timeout(Provider.OPENAI, 45)).message.resolve(resources)
        assertTrue(message, message.contains("45 seconds"))
        assertTrue(message, message.contains("Timeout setting"))
        val one = RewriteErrorCopy.of(RewriteError.Timeout(Provider.OPENAI, 1)).message.resolve(resources)
        assertTrue(one, one.contains("1 second."))
    }

    @Test
    fun detailsShowStatusModelAndProviderMessage() {
        val overloaded = RewriteErrorCopy.of(RewriteError.Overloaded(Provider.ANTHROPIC, "claude-x", "Overloaded", 529), model = "other")
        assertEquals("HTTP 529 · claude-x\nOverloaded", overloaded.details)

        val invalid = RewriteErrorCopy.of(RewriteError.InvalidKey(Provider.OPENAI, "Incorrect API key provided.", 401), model = "gpt-x")
        assertEquals("HTTP 401 · gpt-x\nIncorrect API key provided.", invalid.details)

        val network = RewriteErrorCopy.of(RewriteError.Network(Provider.GEMINI, "Could not connect to the server."))
        assertEquals("Could not connect to the server.", network.details)

        assertNull(RewriteErrorCopy.of(RewriteError.MissingKey(Provider.GEMINI)).details)
        assertEquals("gpt-x", RewriteErrorCopy.of(RewriteError.Timeout(Provider.OPENAI, 30), model = "gpt-x").details)
    }

    @Test
    fun detailsDropTheUsersTextAndStayShort() {
        val echoed = RewriteErrorCopy.of(RewriteError.BadRequest(Provider.GEMINI, "Bad input: $USER_TEXT", 400), userText = USER_TEXT)
        assertFalse(echoed.details.orEmpty().contains(USER_TEXT))

        val long = RewriteErrorCopy.of(RewriteError.Server(Provider.GEMINI, "x".repeat(1_000), 500))
        val detailLine = long.details.orEmpty().lines().last()
        assertEquals(RewriteErrorCopy.MAX_DETAIL_LENGTH, detailLine.length)
        assertTrue(detailLine.endsWith("…"))
    }

    @Test
    fun detailsDropAMultiLineTextEchoedWithCollapsedWhitespace() {
        val text = "Hi team,\n\nplease  send the\treport by Friday.\n"
        // RemoteErrorMapper.cleanDetail collapses whitespace in the provider's message.
        val echoed = RewriteError.BadRequest(Provider.OPENAI, "Could not process: Hi team, please send the report by Friday.", 400)

        val details = RewriteErrorCopy.of(echoed, model = "gpt-x", userText = text).details.orEmpty()

        assertFalse(details, details.contains("send the report"))
        assertEquals("HTTP 400 · gpt-x\nCould not process: [your text]", details)
    }

    @Test
    fun otherFailuresGetGenericCopyWithoutDetails() {
        val copy = RewriteErrorCopy.of(IllegalStateException("secret internals"))
        assertEquals("Something went wrong", copy.title.resolve(resources))
        assertNull(copy.details)
    }

    private companion object {
        const val USER_TEXT = "please rewrite my private note"
    }
}
