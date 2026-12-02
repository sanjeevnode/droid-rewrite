package com.sanjeevnode.droid_rewrite.presentation.onboarding

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sanjeevnode.droid_rewrite.di.InAppReplacement
import com.sanjeevnode.droid_rewrite.domain.model.Provider
import com.sanjeevnode.droid_rewrite.domain.model.RewriteError
import com.sanjeevnode.droid_rewrite.domain.repository.ApiKeyRepository
import com.sanjeevnode.droid_rewrite.domain.repository.ModelRepository
import com.sanjeevnode.droid_rewrite.domain.repository.SettingsRepository
import com.sanjeevnode.droid_rewrite.domain.usecase.ObserveActiveSetupUseCase
import com.sanjeevnode.droid_rewrite.domain.usecase.RefreshModelsUseCase
import com.sanjeevnode.droid_rewrite.domain.usecase.TestApiKeyUseCase
import com.sanjeevnode.droid_rewrite.presentation.main.launchWrite
import com.sanjeevnode.droid_rewrite.presentation.settings.Failure
import com.sanjeevnode.droid_rewrite.presentation.settings.KeyTestState
import com.sanjeevnode.droid_rewrite.presentation.settings.runKeyTest
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.coroutines.cancellation.CancellationException

/**
 * First-run onboarding: pick a provider and test its key (a working key is saved and its provider becomes the
 * active one), choose that provider's model (the app suggests one; nothing is chosen for the user), try Rewrite
 * in a practice field, then finish. Skip, Done and Start all mark onboarding as completed. A key and a model are
 * optional here: the user can add them later in Settings.
 */
class OnboardingViewModel(
    private val settings: SettingsRepository,
    private val testApiKey: TestApiKeyUseCase,
    models: ModelRepository,
    private val refreshModelsUseCase: RefreshModelsUseCase,
    apiKeys: ApiKeyRepository,
    observeActiveSetup: ObserveActiveSetupUseCase,
    private val inAppReplacement: StateFlow<InAppReplacement?>,
    sampleText: String,
) : ViewModel() {

    private val mutableState = MutableStateFlow(OnboardingUiState(tryItText = sampleText))
    val state: StateFlow<OnboardingUiState> = mutableState.asStateFlow()

    private val effectChannel = Channel<OnboardingEffect>(Channel.BUFFERED)

    /** Haptics and the signal to leave onboarding. */
    val effects: Flow<OnboardingEffect> = effectChannel.receiveAsFlow()

    /** The number of the last in-app replacement already seen: only a newer one can be the "Try it" rewrite. */
    private var seenReplacement = inAppReplacement.value?.number ?: 0

    private var providerChosen = false
    private var finishing = false
    private val keyTestJobs = mutableMapOf<Provider, Job>()

    init {
        viewModelScope.launch {
            val active = settings.settings.first().activeProvider
            if (!providerChosen) mutableState.update { it.copy(selectedProvider = active) }
        }
        val cachedModels = combine(Provider.entries.map { provider -> models.cachedModels(provider).map { provider to it } }) { it.toMap() }
        viewModelScope.launch {
            combine(settings.settings, cachedModels, apiKeys.configuredProviders, observeActiveSetup()) { current, cached, keys, setup ->
                { state: OnboardingUiState ->
                    state.copy(selectedModels = current.selectedModels, modelsByProvider = cached, savedKeys = keys, setup = setup)
                }
            }.collect { change -> mutableState.update(change) }
        }
    }

    fun selectProvider(provider: Provider) {
        providerChosen = true
        mutableState.update { it.copy(selectedProvider = provider) }
    }

    /**
     * The user typed or pasted into the key field of the selected provider. A test of the previous text still
     * running is stopped, so a key the user has since changed is never saved.
     */
    fun onKeyChange(value: String) {
        keyTestJobs.remove(mutableState.value.selectedProvider)?.cancel()
        mutableState.update { current ->
            current.copy(
                keyDrafts = current.keyDrafts + (current.selectedProvider to value),
                keyTests = current.keyTests + (current.selectedProvider to KeyTestState.Idle),
            )
        }
    }

    /** Pastes [clipboard] (trimmed) into the key field; nothing happens when the clipboard has no text. */
    fun pasteKey(clipboard: String?) {
        val text = clipboard?.trim()?.takeIf { it.isNotEmpty() } ?: return
        onKeyChange(text)
    }

    /** Tests the selected provider's key. On success the key is saved and that provider becomes the active one. */
    fun testKey() {
        val current = mutableState.value
        if (current.keyTest == KeyTestState.Testing) return
        val provider = current.selectedProvider
        val candidate = current.keyDraft
        keyTestJobs.remove(provider)?.cancel()
        setKeyTest(provider, KeyTestState.Testing)
        keyTestJobs[provider] = viewModelScope.launch {
            val result = runKeyTest { testApiKey(provider, candidate) }
            mutableState.update { now ->
                val unchanged = now.keyDrafts[provider].orEmpty() == candidate
                now.copy(keyTests = now.keyTests + (provider to if (unchanged) result else KeyTestState.Idle))
            }
            effectChannel.trySend(if (result is KeyTestState.Valid) OnboardingEffect.KeyAccepted else OnboardingEffect.KeyRejected)
            if (result is KeyTestState.Valid) saveOrSay { settings.update { it.copy(activeProvider = provider) } }
        }
    }

    /** The user picked [model] for the selected provider. Only the user's tap chooses a model. */
    fun selectModel(model: String) {
        val provider = mutableState.value.selectedProvider
        launchWrite(onFailure = ::saveFailed) { settings.update { it.copy(selectedModels = it.selectedModels + (provider to model)) } }
    }

    /** Reloads the selected provider's model list with its saved key. */
    fun refreshModels() {
        val provider = mutableState.value.selectedProvider
        if (provider in mutableState.value.modelsLoading) return
        mutableState.update { it.copy(modelsLoading = it.modelsLoading + provider, modelErrors = it.modelErrors - provider) }
        viewModelScope.launch {
            val failure = try {
                refreshModelsUseCase(provider)
                null
            } catch (error: RewriteError) {
                Failure(error)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                Failure(null)
            }
            mutableState.update { now ->
                now.copy(
                    modelsLoading = now.modelsLoading - provider,
                    modelErrors = if (failure != null) now.modelErrors + (provider to failure) else now.modelErrors - provider,
                )
            }
        }
    }

    /** Selects the provider the "Try it" rewrite needs a key or a model for. */
    fun fixSetup() {
        mutableState.value.tryItBlocker?.let { selectProvider(it.provider) }
    }

    /**
     * The "Try it" field changed. It counts as Rewrite working only when the rewrite sheet has just sent text back
     * into this app and the field now holds it: typing or pasting over a selection never shows the success page.
     */
    fun onTryItTextChange(text: String) {
        val replacement = inAppReplacement.value?.takeIf { it.number > seenReplacement && text.contains(it.text) }
        if (replacement != null) seenReplacement = replacement.number
        var newlySucceeded = false
        mutableState.update { current ->
            newlySucceeded = !current.succeeded && replacement != null && text != current.tryItText
            current.copy(tryItText = text, succeeded = current.succeeded || newlySucceeded)
        }
        if (newlySucceeded) effectChannel.trySend(OnboardingEffect.Succeeded)
    }

    /**
     * Skip, Done and Start: marks onboarding as completed, then emits [OnboardingEffect.Finished] once. If that
     * cannot be saved, onboarding stays, says so, and can be finished again.
     */
    fun finish() {
        if (finishing) return
        finishing = true
        launchWrite(
            onFailure = {
                finishing = false
                saveFailed()
            },
        ) {
            settings.update { it.copy(onboardingCompleted = true) }
            effectChannel.send(OnboardingEffect.Finished)
        }
    }

    /** Runs [write]; if it fails (a full disk, a Keystore error), tells the user instead of crashing. */
    private suspend fun saveOrSay(write: suspend () -> Unit) {
        try {
            write()
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            saveFailed()
        }
    }

    private suspend fun saveFailed() = effectChannel.send(OnboardingEffect.SaveFailed)

    private fun setKeyTest(provider: Provider, test: KeyTestState) =
        mutableState.update { it.copy(keyTests = it.keyTests + (provider to test)) }
}
