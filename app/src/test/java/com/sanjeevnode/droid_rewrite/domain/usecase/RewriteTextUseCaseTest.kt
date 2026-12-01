package com.sanjeevnode.droid_rewrite.domain.usecase

import com.sanjeevnode.droid_rewrite.domain.fakes.FakeApiKeyRepository
import com.sanjeevnode.droid_rewrite.domain.fakes.FakeHistoryRepository
import com.sanjeevnode.droid_rewrite.domain.fakes.FakeModelRepository
import com.sanjeevnode.droid_rewrite.domain.fakes.FakePersonalityRepository
import com.sanjeevnode.droid_rewrite.domain.fakes.FakeRewriteRepository
import com.sanjeevnode.droid_rewrite.domain.fakes.FakeSettingsRepository
import com.sanjeevnode.droid_rewrite.domain.model.AppSettings
import com.sanjeevnode.droid_rewrite.domain.model.DefaultPersonalities
import com.sanjeevnode.droid_rewrite.domain.model.HistoryEntry
import com.sanjeevnode.droid_rewrite.domain.model.Personality
import com.sanjeevnode.droid_rewrite.domain.model.Provider
import com.sanjeevnode.droid_rewrite.domain.model.RewriteError
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class RewriteTextUseCaseTest {

    private val professional = DefaultPersonalities.starters.first { it.id == "starter-professional" }
    private val anthropicPersonality = Personality(
        id = "custom-anthropic",
        name = "Formal letter",
        icon = "mail",
        prompt = "Rewrite as a formal letter.",
        providerOverride = Provider.ANTHROPIC,
    )

    private val settings = FakeSettingsRepository(
        AppSettings(
            activeProvider = Provider.GEMINI,
            selectedModels = mapOf(Provider.GEMINI to "gemini-3.5-flash"),
            timeoutSeconds = 60,
        ),
    )
    private val personalities = FakePersonalityRepository(DefaultPersonalities.initial + anthropicPersonality)
    private val keys = FakeApiKeyRepository(mapOf(Provider.GEMINI to "gemini-key", Provider.ANTHROPIC to "anthropic-key"))
    private val models = FakeModelRepository()
    private val rewrite = FakeRewriteRepository(listOf("Hello", " world", "."))
    private val history = FakeHistoryRepository()
    private var ids = 0

    private val useCase = RewriteTextUseCase(
        settings = settings,
        personalities = personalities,
        apiKeys = keys,
        rewrite = rewrite,
        history = history,
        clock = Clock { 1_700_000_000_000L },
        idGenerator = { "entry-${++ids}" },
    )

    private class Outcome(val emissions: List<RewriteProgress>, val error: Throwable?)

    private suspend fun Flow<RewriteProgress>.outcome(): Outcome {
        val emissions = mutableListOf<RewriteProgress>()
        val error = runCatching { collect { emissions += it } }.exceptionOrNull()
        return Outcome(emissions, error)
    }

    private val lastRequest get() = rewrite.requests.single()

    @Test
    fun emitsStartedThenStreamingThenCompleted() = runTest {
        val emissions = useCase("hello world").toList()

        assertEquals(
            listOf(
                RewriteProgress.Started(Provider.GEMINI, "gemini-3.5-flash", "Gemini 3.5 Flash", DefaultPersonalities.plainEnglish),
                RewriteProgress.Streaming("Hello"),
                RewriteProgress.Streaming("Hello world"),
                RewriteProgress.Streaming("Hello world."),
                RewriteProgress.Completed("Hello world."),
            ),
            emissions,
        )
    }

    @Test
    fun sendsPromptTextKeyModelAndTimeout() = runTest {
        useCase("hello world").toList()

        assertEquals(
            FakeRewriteRepository.Request(
                provider = Provider.GEMINI,
                apiKey = "gemini-key",
                model = "gemini-3.5-flash",
                systemPrompt = DefaultPersonalities.PLAIN_ENGLISH_PROMPT,
                text = "hello world",
                timeoutSeconds = 60,
            ),
            lastRequest,
        )
    }

    @Test
    fun usesActivePersonalityFromSettings() = runTest {
        settings.update { it.copy(activePersonalityId = professional.id) }

        val started = useCase("text").toList().first() as RewriteProgress.Started

        assertEquals(professional, started.personality)
        assertEquals(professional.prompt, lastRequest.systemPrompt)
    }

    @Test
    fun requestedPersonalityWinsOverActive() = runTest {
        settings.update { it.copy(activePersonalityId = "starter-shorter") }

        useCase("text", personalityId = professional.id).toList()

        assertEquals(professional.prompt, lastRequest.systemPrompt)
    }

    @Test
    fun unknownRequestedPersonalityFallsBackToActive() = runTest {
        settings.update { it.copy(activePersonalityId = professional.id) }

        useCase("text", personalityId = "deleted").toList()

        assertEquals(professional.prompt, lastRequest.systemPrompt)
    }

    @Test
    fun missingActivePersonalityFallsBackToBuiltIn() = runTest {
        settings.update { it.copy(activePersonalityId = "deleted") }

        useCase("text").toList()

        assertEquals(DefaultPersonalities.PLAIN_ENGLISH_PROMPT, lastRequest.systemPrompt)
    }

    @Test
    fun editedBuiltInIsUsedWhenItIsTheFallback() = runTest {
        personalities.upsert(DefaultPersonalities.plainEnglish.copy(prompt = "My own prompt."))
        settings.update { it.copy(activePersonalityId = "deleted") }

        useCase("text").toList()

        assertEquals("My own prompt.", lastRequest.systemPrompt)
    }

    @Test
    fun personalityProviderOverrideUsesThatProvidersKeyAndModel() = runTest {
        settings.update { it.copy(selectedModels = it.selectedModels + (Provider.ANTHROPIC to "claude-sonnet-4-5")) }

        val started = useCase("text", personalityId = anthropicPersonality.id).toList().first() as RewriteProgress.Started

        assertEquals(Provider.ANTHROPIC, started.provider)
        assertEquals("claude-sonnet-4-5", started.model)
        assertEquals("Claude Sonnet 4.5", started.modelDisplayName)
        assertEquals(Provider.ANTHROPIC, lastRequest.provider)
        assertEquals("anthropic-key", lastRequest.apiKey)
    }

    @Test
    fun personalityModelOverrideWinsOverSelectedModel() = runTest {
        personalities.upsert(anthropicPersonality.copy(modelOverride = "claude-opus-5"))
        settings.update { it.copy(selectedModels = it.selectedModels + (Provider.ANTHROPIC to "claude-sonnet-4-5")) }

        useCase("text", personalityId = anthropicPersonality.id).toList()

        assertEquals("claude-opus-5", lastRequest.model)
    }

    @Test
    fun modelOverrideAppliesWithoutProviderOverride() = runTest {
        personalities.upsert(professional.copy(modelOverride = "gemini-2.5-pro"))

        val started = useCase("text", personalityId = professional.id).toList().first() as RewriteProgress.Started

        assertEquals(Provider.GEMINI, started.provider)
        assertEquals("gemini-2.5-pro", started.model)
        assertEquals("gemini-2.5-pro", lastRequest.model)
        assertEquals("gemini-key", lastRequest.apiKey)
    }

    @Test
    fun blankModelOverrideCountsAsNone() = runTest {
        personalities.upsert(professional.copy(modelOverride = " "))

        useCase("text", personalityId = professional.id).toList()

        assertEquals("gemini-3.5-flash", lastRequest.model)
    }

    @Test
    fun selectedModelIsUsed() = runTest {
        useCase("text").toList()

        assertEquals("gemini-3.5-flash", lastRequest.model)
    }

    @Test
    fun neverPicksAModelForTheUser() = runTest {
        // Cached models only feed the suggestion shown in the UI; a rewrite needs a model the user chose.
        settings.update { it.copy(selectedModels = emptyMap()) }
        models.setCached(Provider.GEMINI, listOf("gemini-2.5-flash", "gemini-3.5-flash", "gemini-3.5-flash-lite"))

        val outcome = useCase("text").outcome()

        assertEquals(RewriteError.NoModel(Provider.GEMINI), outcome.error)
        assertTrue(rewrite.requests.isEmpty())
    }

    @Test
    fun blankSelectedModelCountsAsNone() = runTest {
        settings.update { it.copy(selectedModels = mapOf(Provider.GEMINI to " ")) }

        assertEquals(RewriteError.NoModel(Provider.GEMINI), useCase("text").outcome().error)
    }

    @Test
    fun noModelFailsBeforeSending() = runTest {
        settings.update { it.copy(selectedModels = emptyMap()) }

        val outcome = useCase("text").outcome()

        assertEquals(RewriteError.NoModel(Provider.GEMINI), outcome.error)
        assertTrue(outcome.emissions.isEmpty())
        assertTrue(rewrite.requests.isEmpty())
    }

    @Test
    fun missingKeyFailsBeforeSending() = runTest {
        settings.update { it.copy(activeProvider = Provider.OPENAI, selectedModels = mapOf(Provider.OPENAI to "gpt-5")) }

        val outcome = useCase("text").outcome()

        assertEquals(RewriteError.MissingKey(Provider.OPENAI), outcome.error)
        assertTrue(outcome.emissions.isEmpty())
        assertTrue(rewrite.requests.isEmpty())
    }

    @Test
    fun blankKeyCountsAsMissing() = runTest {
        val blankKeys = FakeApiKeyRepository(mapOf(Provider.GEMINI to "  "))
        val withBlankKey = RewriteTextUseCase(settings, personalities, blankKeys, rewrite, history)

        assertEquals(RewriteError.MissingKey(Provider.GEMINI), withBlankKey("text").outcome().error)
    }

    @Test
    fun missingKeyIsReportedBeforeMissingModel() = runTest {
        settings.update { it.copy(activeProvider = Provider.OPENAI, selectedModels = emptyMap()) }

        assertEquals(RewriteError.MissingKey(Provider.OPENAI), useCase("text").outcome().error)
    }

    @Test
    fun completedTextIsCleaned() = runTest {
        rewrite.deltas = listOf("```text\n", "\"Hello ", "there.\"", "\n```")

        val emissions = useCase("text").toList()

        assertEquals(RewriteProgress.Completed("Hello there."), emissions.last())
        assertEquals("Hello there.", history.entries.value.single().result)
    }

    @Test
    fun streamingHidesLeadingFence() = runTest {
        rewrite.deltas = listOf("```", "text\n", "Hello", " there.", "\n```")

        val streamed = useCase("text").toList().filterIsInstance<RewriteProgress.Streaming>().map { it.text }

        assertEquals(listOf("Hello", "Hello there."), streamed)
    }

    @Test
    fun streamingNeverShowsTheClosingFence() = runTest {
        rewrite.deltas = listOf("```text\n", "Hello.", "\n``", "`\n")

        val emissions = useCase("text").toList()

        assertEquals(listOf("Hello."), emissions.filterIsInstance<RewriteProgress.Streaming>().map { it.text })
        assertEquals(RewriteProgress.Completed("Hello."), emissions.last())
    }

    @Test
    fun aRewriteCutOffAtTheOutputLimitIsNeitherCompletedNorSaved() = runTest {
        rewrite.deltas = listOf("The start of a long")
        rewrite.failure = RewriteError.Truncated(Provider.GEMINI, "gemini-3.5-flash")

        val outcome = useCase("text").outcome()

        assertEquals(RewriteError.Truncated(Provider.GEMINI, "gemini-3.5-flash"), outcome.error)
        assertTrue(outcome.emissions.none { it is RewriteProgress.Completed })
        assertTrue(history.entries.value.isEmpty())
    }

    @Test
    fun blankResultIsEmptyResponse() = runTest {
        rewrite.deltas = listOf(" ", "\n")

        val outcome = useCase("text").outcome()

        assertEquals(RewriteError.EmptyResponse(Provider.GEMINI), outcome.error)
        assertTrue(outcome.emissions.none { it is RewriteProgress.Completed })
        assertTrue(history.entries.value.isEmpty())
    }

    @Test
    fun noDeltasIsEmptyResponse() = runTest {
        rewrite.deltas = emptyList()

        assertEquals(RewriteError.EmptyResponse(Provider.GEMINI), useCase("text").outcome().error)
    }

    @Test
    fun resultThatCleansToNothingIsEmptyResponse() = runTest {
        rewrite.deltas = listOf("```\n", "\"\"", "\n```")

        assertEquals(RewriteError.EmptyResponse(Provider.GEMINI), useCase("text").outcome().error)
    }

    @Test
    fun savesHistoryWhenEnabled() = runTest {
        settings.update { it.copy(activePersonalityId = professional.id) }

        useCase("hello world").toList()

        assertEquals(
            listOf(
                HistoryEntry(
                    id = "entry-1",
                    original = "hello world",
                    result = "Hello world.",
                    personalityName = professional.name,
                    personalityIcon = professional.icon,
                    provider = Provider.GEMINI,
                    model = "gemini-3.5-flash",
                    timestampMillis = 1_700_000_000_000L,
                ),
            ),
            history.entries.value,
        )
    }

    @Test
    fun savesHistoryBeforeCompletedIsDelivered() = runTest {
        val completed = useCase("text").first { it is RewriteProgress.Completed }

        assertEquals(RewriteProgress.Completed("Hello world."), completed)
        assertEquals(1, history.entries.value.size)
    }

    @Test
    fun doesNotSaveHistoryWhenDisabled() = runTest {
        settings.update { it.copy(historyEnabled = false) }

        val emissions = useCase("text").toList()

        assertEquals(RewriteProgress.Completed("Hello world."), emissions.last())
        assertTrue(history.entries.value.isEmpty())
    }

    @Test
    fun historySaveFailureStillCompletesTheRewrite() = runTest {
        history.failure = IllegalStateException("disk full")

        val outcome = useCase("text").outcome()

        assertEquals(null, outcome.error)
        assertTrue(outcome.emissions.last() is RewriteProgress.Completed)
        assertTrue(history.entries.value.isEmpty())
    }

    @Test
    fun rewriteErrorsPropagateUnchanged() = runTest {
        val quota = RewriteError.QuotaExceeded(Provider.GEMINI, "gemini-3.5-flash", "Resource has been exhausted")
        rewrite.deltas = listOf("Hel")
        rewrite.failure = quota

        val outcome = useCase("text").outcome()

        assertSame(quota, outcome.error)
        assertEquals(
            listOf(
                RewriteProgress.Started(Provider.GEMINI, "gemini-3.5-flash", "Gemini 3.5 Flash", DefaultPersonalities.plainEnglish),
                RewriteProgress.Streaming("Hel"),
            ),
            outcome.emissions,
        )
        assertTrue(history.entries.value.isEmpty())
    }

    @Test
    fun errorsBeforeAnyTextPropagateUnchanged() = runTest {
        val invalid = RewriteError.InvalidKey(Provider.GEMINI, "API key not valid", 400)
        rewrite.deltas = emptyList()
        rewrite.failure = invalid

        val outcome = useCase("text").outcome()

        assertSame(invalid, outcome.error)
        assertEquals(1, outcome.emissions.size)
    }

    @Test
    fun otherExceptionsPropagateUnchanged() = runTest {
        val failure = IllegalStateException("boom")
        rewrite.failure = failure

        assertSame(failure, useCase("text").outcome().error)
    }

    @Test
    fun nothingRunsUntilCollected() = runTest {
        useCase("text")

        assertTrue(rewrite.requests.isEmpty())
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun cancellingTheCollectorCancelsTheRequest() = runTest(UnconfinedTestDispatcher()) {
        var requestCancelled = false
        rewrite.stream = {
            flow {
                emit("Hel")
                try {
                    awaitCancellation()
                } finally {
                    requestCancelled = true
                }
            }
        }
        val emissions = mutableListOf<RewriteProgress>()

        val job = launch { useCase("text").collect { emissions += it } }
        job.cancel()
        job.join()

        assertTrue(requestCancelled)
        assertEquals(RewriteProgress.Streaming("Hel"), emissions.last())
        assertTrue(history.entries.value.isEmpty())
    }
}
