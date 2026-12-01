package com.sanjeevnode.droid_rewrite.presentation.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sanjeevnode.droid_rewrite.domain.model.AppSettings
import com.sanjeevnode.droid_rewrite.domain.model.Provider
import com.sanjeevnode.droid_rewrite.domain.model.RewriteError
import com.sanjeevnode.droid_rewrite.domain.model.ThemeMode
import com.sanjeevnode.droid_rewrite.domain.repository.ApiKeyRepository
import com.sanjeevnode.droid_rewrite.domain.repository.HistoryRepository
import com.sanjeevnode.droid_rewrite.domain.repository.ModelRepository
import com.sanjeevnode.droid_rewrite.domain.repository.SettingsRepository
import com.sanjeevnode.droid_rewrite.domain.text.ModelSuggester
import com.sanjeevnode.droid_rewrite.domain.usecase.RefreshModelsUseCase
import com.sanjeevnode.droid_rewrite.domain.usecase.TestApiKeyUseCase
import com.sanjeevnode.droid_rewrite.presentation.main.launchWrite
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.coroutines.cancellation.CancellationException

/**
 * Settings: one card per provider (key, key test, model, active provider), rewriting behavior and appearance.
 * Keys are held in memory only while the screen is open and never logged; a key is saved only when its test passes.
 */
class SettingsViewModel(
    private val settings: SettingsRepository,
    private val apiKeys: ApiKeyRepository,
    private val models: ModelRepository,
    private val history: HistoryRepository,
    private val testApiKey: TestApiKeyUseCase,
    private val loadModels: RefreshModelsUseCase,
) : ViewModel() {

    private val keys = MutableStateFlow(Provider.entries.associateWith { KeyLocal() })
    private val modelLoads = MutableStateFlow(Provider.entries.associateWith { ModelLoad() })
    private val expanded = MutableStateFlow(emptySet<Provider>())
    private val feedbackChannel = Channel<SettingsFeedback>(Channel.BUFFERED)
    private val keyTestJobs = mutableMapOf<Provider, Job>()

    /** Key test outcomes and failed saves, for haptics and messages. */
    val feedback: Flow<SettingsFeedback> = feedbackChannel.receiveAsFlow()

    private val cachedModels: Flow<Map<Provider, List<String>>> =
        combine(Provider.entries.map { provider -> models.cachedModels(provider).map { provider to it } }) { it.toMap() }

    private val local: Flow<Local> = combine(keys, modelLoads, expanded, ::Local)

    val state: StateFlow<SettingsUiState> = combine(
        settings.settings,
        apiKeys.configuredProviders,
        cachedModels,
        history.entries.map { it.isEmpty() }.distinctUntilChanged(),
        local,
    ) { current, configured, cached, historyEmpty, ui ->
        SettingsUiState(
            loaded = true,
            providers = Provider.entries.map { provider -> providerState(provider, current, configured, cached[provider].orEmpty(), ui) },
            askEachTime = current.askEachTime,
            autoReplace = current.autoReplace,
            historyEnabled = current.historyEnabled,
            historyEmpty = historyEmpty,
            timeoutSeconds = current.timeoutSeconds,
            themeMode = current.themeMode,
            matchWallpaperColors = current.matchWallpaperColors,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), SettingsUiState())

    init {
        viewModelScope.launch {
            expanded.value = setOf(settings.settings.first().activeProvider)
        }
        viewModelScope.launch {
            Provider.entries.forEach { provider ->
                val saved = apiKeys.getKey(provider)
                updateKey(provider) { if (it.edited) it.copy(saved = saved) else it.copy(saved = saved, draft = saved.orEmpty()) }
            }
        }
    }

    fun toggleExpanded(provider: Provider) = expanded.update { if (provider in it) it - provider else it + provider }

    /**
     * The user typed or pasted into the key field. The saved key is replaced only once the new one passes a test;
     * a test of the previous text still running is stopped, so a key the user has since changed is never saved.
     */
    fun onKeyChange(provider: Provider, value: String) {
        keyTestJobs.remove(provider)?.cancel()
        updateKey(provider) { it.copy(draft = value, edited = true, test = KeyTestState.Idle) }
    }

    /** Pastes [clipboard] (trimmed) into the key field; nothing happens when the clipboard has no text. */
    fun pasteKey(provider: Provider, clipboard: String?) {
        val text = clipboard?.trim()?.takeIf { it.isNotEmpty() } ?: return
        onKeyChange(provider, text)
    }

    /** Tests the key in the field. A working key is saved and its model list loaded. */
    fun testKey(provider: Provider) {
        val current = keys.value.getValue(provider)
        if (current.test == KeyTestState.Testing) return
        val candidate = current.draft
        // Only the newest candidate may be saved: an older test that is somehow still running stops first.
        keyTestJobs.remove(provider)?.cancel()
        updateKey(provider) { it.copy(test = KeyTestState.Testing) }
        keyTestJobs[provider] = viewModelScope.launch {
            val result = runKeyTest { testApiKey(provider, candidate) }
            updateKey(provider) { now ->
                val saved = if (result is KeyTestState.Valid) candidate.trim() else now.saved
                val unchanged = now.draft == candidate
                now.copy(
                    saved = saved,
                    draft = if (unchanged && result is KeyTestState.Valid) candidate.trim() else now.draft,
                    test = if (unchanged) result else KeyTestState.Idle,
                )
            }
            if (result is KeyTestState.Valid) {
                // The new list is cached: clear an old loading error, but leave a refresh that is still running alone.
                modelLoads.update { it + (provider to it.getValue(provider).copy(error = null)) }
                feedbackChannel.trySend(SettingsFeedback.Accepted)
                useIfActiveHasNoKey(provider)
            } else {
                feedbackChannel.trySend(SettingsFeedback.Rejected)
            }
        }
    }

    /**
     * Makes [provider], whose key just passed, the one rewrites use when the active provider has no key: otherwise
     * the next rewrite would fail with "Add your key" right after the user added one.
     */
    private suspend fun useIfActiveHasNoKey(provider: Provider) {
        try {
            val withKeys = apiKeys.configuredProviders.first()
            settings.update { current -> if (current.activeProvider in withKeys) current else current.copy(activeProvider = provider) }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            feedbackChannel.send(SettingsFeedback.SaveFailed)
        }
    }

    /**
     * Deletes the saved key of [provider] and empties its field. A key test still running for it is stopped first,
     * so a key that passes a moment later cannot be saved again after the user removed it.
     */
    fun removeKey(provider: Provider) {
        val runningTest = keyTestJobs.remove(provider)
        write {
            runningTest?.cancelAndJoin()
            apiKeys.setKey(provider, null)
            updateKey(provider) { KeyLocal() }
            modelLoads.update { it + (provider to ModelLoad()) }
        }
    }

    /** Reloads the model list of [provider] with its saved key. Failures show under the model picker. */
    fun refreshModels(provider: Provider) {
        if (modelLoads.value.getValue(provider).loading) return
        modelLoads.update { it + (provider to ModelLoad(loading = true)) }
        viewModelScope.launch {
            val failure = try {
                loadModels(provider)
                null
            } catch (error: RewriteError) {
                Failure(error)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                Failure(null)
            }
            modelLoads.update { it + (provider to ModelLoad(loading = false, error = failure)) }
        }
    }

    fun selectModel(provider: Provider, model: String) = updateSettings {
        it.copy(selectedModels = it.selectedModels + (provider to model))
    }

    /** Makes [provider] the one rewrites use. */
    fun useProvider(provider: Provider) = updateSettings { it.copy(activeProvider = provider) }

    fun setAskEachTime(enabled: Boolean) = updateSettings { it.copy(askEachTime = enabled) }

    fun setAutoReplace(enabled: Boolean) = updateSettings { it.copy(autoReplace = enabled) }

    fun setHistoryEnabled(enabled: Boolean) = updateSettings { it.copy(historyEnabled = enabled) }

    /** Sets the timeout; only [AppSettings.TIMEOUT_CHOICES] are accepted. */
    fun setTimeout(seconds: Int) {
        if (seconds !in AppSettings.TIMEOUT_CHOICES) return
        updateSettings { it.copy(timeoutSeconds = seconds) }
    }

    fun setThemeMode(mode: ThemeMode) = updateSettings { it.copy(themeMode = mode) }

    fun setMatchWallpaperColors(enabled: Boolean) = updateSettings { it.copy(matchWallpaperColors = enabled) }

    fun clearHistory() {
        write { history.clear() }
    }

    private fun updateSettings(transform: (AppSettings) -> AppSettings) {
        write { settings.update(transform) }
    }

    /** Runs a write to the stores; if it fails (a full disk, a Keystore error) the screen says so instead of crashing. */
    private fun write(block: suspend () -> Unit) = launchWrite(onFailure = { feedbackChannel.send(SettingsFeedback.SaveFailed) }, block = block)

    private fun updateKey(provider: Provider, transform: (KeyLocal) -> KeyLocal) =
        keys.update { it + (provider to transform(it.getValue(provider))) }

    private fun providerState(
        provider: Provider,
        current: AppSettings,
        configured: Set<Provider>,
        cached: List<String>,
        ui: Local,
    ): ProviderUiState {
        val key = ui.keys.getValue(provider)
        val load = ui.loads.getValue(provider)
        return ProviderUiState(
            provider = provider,
            active = current.activeProvider == provider,
            hasKey = provider in configured,
            keyDraft = key.draft,
            keyUnsaved = key.draft.isNotBlank() && key.draft.trim() != key.saved,
            keyTest = key.test,
            models = cached,
            // Only the user's own choice: the app suggests a model but never picks one.
            selectedModel = current.selectedModels[provider]?.takeIf { it.isNotBlank() },
            suggestedModel = ModelSuggester.suggest(provider, cached),
            modelsLoading = load.loading,
            modelsError = load.error,
            expanded = provider in ui.expanded,
        )
    }

    /** The key field of one provider. Holds secrets: [toString] never prints them. */
    private data class KeyLocal(
        val saved: String? = null,
        val draft: String = "",
        val edited: Boolean = false,
        val test: KeyTestState = KeyTestState.Idle,
    ) {
        override fun toString(): String = "KeyLocal(saved=${saved != null}, edited=$edited, test=$test)"
    }

    private data class ModelLoad(val loading: Boolean = false, val error: Failure? = null)

    private data class Local(
        val keys: Map<Provider, KeyLocal>,
        val loads: Map<Provider, ModelLoad>,
        val expanded: Set<Provider>,
    )

    private companion object {
        const val STOP_TIMEOUT_MILLIS = 5_000L
    }
}

/** Runs a key test and turns its outcome into a [KeyTestState]. Cancellation is never swallowed. */
internal suspend fun runKeyTest(test: suspend () -> Int): KeyTestState = try {
    KeyTestState.Valid(test())
} catch (error: RewriteError) {
    KeyTestState.Invalid(error)
} catch (cancelled: CancellationException) {
    throw cancelled
} catch (_: Exception) {
    KeyTestState.Invalid(null)
}
