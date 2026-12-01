package com.sanjeevnode.droid_rewrite.presentation.home

import com.sanjeevnode.droid_rewrite.domain.model.DefaultPersonalities
import com.sanjeevnode.droid_rewrite.domain.model.HistoryEntry
import com.sanjeevnode.droid_rewrite.domain.model.Provider
import com.sanjeevnode.droid_rewrite.domain.usecase.ActiveSetup

/** Sample Home states for previews. */
internal object HomePreviewData {
    private const val NOW = 1_780_000_000_000L
    private const val MINUTE = 60_000L
    private const val PREVIEW_MODEL = "gemini-3.8-flash"
    private const val SUGGESTED_MODEL = "gemini-3.8-flash-lite"

    val actions: HomeActions = object : HomeActions {
        override fun selectProvider(provider: Provider) = Unit
        override fun selectModel(provider: Provider, model: String) = Unit
        override fun refreshModels(provider: Provider) = Unit
        override fun selectPersonality(id: String) = Unit
        override fun toggleHistoryEntry(id: String) = Unit
        override fun copyOriginal(id: String) = Unit
        override fun copyResult(id: String) = Unit
        override fun clearHistory() = Unit
        override fun updatePlayground(text: String) = Unit
    }

    private val history = listOf(
        HistoryEntry(
            id = "1",
            original = "hey can u send me the report by tmrw, need it for the meeting thx",
            result = "Hi, can you send me the report by tomorrow? I need it for the meeting. Thanks.",
            personalityName = "Professional",
            personalityIcon = "work",
            provider = Provider.GEMINI,
            model = PREVIEW_MODEL,
            timestampMillis = NOW - 5 * MINUTE,
        ),
        HistoryEntry(
            id = "2",
            original = "The meeting has been moved to a later time due to the fact that several people are unable to attend.",
            result = "The meeting is later now. Several people cannot attend.",
            personalityName = DefaultPersonalities.plainEnglish.name,
            personalityIcon = DefaultPersonalities.plainEnglish.icon,
            provider = Provider.ANTHROPIC,
            model = "claude-sonnet-5-5",
            timestampMillis = NOW - 90 * MINUTE,
        ),
    )

    val state = HomeUiState(
        loading = false,
        setup = ActiveSetup(Provider.GEMINI, PREVIEW_MODEL, "Gemini 3.8 Flash", DefaultPersonalities.plainEnglish, hasKey = true),
        activeProvider = Provider.GEMINI,
        configuredProviders = setOf(Provider.GEMINI, Provider.ANTHROPIC),
        modelsByProvider = mapOf(
            Provider.GEMINI to listOf(PREVIEW_MODEL, SUGGESTED_MODEL, "gemini-3.8-pro"),
            Provider.ANTHROPIC to listOf("claude-haiku-5-5", "claude-sonnet-5-5"),
        ),
        selectedModels = mapOf(Provider.GEMINI to PREVIEW_MODEL),
        personalities = DefaultPersonalities.initial,
        history = history,
        expandedHistoryId = "1",
    )

    /** A key but no model chosen yet: Home offers the suggestion. */
    val needsModel = state.copy(
        setup = ActiveSetup(
            provider = Provider.GEMINI,
            model = null,
            modelDisplayName = null,
            personality = DefaultPersonalities.plainEnglish,
            hasKey = true,
            suggestedModel = SUGGESTED_MODEL,
        ),
        selectedModels = emptyMap(),
    )

    /** Gemini is active but has no key, while Anthropic has one: Home offers Anthropic and adding the key. */
    val needsKey = state.copy(
        setup = ActiveSetup(Provider.GEMINI, null, null, DefaultPersonalities.plainEnglish, hasKey = false),
        configuredProviders = setOf(Provider.ANTHROPIC),
        selectedModels = emptyMap(),
    )

    val empty = HomeUiState(
        loading = false,
        setup = ActiveSetup(Provider.GEMINI, null, null, DefaultPersonalities.plainEnglish, hasKey = false),
        personalities = DefaultPersonalities.initial,
    )
}
