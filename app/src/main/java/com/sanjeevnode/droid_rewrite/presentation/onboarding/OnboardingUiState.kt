package com.sanjeevnode.droid_rewrite.presentation.onboarding

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.Stable
import com.sanjeevnode.droid_rewrite.domain.model.Provider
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
    /** The text in the "Try it" field. */
    val tryItText: String = "",
    /** True once Rewrite replaced text in the "Try it" field: the success page shows. */
    val succeeded: Boolean = false,
) {
    /** The key draft of [selectedProvider]. */
    val keyDraft: String get() = keyDrafts[selectedProvider].orEmpty()

    /** The key test of [selectedProvider]. */
    val keyTest: KeyTestState get() = keyTests[selectedProvider] ?: KeyTestState.Idle

    val canTestKey: Boolean get() = keyDraft.isNotBlank() && keyTest != KeyTestState.Testing

    override fun toString(): String =
        "OnboardingUiState(selectedProvider=$selectedProvider, keyDrafts=<redacted>, keyTests=$keyTests, " +
            "tryItText=${tryItText.length} chars, succeeded=$succeeded)"
}

/** One-off outcomes: haptics and leaving onboarding. */
enum class OnboardingEffect {
    /** A key test passed: CONFIRM haptic. */
    KeyAccepted,

    /** A key test failed: REJECT haptic. */
    KeyRejected,

    /** Rewrite worked in the "Try it" field: CONFIRM haptic. */
    Succeeded,

    /** Onboarding is marked as completed: leave the screen. */
    Finished,
}

/** Everything onboarding can ask for. Every action does nothing by default, which previews and tests use. */
@Stable
interface OnboardingActions {
    fun selectProvider(provider: Provider) = Unit

    fun onKeyChange(value: String) = Unit

    /** Paste was tapped in the key field. */
    fun pasteKey() = Unit

    fun testKey() = Unit

    fun openUrl(url: String) = Unit

    fun onTryItTextChange(text: String) = Unit

    /** Skip, Done and Start: marks onboarding as completed, then leaves. */
    fun finish() = Unit

    companion object {
        /** Ignores everything. */
        val None: OnboardingActions = object : OnboardingActions {}
    }
}
