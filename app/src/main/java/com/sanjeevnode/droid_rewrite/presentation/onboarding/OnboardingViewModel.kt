package com.sanjeevnode.droid_rewrite.presentation.onboarding

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sanjeevnode.droid_rewrite.domain.model.Provider
import com.sanjeevnode.droid_rewrite.domain.repository.SettingsRepository
import com.sanjeevnode.droid_rewrite.domain.usecase.TestApiKeyUseCase
import com.sanjeevnode.droid_rewrite.presentation.settings.KeyTestState
import com.sanjeevnode.droid_rewrite.presentation.settings.runKeyTest
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * First-run onboarding: pick a provider and test its key (a working key is saved and its provider becomes the
 * active one), try Rewrite in a practice field, then finish. Skip, Done and Start all mark onboarding as completed.
 * A key is optional: the user can add it later in Settings.
 */
class OnboardingViewModel(
    private val settings: SettingsRepository,
    private val testApiKey: TestApiKeyUseCase,
    sampleText: String,
) : ViewModel() {

    private val mutableState = MutableStateFlow(OnboardingUiState(tryItText = sampleText))
    val state: StateFlow<OnboardingUiState> = mutableState.asStateFlow()

    private val effectChannel = Channel<OnboardingEffect>(Channel.BUFFERED)

    /** Haptics and the signal to leave onboarding. */
    val effects: Flow<OnboardingEffect> = effectChannel.receiveAsFlow()

    private var providerChosen = false
    private var finishing = false

    init {
        viewModelScope.launch {
            val active = settings.settings.first().activeProvider
            if (!providerChosen) mutableState.update { it.copy(selectedProvider = active) }
        }
    }

    fun selectProvider(provider: Provider) {
        providerChosen = true
        mutableState.update { it.copy(selectedProvider = provider) }
    }

    /** The user typed or pasted into the key field of the selected provider. */
    fun onKeyChange(value: String) = mutableState.update { current ->
        current.copy(
            keyDrafts = current.keyDrafts + (current.selectedProvider to value),
            keyTests = current.keyTests + (current.selectedProvider to KeyTestState.Idle),
        )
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
        setKeyTest(provider, KeyTestState.Testing)
        viewModelScope.launch {
            val result = runKeyTest { testApiKey(provider, candidate) }
            if (result is KeyTestState.Valid) settings.update { it.copy(activeProvider = provider) }
            mutableState.update { now ->
                val unchanged = now.keyDrafts[provider].orEmpty() == candidate
                now.copy(keyTests = now.keyTests + (provider to if (unchanged) result else KeyTestState.Idle))
            }
            effectChannel.trySend(if (result is KeyTestState.Valid) OnboardingEffect.KeyAccepted else OnboardingEffect.KeyRejected)
        }
    }

    /** The "Try it" field changed. When the change looks like Rewrite replaced the selection, the success page shows. */
    fun onTryItTextChange(text: String) {
        var newlySucceeded = false
        mutableState.update { current ->
            newlySucceeded = !current.succeeded && TryItDetector.isRewrite(current.tryItText, text)
            current.copy(tryItText = text, succeeded = current.succeeded || newlySucceeded)
        }
        if (newlySucceeded) effectChannel.trySend(OnboardingEffect.Succeeded)
    }

    /** Skip, Done and Start: marks onboarding as completed, then emits [OnboardingEffect.Finished] once. */
    fun finish() {
        if (finishing) return
        finishing = true
        viewModelScope.launch {
            settings.update { it.copy(onboardingCompleted = true) }
            effectChannel.send(OnboardingEffect.Finished)
        }
    }

    private fun setKeyTest(provider: Provider, test: KeyTestState) =
        mutableState.update { it.copy(keyTests = it.keyTests + (provider to test)) }
}
