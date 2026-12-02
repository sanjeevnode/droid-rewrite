package com.sanjeevnode.droid_rewrite.presentation.home

import androidx.compose.runtime.Stable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sanjeevnode.droid_rewrite.domain.model.AppSettings
import com.sanjeevnode.droid_rewrite.domain.model.HistoryEntry
import com.sanjeevnode.droid_rewrite.domain.model.Personality
import com.sanjeevnode.droid_rewrite.domain.model.Provider
import com.sanjeevnode.droid_rewrite.domain.model.RewriteError
import com.sanjeevnode.droid_rewrite.domain.repository.ApiKeyRepository
import com.sanjeevnode.droid_rewrite.domain.repository.HistoryRepository
import com.sanjeevnode.droid_rewrite.domain.repository.ModelRepository
import com.sanjeevnode.droid_rewrite.domain.repository.PersonalityRepository
import com.sanjeevnode.droid_rewrite.domain.repository.SettingsRepository
import com.sanjeevnode.droid_rewrite.domain.usecase.ActiveSetup
import com.sanjeevnode.droid_rewrite.domain.usecase.ObserveActiveSetupUseCase
import com.sanjeevnode.droid_rewrite.domain.usecase.RefreshModelsUseCase
import com.sanjeevnode.droid_rewrite.presentation.main.launchWrite
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.coroutines.cancellation.CancellationException

/** What the Home screen can ask for. [HomeViewModel] implements it; previews and tests can use their own. */
@Stable
interface HomeActions {
    fun selectProvider(provider: Provider)
    fun selectModel(provider: Provider, model: String)
    fun refreshModels(provider: Provider)
    fun selectPersonality(id: String)
    fun toggleHistoryEntry(id: String)
    fun copyOriginal(id: String)
    fun copyResult(id: String)
    fun clearHistory()
    fun updatePlayground(text: String)
}

/**
 * Home: the active setup and its pickers, the "Try it" playground and recent rewrites. Provider, model and
 * personality choices are written straight to settings; copies go out as [HomeEffect.Copy].
 */
class HomeViewModel(
    private val settings: SettingsRepository,
    personalities: PersonalityRepository,
    private val history: HistoryRepository,
    apiKeys: ApiKeyRepository,
    models: ModelRepository,
    observeActiveSetup: ObserveActiveSetupUseCase,
    private val refreshModelsUseCase: RefreshModelsUseCase,
) : ViewModel(), HomeActions {

    private data class LocalState(
        val refreshingProviders: Set<Provider> = emptySet(),
        val modelLoadErrors: Map<Provider, ModelLoadError> = emptyMap(),
        val expandedHistoryId: String? = null,
        val playgroundText: String = "",
    )

    private data class Stored(
        val setup: ActiveSetup,
        val settings: AppSettings,
        val personalities: List<Personality>,
        val keys: Set<Provider>,
        val models: Map<Provider, List<String>>,
    )

    private val local = MutableStateFlow(LocalState())
    private val effectChannel = Channel<HomeEffect>(Channel.BUFFERED)

    /** One-off effects (copy to clipboard, a change that could not be saved). */
    val effects: Flow<HomeEffect> = effectChannel.receiveAsFlow()

    private val cachedModels: Flow<Map<Provider, List<String>>> =
        combine(Provider.entries.map { provider -> models.cachedModels(provider).map { provider to it } }) { it.toMap() }

    private val stored: Flow<Stored> = combine(
        observeActiveSetup(),
        settings.settings,
        personalities.personalities,
        apiKeys.configuredProviders,
        cachedModels,
    ) { setup, current, list, keys, cached -> Stored(setup, current, list, keys, cached) }

    val uiState: StateFlow<HomeUiState> = combine(stored, history.entries, local) { data, entries, localState ->
        HomeUiState(
            loading = false,
            setup = data.setup,
            activeProvider = data.settings.activeProvider,
            configuredProviders = data.keys,
            modelsByProvider = data.models,
            selectedModels = data.settings.selectedModels,
            refreshingProviders = localState.refreshingProviders,
            modelLoadErrors = localState.modelLoadErrors,
            personalities = data.personalities,
            activePersonalityId = data.setup.personality.id,
            historyEnabled = data.settings.historyEnabled,
            history = entries,
            expandedHistoryId = localState.expandedHistoryId?.takeIf { id -> entries.any { it.id == id } },
            playgroundText = localState.playgroundText,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), HomeUiState(playgroundText = local.value.playgroundText))

    override fun selectProvider(provider: Provider) {
        write { settings.update { it.copy(activeProvider = provider) } }
    }

    override fun selectModel(provider: Provider, model: String) {
        write { settings.update { it.copy(selectedModels = it.selectedModels + (provider to model)) } }
    }

    /** Reloads [provider]'s model list. One reload per provider at a time; another provider's never waits for it. */
    override fun refreshModels(provider: Provider) {
        if (provider in local.value.refreshingProviders) return
        local.update { it.copy(refreshingProviders = it.refreshingProviders + provider, modelLoadErrors = it.modelLoadErrors - provider) }
        viewModelScope.launch {
            val failure = try {
                refreshModelsUseCase(provider)
                null
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: RewriteError) {
                ModelLoadError(provider, error)
            } catch (_: Exception) {
                ModelLoadError(provider, null)
            }
            local.update { now ->
                now.copy(
                    refreshingProviders = now.refreshingProviders - provider,
                    modelLoadErrors = if (failure != null) now.modelLoadErrors + (provider to failure) else now.modelLoadErrors - provider,
                )
            }
        }
    }

    override fun selectPersonality(id: String) {
        write { settings.update { it.copy(activePersonalityId = id) } }
    }

    override fun toggleHistoryEntry(id: String) {
        local.update { it.copy(expandedHistoryId = if (it.expandedHistoryId == id) null else id) }
    }

    override fun copyOriginal(id: String) = copy(id, isResult = false)

    override fun copyResult(id: String) = copy(id, isResult = true)

    private fun copy(id: String, isResult: Boolean) {
        val entry: HistoryEntry = uiState.value.history.firstOrNull { it.id == id } ?: return
        effectChannel.trySend(HomeEffect.Copy(if (isResult) entry.result else entry.original, isResult))
    }

    override fun clearHistory() {
        local.update { it.copy(expandedHistoryId = null) }
        write { history.clear() }
    }

    override fun updatePlayground(text: String) {
        local.update { it.copy(playgroundText = text) }
    }

    private fun write(block: suspend () -> Unit) = launchWrite(onFailure = { effectChannel.send(HomeEffect.WriteFailed) }, block = block)

    private companion object {
        /** Keep collecting through a configuration change. */
        const val STOP_TIMEOUT_MILLIS = 5_000L
    }
}
