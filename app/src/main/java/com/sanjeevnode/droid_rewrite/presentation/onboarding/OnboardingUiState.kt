package com.sanjeevnode.droid_rewrite.presentation.onboarding

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.Stable
import com.sanjeevnode.droid_rewrite.domain.model.Provider
import com.sanjeevnode.droid_rewrite.domain.text.ModelSuggester
import com.sanjeevnode.droid_rewrite.domain.usecase.ActiveSetup
import com.sanjeevnode.droid_rewrite.presentation.settings.Failure
import com.sanjeevnode.droid_rewrite.presentation.settings.KeyTestState

/**
 * What onboarding shows. Each provider keeps its own key draft and test result, so switching providers does not
 * lose a pasted key. Key drafts are secrets: [toString] never prints them.
 */
@Immutable
data class OnboardingUiState(
    val selectedProvider: Provider = Provider.GEMINI,
    val keyDrafts: Map<Provider, String> = emptyMap(),
    val keyTests: Map<Provider, KeyTestState> = emptyMap(),
    /** The cached model list of each provider (a passing key test loads it). */
    val modelsByProvider: Map<Provider, List<String>> = emptyMap(),
    /** The model the user chose for each provider. The app never chooses one. */
    val selectedModels: Map<Provider, String> = emptyMap(),
    /** The providers whose model list is being reloaded. */
    val modelsLoading: Set<Provider> = emptySet(),
    /** Why a provider's last model-list reload failed. */
    val modelErrors: Map<Provider, Failure> = emptyMap(),
    /** The text in the "Try it" field. */
    val tryItText: String = "",
    /** True once Rewrite replaced text in the "Try it" field: the success page shows. */
    val succeeded: Boolean = false,
    /** The providers that have a saved key (tested now or earlier). */
    val savedKeys: Set<Provider> = emptySet(),
    /** The provider, model and key the "Try it" rewrite will use; null until it is known. */
    val setup: ActiveSetup? = null,
) {
    /** The key draft of [selectedProvider]. */
    val keyDraft: String get() = keyDrafts[selectedProvider].orEmpty()

    /** The key test of [selectedProvider]. */
    val keyTest: KeyTestState get() = keyTests[selectedProvider] ?: KeyTestState.Idle

    val canTestKey: Boolean get() = keyDraft.isNotBlank() && keyTest != KeyTestState.Testing

    /**
     * True once [selectedProvider] has a working key, tested now or saved earlier (onboarding can be left and
     * come back with its key saved): the user picks a model next.
     */
    val showModelPicker: Boolean get() = keyTest is KeyTestState.Valid || selectedProvider in savedKeys

    /** True when [selectedProvider] already has a saved key and the field holds no new one. */
    val showsSavedKey: Boolean get() = selectedProvider in savedKeys && keyDraft.isBlank()

    /** What would make the "Try it" rewrite fail before it starts (no key, no model), or null when nothing would. */
    val tryItBlocker: TryItBlocker? get() {
        val current = setup ?: return null
        return when {
            !current.hasKey -> TryItBlocker.NoKey(current.provider)
            current.model == null -> TryItBlocker.NoModel(current.provider)
            else -> null
        }
    }

    /** The cached models of [selectedProvider]. */
    val models: List<String> get() = modelsByProvider[selectedProvider].orEmpty()

    /** The model the user chose for [selectedProvider], or null until they pick one. */
    val selectedModel: String? get() = selectedModels[selectedProvider]?.takeIf { it.isNotBlank() }

    /** The model the app suggests for [selectedProvider]: only a suggestion, the user picks. */
    val suggestedModel: String? get() = ModelSuggester.suggest(selectedProvider, models)

    override fun toString(): String =
        "OnboardingUiState(selectedProvider=$selectedProvider, keyDrafts=<redacted>, keyTests=$keyTests, " +
            "models=${modelsByProvider.mapValues { it.value.size }}, selectedModels=$selectedModels, " +
            "modelsLoading=$modelsLoading, modelErrors=$modelErrors, tryItText=${tryItText.length} chars, succeeded=$succeeded, " +
            "savedKeys=$savedKeys, tryItBlocker=$tryItBlocker)"
}

/** Why a rewrite in "Try it" would fail before it starts. "Try it" says so and offers the fix on the provider step. */
@Immutable
sealed interface TryItBlocker {
    /** The provider the rewrite would use. */
    val provider: Provider

    /** [provider] has no saved key. */
    data class NoKey(override val provider: Provider) : TryItBlocker

    /** [provider] has a key, but the user has not chosen its model. */
    data class NoModel(override val provider: Provider) : TryItBlocker
}

/** One-off outcomes: haptics, a failed save and leaving onboarding. */
enum class OnboardingEffect {
    /** A key test passed: CONFIRM haptic. */
    KeyAccepted,

    /** A key test failed: REJECT haptic. */
    KeyRejected,

    /** Rewrite worked in the "Try it" field: CONFIRM haptic. */
    Succeeded,

    /** Onboarding is marked as completed: leave the screen. */
    Finished,

    /** A choice could not be saved (a full disk, a Keystore error): REJECT haptic and "Couldn't save". */
    SaveFailed,
}

/** Everything onboarding can ask for. Every action does nothing by default, which previews and tests use. */
@Stable
interface OnboardingActions {
    fun selectProvider(provider: Provider) = Unit

    fun onKeyChange(value: String) = Unit

    /** Paste was tapped in the key field. */
    fun pasteKey() = Unit

    fun testKey() = Unit

    /** The user picked [model] for the selected provider. */
    fun selectModel(model: String) = Unit

    /** Reloads the selected provider's model list. */
    fun refreshModels() = Unit

    fun openUrl(url: String) = Unit

    fun onTryItTextChange(text: String) = Unit

    /**
     * Selects the provider "Try it" needs a key or a model for, so the provider step shows it. Called when the
     * user goes back to fix the setup: from "Try it" itself, or the rewrite sheet's "Open settings".
     */
    fun fixSetup() = Unit

    /** Skip, Done and Start: marks onboarding as completed, then leaves. */
    fun finish() = Unit

    companion object {
        /** Ignores everything. */
        val None: OnboardingActions = object : OnboardingActions {}
    }
}
