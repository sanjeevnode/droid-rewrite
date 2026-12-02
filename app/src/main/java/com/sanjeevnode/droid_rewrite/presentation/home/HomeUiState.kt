package com.sanjeevnode.droid_rewrite.presentation.home

import com.sanjeevnode.droid_rewrite.domain.model.DefaultPersonalities
import com.sanjeevnode.droid_rewrite.domain.model.HistoryEntry
import com.sanjeevnode.droid_rewrite.domain.model.Personality
import com.sanjeevnode.droid_rewrite.domain.model.Provider
import com.sanjeevnode.droid_rewrite.domain.model.RewriteError
import com.sanjeevnode.droid_rewrite.domain.text.ModelSuggester
import com.sanjeevnode.droid_rewrite.domain.usecase.ActiveSetup

/** Everything the Home screen shows. */
data class HomeUiState(
    /** True until settings, personalities, keys and history have all loaded once. */
    val loading: Boolean = true,
    /** The provider, model and personality the next rewrite will use (overrides applied). */
    val setup: ActiveSetup? = null,
    /** The global provider, which the provider sheet edits. */
    val activeProvider: Provider = Provider.GEMINI,
    val configuredProviders: Set<Provider> = emptySet(),
    val modelsByProvider: Map<Provider, List<String>> = emptyMap(),
    val selectedModels: Map<Provider, String> = emptyMap(),
    /** The providers whose model list is being reloaded. */
    val refreshingProviders: Set<Provider> = emptySet(),
    /** Why each provider's last model-list reload failed. */
    val modelLoadErrors: Map<Provider, ModelLoadError> = emptyMap(),
    val personalities: List<Personality> = emptyList(),
    val activePersonalityId: String = DefaultPersonalities.PLAIN_ENGLISH_ID,
    val historyEnabled: Boolean = true,
    /** Newest first. */
    val history: List<HistoryEntry> = emptyList(),
    /** The one history entry shown in full, if any. */
    val expandedHistoryId: String? = null,
    /** The "Try it" text, kept here so it survives leaving the tab. */
    val playgroundText: String = "",
) {
    /** False when no provider has a key: Home then leads with "Add an API key to start". */
    val hasAnyKey: Boolean get() = configuredProviders.isNotEmpty()

    fun hasKey(provider: Provider): Boolean = provider in configuredProviders

    fun modelsFor(provider: Provider): List<String> = modelsByProvider[provider].orEmpty()

    /** The model the user chose for [provider], or null until they pick one. The app never chooses for them. */
    fun chosenModelFor(provider: Provider): String? = selectedModels[provider]?.takeIf { it.isNotBlank() }

    /** The model the app suggests for [provider] from its cached list (only a suggestion), or null without a list. */
    fun suggestedModelFor(provider: Provider): String? = ModelSuggester.suggest(provider, modelsFor(provider))

    /**
     * True when the next rewrite would fail for want of a key: its provider has none, while another provider has
     * one (with no key at all, Home leads with "Add an API key to start" instead).
     */
    val needsKey: Boolean get() = hasAnyKey && setup?.hasKey == false

    /**
     * The provider with a key that Home offers to switch to when [needsKey], or null when switching would not
     * help: the next rewrite's provider is a personality's override, not the global one.
     */
    val keyedAlternative: Provider?
        get() = setup?.takeIf { it.personality.providerOverride == null }
            ?.let { current -> configuredProviders.firstOrNull { it != current.provider } }

    /**
     * True when the next rewrite would fail for want of a model: its provider has a key but no model is chosen.
     * Home then asks the user to choose one, offering the suggestion.
     */
    val needsModel: Boolean get() = setup?.let { it.hasKey && it.model == null } == true

    /** The error to show under [provider]'s model list, if its last reload failed. */
    fun modelErrorFor(provider: Provider): ModelLoadError? = modelLoadErrors[provider]

    /** True while [provider]'s model list is being reloaded. */
    fun isRefreshing(provider: Provider): Boolean = provider in refreshingProviders
}

/** A failed model-list reload for [provider]. [error] is null for an unexpected failure. */
data class ModelLoadError(val provider: Provider, val error: RewriteError?)

/** One-off actions the screen carries out. */
sealed interface HomeEffect {
    /** Copy [text] to the clipboard; [isResult] tells the rewritten text from the original. */
    data class Copy(val text: String, val isResult: Boolean) : HomeEffect

    /** A choice could not be saved (the store failed); the screen still shows what is stored. */
    data object WriteFailed : HomeEffect
}
