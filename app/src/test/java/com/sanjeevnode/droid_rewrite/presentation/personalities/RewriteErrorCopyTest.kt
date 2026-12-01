package com.sanjeevnode.droid_rewrite.presentation.personalities

import android.content.Context
import android.content.res.Resources
import androidx.test.core.app.ApplicationProvider
import com.sanjeevnode.droid_rewrite.domain.model.Provider
import com.sanjeevnode.droid_rewrite.domain.model.RewriteError
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class RewriteErrorCopyTest {
    private val resources: Resources = ApplicationProvider.getApplicationContext<Context>().resources

    @Test
    fun overloadSaysWhatHappenedAndWhatToDo() {
        val copy = resources.errorCopy(RewriteError.Overloaded(Provider.GEMINI, "gemini-3.8-flash", "The model is overloaded.", 503))
        assertEquals("Gemini is busy right now.", copy.title)
        assertEquals("Try again in a moment.", copy.message)
        assertEquals("HTTP 503\nThe model is overloaded.", copy.details)
        assertEquals("Gemini is busy right now. Try again in a moment.", copy.oneLine)
    }

    @Test
    fun missingKeyNamesTheProviderAndHasNoDetails() {
        val copy = resources.errorCopy(RewriteError.MissingKey(Provider.ANTHROPIC))
        assertEquals("No Anthropic key.", copy.title)
        assertEquals("Add your Anthropic API key in Settings.", copy.message)
        assertNull(copy.details)
    }

    @Test
    fun timeoutCountsSeconds() {
        assertEquals("No answer in 30 seconds.", resources.errorCopy(RewriteError.Timeout(Provider.OPENAI, 30)).title)
    }

    @Test
    fun unexpectedFailuresGetAGenericMessage() {
        val copy = resources.errorCopy(null)
        assertEquals("Something went wrong.", copy.title)
        assertNull(copy.details)
    }

    @Test
    fun everyErrorHasCopy() {
        val errors = listOf(
            RewriteError.MissingKey(Provider.GEMINI),
            RewriteError.InvalidKey(Provider.GEMINI, "API key not valid", 400),
            RewriteError.NoModel(Provider.OPENAI),
            RewriteError.QuotaExceeded(Provider.OPENAI, "gpt-6.2-astra", "Rate limit"),
            RewriteError.Overloaded(Provider.ANTHROPIC, "claude-opus-5-5", null, 529),
            RewriteError.ModelUnavailable(Provider.GEMINI, "gemini-1.0-pro", "no longer available to new users"),
            RewriteError.BadRequest(Provider.OPENAI, "bad", 400),
            RewriteError.Server(Provider.ANTHROPIC, null, 500),
            RewriteError.Network(Provider.GEMINI, null),
            RewriteError.Timeout(Provider.GEMINI, 15),
            RewriteError.EmptyResponse(Provider.GEMINI),
            RewriteError.Truncated(Provider.ANTHROPIC, "claude-haiku-5-5"),
            RewriteError.StorageReset,
        )
        errors.forEach { error ->
            val copy = resources.errorCopy(error)
            assert(copy.title.isNotBlank() && copy.message.isNotBlank()) { "No copy for $error" }
        }
        assertNull(resources.errorCopy(RewriteError.EmptyResponse(Provider.GEMINI)).details)
    }
}
