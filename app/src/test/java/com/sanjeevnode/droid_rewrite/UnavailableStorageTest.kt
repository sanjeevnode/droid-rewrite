package com.sanjeevnode.droid_rewrite

import androidx.lifecycle.SavedStateHandle
import com.sanjeevnode.droid_rewrite.data.local.FlakyCipher
import com.sanjeevnode.droid_rewrite.data.local.ModelCacheDataSourceImpl
import com.sanjeevnode.droid_rewrite.data.local.datastore.EncryptedDataStores
import com.sanjeevnode.droid_rewrite.data.local.datastore.LocalStore
import com.sanjeevnode.droid_rewrite.data.local.datastore.StoreAvailability
import com.sanjeevnode.droid_rewrite.data.local.model.ApiKeys
import com.sanjeevnode.droid_rewrite.data.local.model.ModelCache
import com.sanjeevnode.droid_rewrite.data.local.softwareCipher
import com.sanjeevnode.droid_rewrite.data.local.softwareKey
import com.sanjeevnode.droid_rewrite.data.local.testStores
import com.sanjeevnode.droid_rewrite.data.repository.ApiKeyRepositoryImpl
import com.sanjeevnode.droid_rewrite.data.repository.HistoryRepositoryImpl
import com.sanjeevnode.droid_rewrite.data.repository.ModelRepositoryImpl
import com.sanjeevnode.droid_rewrite.data.repository.PersonalityRepositoryImpl
import com.sanjeevnode.droid_rewrite.data.repository.SettingsRepositoryImpl
import com.sanjeevnode.droid_rewrite.di.AppContainer
import com.sanjeevnode.droid_rewrite.domain.fakes.FakeRewriteRepository
import com.sanjeevnode.droid_rewrite.domain.fakes.FakeStorageResetter
import com.sanjeevnode.droid_rewrite.domain.model.AppSettings
import com.sanjeevnode.droid_rewrite.domain.model.DefaultPersonalities
import com.sanjeevnode.droid_rewrite.domain.model.HistoryEntry
import com.sanjeevnode.droid_rewrite.domain.model.Provider
import com.sanjeevnode.droid_rewrite.domain.model.StorageStatus
import com.sanjeevnode.droid_rewrite.domain.model.ThemeMode
import com.sanjeevnode.droid_rewrite.domain.repository.ApiKeyRepository
import com.sanjeevnode.droid_rewrite.domain.repository.HistoryRepository
import com.sanjeevnode.droid_rewrite.domain.repository.ModelRepository
import com.sanjeevnode.droid_rewrite.domain.repository.PersonalityRepository
import com.sanjeevnode.droid_rewrite.domain.repository.RewriteRepository
import com.sanjeevnode.droid_rewrite.domain.repository.SettingsRepository
import com.sanjeevnode.droid_rewrite.domain.repository.StorageResetter
import com.sanjeevnode.droid_rewrite.presentation.home.HomeEffect
import com.sanjeevnode.droid_rewrite.presentation.home.HomeViewModel
import com.sanjeevnode.droid_rewrite.presentation.main.MainDispatcherRule
import com.sanjeevnode.droid_rewrite.presentation.main.MainUiState
import com.sanjeevnode.droid_rewrite.presentation.main.StorageProblem
import com.sanjeevnode.droid_rewrite.presentation.main.StorageResetState
import com.sanjeevnode.droid_rewrite.presentation.main.MainViewModel
import com.sanjeevnode.droid_rewrite.presentation.onboarding.OnboardingUiState
import com.sanjeevnode.droid_rewrite.presentation.onboarding.OnboardingViewModel
import com.sanjeevnode.droid_rewrite.presentation.personalities.PersonalitiesEffect
import com.sanjeevnode.droid_rewrite.presentation.personalities.PersonalitiesViewModel
import com.sanjeevnode.droid_rewrite.presentation.personalities.PersonalityEditorViewModel
import com.sanjeevnode.droid_rewrite.presentation.rewrite.RewriteRequest
import com.sanjeevnode.droid_rewrite.presentation.rewrite.RewriteSource
import com.sanjeevnode.droid_rewrite.presentation.rewrite.RewriteUiState
import com.sanjeevnode.droid_rewrite.presentation.rewrite.RewriteViewModel
import com.sanjeevnode.droid_rewrite.presentation.settings.SettingsFeedback
import com.sanjeevnode.droid_rewrite.presentation.settings.SettingsViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.File

/**
 * Every screen's ViewModel on the real stores and repositories while the Keystore fails: none crashes, none shows
 * made-up defaults, writes report their failure, and everything loads on its own once the Keystore answers.
 */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class UnavailableStorageTest {
    @get:Rule val tmp = TemporaryFolder()
    @get:Rule val mainDispatcher = MainDispatcherRule()

    private val key = softwareKey()
    private val saved = AppSettings(
        activeProvider = Provider.GEMINI,
        selectedModels = mapOf(Provider.GEMINI to MODEL),
        themeMode = ThemeMode.DARK,
        onboardingCompleted = true,
    )

    /** The app's container on [stores], with no network: the rewrite itself is scripted. */
    private class LockedContainer(stores: EncryptedDataStores, availability: StoreAvailability) : AppContainer() {
        override val storageReset: StateFlow<Boolean> = MutableStateFlow(false)

        override fun acknowledgeStorageReset() = Unit

        override val storageStatus: StateFlow<StorageStatus> = availability.status
        override val storageResetter: StorageResetter = FakeStorageResetter()
        override val settingsRepository: SettingsRepository = SettingsRepositoryImpl(stores.settings)
        override val personalityRepository: PersonalityRepository = PersonalityRepositoryImpl(stores.personalities)
        override val historyRepository: HistoryRepository = HistoryRepositoryImpl(stores.history)
        override val apiKeyRepository: ApiKeyRepository = ApiKeyRepositoryImpl(stores.apiKeys)
        override val modelRepository: ModelRepository = ModelRepositoryImpl(emptyMap(), ModelCacheDataSourceImpl(stores.modelCache))
        override val rewriteRepository: RewriteRepository = FakeRewriteRepository(listOf("Can you send the report?"))
    }

    /**
     * A copy of the store files the screens read, sealed with [key] and so locked while the Keystore fails: [saved]
     * settings, a Gemini key, the personalities, one history entry and a model list. No open store uses the copy.
     */
    private suspend fun TestScope.savedData(): File {
        val directory = tmp.newFolder()
        val stores = testStores(directory, softwareCipher(key))
        stores.settings.updateData { saved }
        stores.apiKeys.updateData { ApiKeys(mapOf(Provider.GEMINI to "gemini-key")) }
        // Not the default list: DataStore writes nothing for a value equal to the one it holds.
        stores.personalities.updateData { DefaultPersonalities.initial.reversed() }
        stores.history.updateData { listOf(HistoryEntry("h1", "draft", "Draft.", "Shorter", "content_cut", Provider.GEMINI, MODEL, 1L)) }
        stores.modelCache.updateData { ModelCache(mapOf(Provider.GEMINI to listOf(MODEL))) }
        return tmp.newFolder().also { copy -> directory.listFiles().orEmpty().forEach { it.copyTo(File(copy, it.name)) } }
    }

    private fun <T> TestScope.record(flow: Flow<T>): List<T> {
        val values = mutableListOf<T>()
        backgroundScope.launch { flow.toList(values) }
        return values
    }

    @Test
    fun noViewModelCrashesOrShowsDefaultsAndEverythingLoadsWhenTheKeystoreAnswers() = runTest {
        val cipher = FlakyCipher(softwareCipher(key), failures = Int.MAX_VALUE)
        val availability = StoreAvailability(backgroundScope)
        val c = LockedContainer(testStores(savedData(), cipher, availability), availability)

        val main = MainViewModel(c.settingsRepository, c.storageStatus, c.storageResetter, c.storageReset, c::acknowledgeStorageReset)
        val home = HomeViewModel(
            c.settingsRepository, c.personalityRepository, c.historyRepository, c.apiKeyRepository, c.modelRepository,
            c.observeActiveSetup, c.refreshModels,
        )
        val personalities = PersonalitiesViewModel(c.personalityRepository, c.settingsRepository, c.deletePersonality)
        val editor = PersonalityEditorViewModel(
            STARTER_ID, c.personalityRepository, c.modelRepository, c.refreshModels, c.rewriteText, SavedStateHandle(),
        )
        val settings = SettingsViewModel(c.settingsRepository, c.apiKeyRepository, c.modelRepository, c.historyRepository, c.testApiKey, c.refreshModels)
        val onboarding = OnboardingViewModel(
            c.settingsRepository, c.testApiKey, c.modelRepository, c.refreshModels, c.apiKeyRepository, c.observeActiveSetup,
            c.inAppReplacement, sampleText = SAMPLE,
        )
        val rewrite = RewriteViewModel(c.rewriteText, c.settingsRepository, c.personalityRepository, c.storageStatus)
        // The screens subscribe to their state.
        listOf(main.uiState, home.uiState, personalities.uiState, settings.state).forEach { record(it) }
        val settingsFeedback = record(settings.feedback)
        val homeEffects = record(home.effects)
        val personalitiesEffects = record(personalities.effects)
        rewrite.start(RewriteRequest(RewriteSource.Selection, "can u send the report", readOnly = false, callerPackage = null))

        settings.setThemeMode(ThemeMode.LIGHT)
        home.clearHistory()
        personalities.activate(STARTER_ID)
        advanceTimeBy(ONE_MINUTE_MILLIS)

        assertEquals(StorageStatus.UNAVAILABLE, c.storageStatus.value)
        assertEquals(LocalStore.entries.toSet() - LocalStore.MODEL_QUIRKS, availability.unavailable.value)
        assertEquals(MainUiState.StorageUnavailable(StorageProblem.KeyStore, reset = StorageResetState.Idle, app = null), main.uiState.value)
        assertTrue(home.uiState.value.loading)
        assertTrue(personalities.uiState.value.loading)
        assertTrue(editor.uiState.value.loading)
        assertFalse(settings.state.value.loaded)
        assertEquals(OnboardingUiState(tryItText = SAMPLE), onboarding.state.value)
        assertEquals(RewriteUiState.StorageUnavailable, rewrite.state.value)
        assertEquals(listOf(SettingsFeedback.SaveFailed), settingsFeedback)
        assertEquals(listOf(HomeEffect.WriteFailed), homeEffects)
        assertEquals(listOf(PersonalitiesEffect.WriteFailed), personalitiesEffects)

        cipher.remainingFailures = 0
        advanceTimeBy(ONE_MINUTE_MILLIS)

        assertEquals(StorageStatus.AVAILABLE, c.storageStatus.value)
        // The saved settings, not defaults: a set-up user lands on Home, not onboarding.
        assertEquals(MainUiState.Ready(ThemeMode.DARK, matchWallpaperColors = false, onboardingCompleted = true), main.uiState.value)
        assertFalse(home.uiState.value.loading)
        // The saved entry, after the one the finished rewrite added.
        assertEquals("h1", home.uiState.value.history.last().id)
        assertFalse(personalities.uiState.value.loading)
        assertFalse(editor.uiState.value.loading)
        assertTrue(settings.state.value.loaded)
        assertEquals("Can you send the report?", (rewrite.state.value as RewriteUiState.Result).text)
    }

    private companion object {
        const val MODEL = "gemini-model-x"
        const val STARTER_ID = "starter-shorter"
        const val SAMPLE = "hey can u send the report"
        const val ONE_MINUTE_MILLIS = 60_000L
    }
}
