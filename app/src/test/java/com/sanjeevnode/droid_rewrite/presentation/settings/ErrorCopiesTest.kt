package com.sanjeevnode.droid_rewrite.presentation.settings

import com.sanjeevnode.droid_rewrite.R
import com.sanjeevnode.droid_rewrite.domain.model.Provider
import com.sanjeevnode.droid_rewrite.domain.model.RewriteError
import org.junit.Assert.assertEquals
import org.junit.Test

class ErrorCopiesTest {

    @Test
    fun invalidKeyNamesTheProviderAndKeepsItsOwnMessage() {
        val copy = ErrorCopies.keyTest(RewriteError.InvalidKey(Provider.GEMINI, "API key not valid", 400), Provider.GEMINI)

        assertEquals(ErrorCopy(R.string.settings_error_invalid_key, listOf("Gemini"), "API key not valid", Provider.GEMINI), copy)
    }

    @Test
    fun theProvidersMessageIsKeptWhereThePlainLineCanOnlyGuess() {
        val disabled = "Generative Language API has not been used in project 123 before or it is disabled. Enable it by visiting the console."
        val provider = Provider.GEMINI
        assertEquals(disabled, ErrorCopies.keyTest(RewriteError.InvalidKey(provider, disabled, 403), provider).providerDetail)
        assertEquals("limit", ErrorCopies.models(RewriteError.QuotaExceeded(provider, null, "limit"), provider).providerDetail)
        assertEquals("busy", ErrorCopies.models(RewriteError.Overloaded(provider, null, "busy", 503), provider).providerDetail)
        assertEquals("oops", ErrorCopies.models(RewriteError.Server(provider, "oops", 500), provider).providerDetail)
        // A network failure's detail is the app's own wording, not the provider's.
        assertEquals(null, ErrorCopies.keyTest(RewriteError.Network(provider, "Could not connect to the server."), provider).providerDetail)
    }

    @Test
    fun busyQuotaNetworkAndTimeoutHaveTheirOwnLines() {
        val provider = Provider.ANTHROPIC
        assertEquals(R.string.settings_error_overloaded, ErrorCopies.keyTest(RewriteError.Overloaded(provider, null, "busy", 529), provider).resId)
        assertEquals(R.string.settings_error_quota, ErrorCopies.keyTest(RewriteError.QuotaExceeded(provider, null, "limit"), provider).resId)
        assertEquals(R.string.settings_error_network, ErrorCopies.keyTest(RewriteError.Network(provider, "reset"), provider).resId)
        assertEquals(R.string.settings_error_timeout, ErrorCopies.keyTest(RewriteError.Timeout(provider, 30), provider).resId)
        assertEquals(R.string.settings_error_server, ErrorCopies.keyTest(RewriteError.Server(provider, "oops", 500), provider).resId)
    }

    @Test
    fun otherRefusalsShowTheProvidersOwnMessage() {
        val copy = ErrorCopies.keyTest(RewriteError.BadRequest(Provider.OPENAI, " Project is archived. ", 403), Provider.OPENAI)

        assertEquals(ErrorCopy(R.string.settings_error_provider_said, listOf("OpenAI", "Project is archived.")), copy)
    }

    @Test
    fun refusalWithoutAMessageFallsBackToAGenericLine() {
        val copy = ErrorCopies.keyTest(RewriteError.BadRequest(Provider.OPENAI, null, 403), Provider.OPENAI)

        assertEquals(ErrorCopy(R.string.settings_error_server, listOf("OpenAI")), copy)
    }

    @Test
    fun missingKeyAsksForAKeyOrATest() {
        val missing = RewriteError.MissingKey(Provider.GEMINI)

        assertEquals(ErrorCopy(R.string.settings_error_missing_key, listOf("Gemini")), ErrorCopies.keyTest(missing, Provider.GEMINI))
        assertEquals(ErrorCopy(R.string.settings_error_models_need_key), ErrorCopies.models(missing, Provider.GEMINI))
    }

    @Test
    fun unknownFailureHasAGenericLine() {
        assertEquals(ErrorCopy(R.string.settings_error_unknown), ErrorCopies.keyTest(null, Provider.GEMINI))
        assertEquals(ErrorCopy(R.string.settings_error_unknown), ErrorCopies.models(null, Provider.GEMINI))
    }
}
