package com.sanjeevnode.droid_rewrite.presentation.rewrite

import com.sanjeevnode.droid_rewrite.domain.fakes.FakeApiKeyRepository
import com.sanjeevnode.droid_rewrite.domain.fakes.FakeHistoryRepository
import com.sanjeevnode.droid_rewrite.domain.fakes.FakePersonalityRepository
import com.sanjeevnode.droid_rewrite.domain.fakes.FakeRewriteRepository
import com.sanjeevnode.droid_rewrite.domain.fakes.FakeSettingsRepository
import com.sanjeevnode.droid_rewrite.domain.model.AppSettings
import com.sanjeevnode.droid_rewrite.domain.model.Provider
import com.sanjeevnode.droid_rewrite.domain.model.StorageStatus
import com.sanjeevnode.droid_rewrite.domain.repository.SettingsRepository
import com.sanjeevnode.droid_rewrite.domain.usecase.RewriteTextUseCase
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/**
 * The sheet while saved data cannot be opened: it says so instead of waiting silently on reads that only finish
 * once the key store answers, and carries on by itself when it does.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class RewriteViewModelStorageTest {
    private val dispatcher = StandardTestDispatcher()
    private val storageStatus = MutableStateFlow(StorageStatus.AVAILABLE)
    private val stored = FakeSettingsRepository(
        AppSettings(activeProvider = Provider.GEMINI, selectedModels = mapOf(Provider.GEMINI to MODEL)),
    )

    /** Settings that load only once [unlock] completes, like a store waiting for the key store. */
    private val unlock = CompletableDeferred<Unit>()
    private val settings = object : SettingsRepository {
        override val settings: Flow<AppSettings> = flow {
            unlock.await()
            emitAll(stored.settings)
        }

        override suspend fun update(transform: (AppSettings) -> AppSettings) = stored.update(transform)
    }
    private val personalities = FakePersonalityRepository()
    private val rewrite = FakeRewriteRepository(listOf("Hello", " world."))
    private val useCase = RewriteTextUseCase(
        settings = settings,
        personalities = personalities,
        apiKeys = FakeApiKeyRepository(mapOf(Provider.GEMINI to "gemini-key")),
        rewrite = rewrite,
        history = FakeHistoryRepository(),
    )

    @Before
    fun setUp() = Dispatchers.setMain(dispatcher)

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun viewModel() = RewriteViewModel(useCase, settings, personalities, storageStatus, diffDispatcher = dispatcher)

    private fun TestScope.effectsOf(viewModel: RewriteViewModel): List<RewriteEffect> {
        val effects = mutableListOf<RewriteEffect>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.effects.toList(effects) }
        return effects
    }

    private val selection = RewriteRequest(RewriteSource.Selection, ORIGINAL, readOnly = false, callerPackage = "com.example.mail")

    @Test
    fun storageUnavailableWhenTheSheetStartsShowsTheNoticeWithAReject() = runTest {
        storageStatus.value = StorageStatus.UNAVAILABLE
        val viewModel = viewModel()
        val effects = effectsOf(viewModel)

        viewModel.start(selection)
        runCurrent()

        assertEquals(RewriteUiState.StorageUnavailable, viewModel.state.value)
        assertEquals(listOf(RewriteEffect.Failed), effects)
        assertTrue(rewrite.requests.isEmpty())
    }

    @Test
    fun storageThatFailsWhileTheSheetWaitsShowsTheNoticeAndTheSheetCarriesOnWhenItRecovers() = runTest {
        val viewModel = viewModel()
        viewModel.start(selection)
        runCurrent()
        assertEquals(RewriteUiState.Waiting, viewModel.state.value)

        storageStatus.value = StorageStatus.UNAVAILABLE
        runCurrent()
        assertEquals(RewriteUiState.StorageUnavailable, viewModel.state.value)

        storageStatus.value = StorageStatus.AVAILABLE
        runCurrent()
        assertEquals(RewriteUiState.Waiting, viewModel.state.value)

        unlock.complete(Unit)
        advanceUntilIdle()
        assertEquals("Hello world.", (viewModel.state.value as RewriteUiState.Result).text)
    }

    @Test
    fun dataThatComesBackBeforeTheStatusReplacesTheNoticeWithTheResult() = runTest {
        storageStatus.value = StorageStatus.UNAVAILABLE
        val viewModel = viewModel()
        viewModel.start(selection)
        runCurrent()

        unlock.complete(Unit)
        advanceUntilIdle()

        assertEquals("Hello world.", (viewModel.state.value as RewriteUiState.Result).text)
    }

    @Test
    fun aLoadingSheetIsCoveredAndComesBackAsItWas() = runTest {
        unlock.complete(Unit)
        rewrite.stream = { flow { awaitCancellation() } }
        val viewModel = viewModel()
        viewModel.start(selection)
        runCurrent()
        val loading = viewModel.state.value as RewriteUiState.Loading

        storageStatus.value = StorageStatus.UNAVAILABLE
        runCurrent()
        assertEquals(RewriteUiState.StorageUnavailable, viewModel.state.value)

        storageStatus.value = StorageStatus.AVAILABLE
        runCurrent()
        assertEquals(loading, viewModel.state.value)
    }

    @Test
    fun aResultIsNeverCovered() = runTest {
        unlock.complete(Unit)
        val viewModel = viewModel()
        viewModel.start(selection)
        advanceUntilIdle()
        val result = viewModel.state.value as RewriteUiState.Result

        storageStatus.value = StorageStatus.UNAVAILABLE
        runCurrent()

        assertEquals(result, viewModel.state.value)
    }

    @Test
    fun openRewriteClosesTheSheetIntoTheAppAndRetryWaitsForStorage() = runTest {
        storageStatus.value = StorageStatus.UNAVAILABLE
        val viewModel = viewModel()
        val effects = effectsOf(viewModel)
        viewModel.start(selection)
        runCurrent()

        viewModel.retry()
        runCurrent()
        assertEquals(RewriteUiState.StorageUnavailable, viewModel.state.value)

        viewModel.openApp()
        runCurrent()
        assertEquals(RewriteEffect.OpenApp, viewModel.closing)
        assertEquals(RewriteEffect.OpenApp, effects.last())
        assertTrue(rewrite.requests.isEmpty())
    }

    private companion object {
        const val MODEL = "gemini-3.5-flash"
        const val ORIGINAL = "can u send me the report"
    }
}
