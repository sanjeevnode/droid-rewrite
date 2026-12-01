package com.sanjeevnode.droid_rewrite.presentation.rewrite

import com.sanjeevnode.droid_rewrite.R
import com.sanjeevnode.droid_rewrite.domain.fakes.FakeApiKeyRepository
import com.sanjeevnode.droid_rewrite.domain.fakes.FakeHistoryRepository
import com.sanjeevnode.droid_rewrite.domain.fakes.FakeModelRepository
import com.sanjeevnode.droid_rewrite.domain.fakes.FakePersonalityRepository
import com.sanjeevnode.droid_rewrite.domain.fakes.FakeRewriteRepository
import com.sanjeevnode.droid_rewrite.domain.fakes.FakeSettingsRepository
import com.sanjeevnode.droid_rewrite.domain.model.AppSettings
import com.sanjeevnode.droid_rewrite.domain.model.DefaultPersonalities
import com.sanjeevnode.droid_rewrite.domain.model.Provider
import com.sanjeevnode.droid_rewrite.domain.model.RewriteError
import com.sanjeevnode.droid_rewrite.domain.model.StorageStatus
import com.sanjeevnode.droid_rewrite.domain.repository.SettingsRepository
import com.sanjeevnode.droid_rewrite.domain.text.RewriteLimits
import com.sanjeevnode.droid_rewrite.domain.text.WordDiff
import com.sanjeevnode.droid_rewrite.domain.usecase.RewriteTextUseCase
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.IOException
import kotlin.coroutines.cancellation.CancellationException

@OptIn(ExperimentalCoroutinesApi::class)
class RewriteViewModelTest {
    private val dispatcher = StandardTestDispatcher()

    private val shorter = DefaultPersonalities.starters.first { it.id == "starter-shorter" }
    private val professional = DefaultPersonalities.starters.first { it.id == "starter-professional" }

    private val settings = FakeSettingsRepository(
        AppSettings(activeProvider = Provider.GEMINI, selectedModels = mapOf(Provider.GEMINI to MODEL)),
    )
    private val personalities = FakePersonalityRepository()
    private val keys = FakeApiKeyRepository(mapOf(Provider.GEMINI to "gemini-key"))
    private val rewrite = FakeRewriteRepository(listOf("Hello", " world."))
    private val useCase = RewriteTextUseCase(
        settings = settings,
        personalities = personalities,
        apiKeys = keys,
        rewrite = rewrite,
        history = FakeHistoryRepository(),
    )

    @Before
    fun setUp() = Dispatchers.setMain(dispatcher)

    @After
    fun tearDown() = Dispatchers.resetMain()

    private val storageStatus = MutableStateFlow(StorageStatus.AVAILABLE)

    private fun viewModel(settings: SettingsRepository = this.settings) =
        RewriteViewModel(useCase, settings, personalities, storageStatus, diffDispatcher = dispatcher)

    private fun TestScope.effectsOf(viewModel: RewriteViewModel): List<RewriteEffect> {
        val effects = mutableListOf<RewriteEffect>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.effects.toList(effects) }
        return effects
    }

    /** A stream that sends [first] and then waits until it is cancelled, recording the cancellation. */
    private class HangingStream(private val first: String? = null) {
        var cancelled = false
            private set

        fun flow(): Flow<String> = flow {
            try {
                first?.let { emit(it) }
                awaitCancellation()
            } catch (cancellation: CancellationException) {
                cancelled = true
                throw cancellation
            }
        }
    }

    private fun editable(text: String = ORIGINAL, caller: String? = CALLER) =
        RewriteRequest(RewriteSource.Selection, text, readOnly = false, callerPackage = caller)

    /** Auto-replace on, in [CALLER], where the user has tapped Replace before. */
    private suspend fun autoReplaceInCaller() = settings.update { it.copy(autoReplace = true, autoReplaceApps = setOf(CALLER)) }

    @Test
    fun loadingShowsTheModelAndPersonalityOnceTheRequestStarts() = runTest {
        val gate = CompletableDeferred<Unit>()
        rewrite.stream = { flow { gate.await() } }
        val viewModel = viewModel()

        viewModel.start(editable())
        runCurrent()

        val loading = viewModel.state.value as RewriteUiState.Loading
        assertEquals(ORIGINAL, loading.original)
        assertEquals(DefaultPersonalities.plainEnglish, loading.personality)
        assertEquals("Gemini 3.5 Flash", loading.modelDisplayName)
        assertTrue(loading.editable)
        gate.complete(Unit)
    }

    @Test
    fun happyPathStreamsThenCompletes() = runTest {
        val gate = CompletableDeferred<Unit>()
        rewrite.stream = {
            flow {
                emit("Hello")
                gate.await()
                emit(" world.")
            }
        }
        val viewModel = viewModel()
        val effects = effectsOf(viewModel)

        viewModel.start(editable())
        runCurrent()
        val streaming = viewModel.state.value as RewriteUiState.Result
        assertEquals("Hello", streaming.text)
        assertTrue(streaming.streaming)
        assertTrue(effects.isEmpty())

        gate.complete(Unit)
        runCurrent()
        val result = viewModel.state.value as RewriteUiState.Result
        assertEquals("Hello world.", result.text)
        assertFalse(result.streaming)
        assertEquals(MODEL, result.modelId)
        assertEquals(DefaultPersonalities.plainEnglish, result.personality)
        assertTrue(result.editable)
        assertFalse(result.showReadOnlyNote)
        assertEquals(listOf(RewriteEffect.Succeeded), effects)
        assertEquals(ORIGINAL, rewrite.requests.single().text)
    }

    @Test
    fun happyPathEmitsEveryStepInOrder() = runTest {
        val viewModel = viewModel()
        val states = mutableListOf<String>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.state.collect { state ->
                states += when (state) {
                    is RewriteUiState.Loading -> "Loading(${state.personality?.name}, ${state.modelDisplayName})"
                    is RewriteUiState.Result -> "Result(${state.text}, streaming=${state.streaming})"
                    else -> state.javaClass.simpleName
                }
            }
        }

        viewModel.start(editable())
        advanceUntilIdle()

        assertEquals(
            listOf(
                "Waiting",
                "Loading(null, null)",
                "Loading(Plain English (STE), Gemini 3.5 Flash)",
                "Result(Hello, streaming=true)",
                "Result(Hello world., streaming=true)",
                "Result(Hello world., streaming=false)",
            ),
            states,
        )
    }

    @Test
    fun askEachTimeShowsThePickerFirstAndRewritesWithThePick() = runTest {
        settings.update { it.copy(askEachTime = true, activePersonalityId = professional.id) }
        val viewModel = viewModel()

        viewModel.start(editable())
        advanceUntilIdle()
        val picking = viewModel.state.value as RewriteUiState.Picking
        assertEquals(DefaultPersonalities.initial, picking.personalities)
        assertEquals(professional.id, picking.activeId)
        assertTrue(rewrite.requests.isEmpty())

        viewModel.pick(shorter.id)
        advanceUntilIdle()
        val result = viewModel.state.value as RewriteUiState.Result
        assertEquals(shorter, result.personality)
        assertEquals(shorter.prompt, rewrite.requests.single().systemPrompt)
    }

    @Test
    fun retryCancelsTheRunningRequestAndRunsAgain() = runTest {
        val first = HangingStream("Hel")
        rewrite.stream = first::flow
        val viewModel = viewModel()
        viewModel.start(editable())
        runCurrent()
        assertTrue((viewModel.state.value as RewriteUiState.Result).streaming)

        rewrite.stream = null
        viewModel.retry()
        advanceUntilIdle()

        assertTrue(first.cancelled)
        assertEquals(2, rewrite.requests.size)
        assertEquals("Hello world.", (viewModel.state.value as RewriteUiState.Result).text)
        assertEquals(DefaultPersonalities.plainEnglish.prompt, rewrite.requests.last().systemPrompt)
    }

    @Test
    fun retryAfterAnErrorRunsAgain() = runTest {
        rewrite.failure = RewriteError.Network(Provider.GEMINI, "Could not connect to the server.")
        val viewModel = viewModel()
        viewModel.start(editable())
        advanceUntilIdle()
        assertTrue(viewModel.state.value is RewriteUiState.Error)

        rewrite.failure = null
        viewModel.retry()
        advanceUntilIdle()

        assertEquals("Hello world.", (viewModel.state.value as RewriteUiState.Result).text)
    }

    @Test
    fun switchingPersonalityCancelsAndRerunsWithTheNewOne() = runTest {
        val first = HangingStream()
        rewrite.stream = first::flow
        val viewModel = viewModel()
        viewModel.start(editable())
        runCurrent()

        rewrite.stream = null
        viewModel.switchPersonality(shorter.id)
        runCurrent()
        assertTrue(first.cancelled)
        advanceUntilIdle()

        val result = viewModel.state.value as RewriteUiState.Result
        assertEquals(shorter, result.personality)
        assertEquals(shorter.prompt, rewrite.requests.last().systemPrompt)

        viewModel.retry()
        advanceUntilIdle()
        assertEquals(shorter.prompt, rewrite.requests.last().systemPrompt)
    }

    @Test
    fun replaceFinishesWithTheResult() = runTest {
        val viewModel = viewModel()
        val effects = effectsOf(viewModel)
        viewModel.start(editable())
        advanceUntilIdle()

        viewModel.replace()
        viewModel.replace()
        advanceUntilIdle()

        assertEquals(listOf(RewriteEffect.Succeeded, RewriteEffect.Finish("Hello world.")), effects)
    }

    @Test
    fun replaceRemembersTheCallerAsAnAppWhereAutoReplaceMayApply() = runTest {
        settings.update { it.copy(autoReplaceApps = setOf("com.example.mail")) }
        val viewModel = viewModel()
        viewModel.start(editable())
        advanceUntilIdle()

        viewModel.replace()
        advanceUntilIdle()

        assertEquals(listOf("com.example.mail", CALLER), settings.current.autoReplaceApps.toList())
    }

    @Test
    fun aCallerThatCannotBeRememberedNeverHoldsTheResultBack() = runTest {
        val failing = object : SettingsRepository by settings {
            override suspend fun update(transform: (AppSettings) -> AppSettings) = throw IOException("No space left on device")
        }
        val hanging = object : SettingsRepository by settings {
            override suspend fun update(transform: (AppSettings) -> AppSettings) = awaitCancellation()
        }
        for (repository in listOf(failing, hanging)) {
            val viewModel = viewModel(repository)
            val effects = effectsOf(viewModel)
            viewModel.start(editable())
            advanceUntilIdle()

            viewModel.replace()
            advanceUntilIdle()

            assertEquals(RewriteEffect.Finish("Hello world."), effects.last())
        }
    }

    @Test
    fun autoReplaceShowsThePreviewInAnAppTheUserNeverReplacedIn() = runTest {
        settings.update { it.copy(autoReplace = true, autoReplaceApps = setOf("com.example.mail")) }
        val viewModel = viewModel()
        val effects = effectsOf(viewModel)

        viewModel.start(editable(caller = "com.example.unknown"))
        advanceUntilIdle()

        assertEquals(listOf(RewriteEffect.Succeeded), effects)
        assertNull(viewModel.closing)
        assertTrue(viewModel.state.value is RewriteUiState.Result)
    }

    @Test
    fun replaceKeepsTheWhitespaceAroundTheSelection() = runTest {
        val viewModel = viewModel()
        val effects = effectsOf(viewModel)
        viewModel.start(editable("hello world \n"))
        advanceUntilIdle()

        viewModel.replace()
        advanceUntilIdle()

        assertEquals(RewriteEffect.Finish("Hello world. \n"), effects.last())
        // What the sheet shows, copies and saves stays trimmed.
        assertEquals("Hello world.", (viewModel.state.value as RewriteUiState.Result).text)
    }

    @Test
    fun autoReplaceKeepsTheWhitespaceAroundTheSelectionToo() = runTest {
        autoReplaceInCaller()
        val viewModel = viewModel()
        val effects = effectsOf(viewModel)

        viewModel.start(editable("hello world "))
        advanceUntilIdle()

        assertEquals(listOf(RewriteEffect.Finish("Hello world. ")), effects)
    }

    @Test
    fun replaceWaitsForTheCompleteText() = runTest {
        rewrite.stream = HangingStream("Hel")::flow
        val viewModel = viewModel()
        val effects = effectsOf(viewModel)
        viewModel.start(editable())
        runCurrent()

        viewModel.replace()
        viewModel.copy()

        assertTrue(effects.isEmpty())
    }

    @Test
    fun autoReplaceFinishesAsSoonAsTheResultIsComplete() = runTest {
        autoReplaceInCaller()
        val viewModel = viewModel()
        val effects = effectsOf(viewModel)

        viewModel.start(editable())
        advanceUntilIdle()

        assertEquals(listOf(RewriteEffect.Finish("Hello world.")), effects)
    }

    @Test
    fun readOnlySourcesNeverReplace() = runTest {
        autoReplaceInCaller()
        val requests = listOf(
            RewriteRequest(RewriteSource.Selection, ORIGINAL, readOnly = true),
            RewriteRequest(RewriteSource.Share, ORIGINAL, readOnly = true),
            RewriteRequest(RewriteSource.Clipboard, ORIGINAL, readOnly = true),
        )
        for (request in requests) {
            val viewModel = viewModel()
            val effects = effectsOf(viewModel)
            viewModel.start(request)
            advanceUntilIdle()

            viewModel.replace()

            val result = viewModel.state.value as RewriteUiState.Result
            assertFalse(result.editable)
            assertEquals(request.source == RewriteSource.Selection, result.showReadOnlyNote)
            assertEquals(listOf(RewriteEffect.Succeeded), effects)
        }
    }

    @Test
    fun dismissCancelsTheRequestInFlight() = runTest {
        val stream = HangingStream("Hel")
        rewrite.stream = stream::flow
        val viewModel = viewModel()
        val effects = effectsOf(viewModel)
        viewModel.start(editable())
        runCurrent()

        viewModel.dismiss()
        runCurrent()

        assertTrue(stream.cancelled)
        assertEquals(listOf(RewriteEffect.Finish(null)), effects)

        viewModel.retry()
        viewModel.dismiss()
        runCurrent()
        assertEquals(1, rewrite.requests.size)
        assertEquals(1, effects.size)
    }

    /**
     * The activity starts the sheet on the main thread, where the ViewModel's coroutines run at once until they
     * suspend. With settings already in memory, the start job runs the rewrite job before it returns.
     */
    private fun TestScope.runEverythingAtOnce() = Dispatchers.setMain(UnconfinedTestDispatcher(testScheduler))

    @Test
    fun dismissCancelsTheRequestEvenWhenEverythingStartsAtOnce() = runTest {
        runEverythingAtOnce()
        val stream = HangingStream("Hel")
        rewrite.stream = stream::flow
        val viewModel = viewModel()

        viewModel.start(editable())
        assertTrue((viewModel.state.value as RewriteUiState.Result).streaming)
        viewModel.dismiss()

        assertTrue("the request outlived the sheet", stream.cancelled)
    }

    @Test
    fun retryReplacesTheFirstRequestEvenWhenEverythingStartsAtOnce() = runTest {
        runEverythingAtOnce()
        val first = HangingStream("Hel")
        rewrite.stream = first::flow
        val viewModel = viewModel()
        viewModel.start(editable())

        val second = HangingStream("Second")
        rewrite.stream = second::flow
        viewModel.retry()
        assertTrue("the first request kept running", first.cancelled)
        assertEquals("Second", (viewModel.state.value as RewriteUiState.Result).text)

        viewModel.switchPersonality(shorter.id)
        assertTrue("the second request kept running", second.cancelled)
        assertEquals(3, rewrite.requests.size)
    }

    @Test
    fun aCancellationThatIsNotTheSheetsShowsAnErrorInsteadOfLoadingForever() = runTest {
        rewrite.stream = { flow { throw CancellationException("Timed out inside the request.") } }
        val viewModel = viewModel()
        val effects = effectsOf(viewModel)

        viewModel.start(editable())
        advanceUntilIdle()

        val error = viewModel.state.value as RewriteUiState.Error
        assertEquals(UiText.Res(R.string.rewrite_error_unknown_title), error.copy.title)
        assertNull(error.copy.details)
        assertEquals(listOf(RewriteEffect.Failed), effects)

        rewrite.stream = null
        viewModel.retry()
        advanceUntilIdle()
        assertEquals("Hello world.", (viewModel.state.value as RewriteUiState.Result).text)
    }

    @Test
    fun textLongerThanOneRewriteTakesIsNeitherSentNorSaved() = runTest {
        val viewModel = viewModel()
        val effects = effectsOf(viewModel)
        val tooLong = "word ".repeat(RewriteLimits.MAX_INPUT_CHARS / 5) + "x"

        viewModel.start(editable(tooLong))
        advanceUntilIdle()
        viewModel.retry()
        advanceUntilIdle()

        assertEquals(RewriteUiState.TooLong(tooLong.length, RewriteLimits.MAX_INPUT_CHARS), viewModel.state.value)
        assertTrue(rewrite.requests.isEmpty())
        assertTrue(effects.isEmpty())
    }

    @Test
    fun textOfExactlyTheLimitIsRewritten() = runTest {
        val viewModel = viewModel()
        viewModel.start(editable("x".repeat(RewriteLimits.MAX_INPUT_CHARS)))
        advanceUntilIdle()

        assertEquals(1, rewrite.requests.size)
    }

    @Test
    fun aPrivateClipboardIsEmptyAndSendsNothing() = runTest {
        settings.update { it.copy(autoReplace = true) }
        val request = RewriteRequest(RewriteSource.Clipboard, null, readOnly = true).withPrivateClip()
        val viewModel = viewModel()
        val effects = effectsOf(viewModel)

        viewModel.start(request)
        advanceUntilIdle()
        viewModel.retry()
        advanceUntilIdle()

        assertEquals(RewriteUiState.Empty(RewriteSource.Clipboard, privateClip = true), viewModel.state.value)
        assertTrue(rewrite.requests.isEmpty())
        assertTrue(effects.isEmpty())
    }

    @Test
    fun blankInputIsEmptyAndSendsNothing() = runTest {
        for (request in listOf(editable("   \n"), RewriteRequest(RewriteSource.Clipboard, null, readOnly = true).withText(null))) {
            val viewModel = viewModel()
            viewModel.start(request)
            advanceUntilIdle()

            assertEquals(RewriteUiState.Empty(request.source), viewModel.state.value)
        }
        assertTrue(rewrite.requests.isEmpty())
    }

    @Test
    fun startIsIgnoredAfterTheFirstCall() = runTest {
        val viewModel = viewModel()
        assertFalse(viewModel.isStarted)
        assertEquals(RewriteUiState.Waiting, viewModel.state.value)

        viewModel.start(editable())
        viewModel.start(editable("Something else"))
        advanceUntilIdle()

        assertTrue(viewModel.isStarted)
        assertEquals(listOf(ORIGINAL), rewrite.requests.map { it.text })
    }

    @Test
    fun errorsBecomeCopyWithDetailsAndARejectEffect() = runTest {
        rewrite.deltas = emptyList()
        rewrite.failure = RewriteError.Overloaded(Provider.GEMINI, MODEL, "The model is overloaded.", 503)
        val viewModel = viewModel()
        val effects = effectsOf(viewModel)

        viewModel.start(editable())
        advanceUntilIdle()

        val error = viewModel.state.value as RewriteUiState.Error
        assertEquals(UiText.Res(R.string.rewrite_error_overloaded_title, listOf("Gemini")), error.copy.title)
        assertEquals("HTTP 503 · $MODEL\nThe model is overloaded.", error.copy.details)
        assertEquals(listOf(RewriteEffect.Failed), effects)
    }

    @Test
    fun aMissingKeyOffersSettings() = runTest {
        keys.setKey(Provider.GEMINI, null)
        val viewModel = viewModel()
        val effects = effectsOf(viewModel)

        viewModel.start(editable())
        advanceUntilIdle()
        val error = viewModel.state.value as RewriteUiState.Error
        assertEquals(UiText.Res(R.string.rewrite_error_missing_key_title, listOf("Gemini")), error.copy.title)
        assertNull(error.copy.details)

        viewModel.openSettings()
        viewModel.dismiss()
        assertEquals(listOf(RewriteEffect.Failed, RewriteEffect.OpenSettings), effects)
    }

    @Test
    fun detailsNeverContainTheUsersText() = runTest {
        rewrite.deltas = emptyList()
        rewrite.failure = RewriteError.BadRequest(Provider.GEMINI, "Cannot process: $ORIGINAL", 400)
        val viewModel = viewModel()

        viewModel.start(editable())
        advanceUntilIdle()

        val details = (viewModel.state.value as RewriteUiState.Error).copy.details.orEmpty()
        assertFalse(details.contains(ORIGINAL))
        assertFalse(details.contains("gemini-key"))
        assertTrue(details.startsWith("HTTP 400 · $MODEL"))
    }

    @Test
    fun compareComputesTheWordDiff() = runTest {
        val viewModel = viewModel()
        viewModel.start(editable())
        advanceUntilIdle()

        viewModel.toggleCompare()
        val compared = viewModel.state.value as RewriteUiState.Result
        assertTrue(compared.compare)
        assertEquals(WordDiff.diff(ORIGINAL, "Hello world."), compared.diff)

        viewModel.toggleCompare()
        assertFalse((viewModel.state.value as RewriteUiState.Result).compare)
    }

    @Test
    fun compareOfLongTextIsComputedOnTheDiffDispatcher() = runTest {
        val long = List(RewriteViewModel.LONG_TEXT_CHARS / 4) { "word" }.joinToString(" ")
        rewrite.deltas = listOf(long.uppercase())
        val viewModel = viewModel()
        viewModel.start(editable(long))
        advanceUntilIdle()

        viewModel.toggleCompare()
        val pending = viewModel.state.value as RewriteUiState.Result
        assertTrue(pending.compare)
        assertNull(pending.diff)

        advanceUntilIdle()
        assertEquals(WordDiff.diff(long, long.uppercase()), (viewModel.state.value as RewriteUiState.Result).diff)
    }

    @Test
    fun copyAndShareSendTheResult() = runTest {
        val viewModel = viewModel()
        val effects = effectsOf(viewModel)
        viewModel.start(editable())
        advanceUntilIdle()

        viewModel.copy()
        viewModel.share()

        assertEquals(
            listOf(RewriteEffect.Succeeded, RewriteEffect.Copy("Hello world."), RewriteEffect.Share("Hello world.")),
            effects,
        )
    }

    @Test
    fun copiedConfirmationLastsTwoSeconds() = runTest {
        val viewModel = viewModel()
        viewModel.start(editable())
        advanceUntilIdle()

        viewModel.showCopied()
        assertTrue((viewModel.state.value as RewriteUiState.Result).copied)

        advanceTimeBy(RewriteViewModel.COPIED_MILLIS - 1)
        assertTrue((viewModel.state.value as RewriteUiState.Result).copied)
        advanceTimeBy(2)
        assertFalse((viewModel.state.value as RewriteUiState.Result).copied)
    }

    @Test
    fun closingRemembersHowTheSheetEndsAndIgnoresLaterRequests() = runTest {
        val replaced = viewModel()
        replaced.start(editable())
        advanceUntilIdle()
        assertNull(replaced.closing)
        replaced.replace()
        replaced.dismiss()
        replaced.openSettings()
        assertEquals(RewriteEffect.Finish("Hello world."), replaced.closing)

        val dismissed = viewModel()
        dismissed.start(editable())
        dismissed.dismiss()
        dismissed.replace()
        assertEquals(RewriteEffect.Finish(null), dismissed.closing)

        val settingsOpened = viewModel()
        settingsOpened.start(editable())
        advanceUntilIdle()
        settingsOpened.openSettings()
        assertEquals(RewriteEffect.OpenSettings, settingsOpened.closing)
    }

    @Test
    fun autoReplaceIsRememberedAsTheWayTheSheetCloses() = runTest {
        autoReplaceInCaller()
        val viewModel = viewModel()

        viewModel.start(editable())
        advanceUntilIdle()

        assertEquals(RewriteEffect.Finish("Hello world."), viewModel.closing)
    }

    @Test
    fun everyRewriteErrorBecomesTheErrorStateWithItsCopy() = runTest {
        val errors = listOf(
            RewriteError.MissingKey(Provider.GEMINI),
            RewriteError.InvalidKey(Provider.GEMINI, "API key not valid.", 400),
            RewriteError.NoModel(Provider.GEMINI),
            RewriteError.QuotaExceeded(Provider.GEMINI, MODEL, "Quota exceeded."),
            RewriteError.Overloaded(Provider.GEMINI, MODEL, "Overloaded.", 503),
            RewriteError.ModelUnavailable(Provider.GEMINI, MODEL, "Not available."),
            RewriteError.BadRequest(Provider.GEMINI, "Invalid argument.", 400),
            RewriteError.Server(Provider.GEMINI, "Internal error.", 500),
            RewriteError.Network(Provider.GEMINI, "Could not connect to the server."),
            RewriteError.Timeout(Provider.GEMINI, 30),
            RewriteError.EmptyResponse(Provider.GEMINI),
            RewriteError.StorageReset,
        )
        for (error in errors) {
            rewrite.deltas = emptyList()
            rewrite.failure = error
            val viewModel = viewModel()
            val effects = effectsOf(viewModel)

            viewModel.start(editable())
            advanceUntilIdle()

            val state = viewModel.state.value as RewriteUiState.Error
            assertEquals("$error", RewriteErrorCopy.of(error, model = MODEL, userText = ORIGINAL), state.copy)
            assertTrue("$error has a headline", state.copy.title.let { it is UiText.Res && it.id != 0 })
            assertEquals("$error rejects", listOf(RewriteEffect.Failed), effects)
        }
    }

    @Test
    fun aFailureMidStreamReplacesThePartialTextWithTheError() = runTest {
        rewrite.deltas = listOf("Hel")
        rewrite.failure = RewriteError.Network(Provider.GEMINI, "The connection failed.")
        val viewModel = viewModel()
        val effects = effectsOf(viewModel)

        viewModel.start(editable())
        advanceUntilIdle()

        assertTrue(viewModel.state.value is RewriteUiState.Error)
        assertEquals(listOf(RewriteEffect.Failed), effects)
        viewModel.replace()
        viewModel.copy()
        assertEquals(listOf(RewriteEffect.Failed), effects)
    }

    @Test
    fun actionsOutsideTheirStateAreIgnored() = runTest {
        settings.update { it.copy(askEachTime = true) }
        val viewModel = viewModel()
        viewModel.start(editable())
        advanceUntilIdle()

        viewModel.retry()
        viewModel.switchPersonality(shorter.id)
        viewModel.toggleCompare()
        viewModel.replace()
        advanceUntilIdle()
        assertTrue(viewModel.state.value is RewriteUiState.Picking)
        assertTrue(rewrite.requests.isEmpty())

        viewModel.pick(shorter.id)
        advanceUntilIdle()
        viewModel.pick(professional.id)
        advanceUntilIdle()
        assertEquals(listOf(shorter.prompt), rewrite.requests.map { it.systemPrompt })
    }

    @Test
    fun dismissingThePickerSendsNothing() = runTest {
        settings.update { it.copy(askEachTime = true) }
        val viewModel = viewModel()
        val effects = effectsOf(viewModel)
        viewModel.start(editable())
        advanceUntilIdle()

        viewModel.dismiss()
        viewModel.pick(shorter.id)
        advanceUntilIdle()

        assertEquals(listOf(RewriteEffect.Finish(null)), effects)
        assertTrue(rewrite.requests.isEmpty())
    }

    private companion object {
        const val MODEL = "gemini-3.5-flash"
        const val CALLER = "com.example.notes"
        const val ORIGINAL = "hey can u send me the report by tmrw"
    }
}
