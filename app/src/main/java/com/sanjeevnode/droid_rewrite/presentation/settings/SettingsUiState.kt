package com.sanjeevnode.droid_rewrite.presentation.settings

import androidx.compose.runtime.Immutable
import com.sanjeevnode.droid_rewrite.domain.model.AppSettings
import com.sanjeevnode.droid_rewrite.domain.model.Provider
import com.sanjeevnode.droid_rewrite.domain.model.ThemeMode

/** Everything the Settings screen shows. [loaded] is false until the saved settings have been read. */
@Immutable
data class SettingsUiState(
    val loaded: Boolean = false,
    val providers: List<ProviderUiState> = emptyList(),
    val askEachTime: Boolean = false,
    val autoReplace: Boolean = false,
    val historyEnabled: Boolean = true,
    /** True when there is no history to clear ("Clear history" is disabled). */
    val historyEmpty: Boolean = true,
    val timeoutSeconds: Int = AppSettings.DEFAULT_TIMEOUT_SECONDS,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val matchWallpaperColors: Boolean = false,
) {
    /** The timeouts the user can pick, in seconds. */
    val timeoutChoices: List<Int> get() = AppSettings.TIMEOUT_CHOICES
}

/** The tag on a provider card. */
enum class ProviderTag { Active, KeySaved, NoKey }

/**
 * One provider card. [keyDraft] is what the key field holds: the saved key until the user edits it. It is a
 * secret, so [toString] never prints it.
 */
@Immutable
data class ProviderUiState(
    val provider: Provider,
    val active: Boolean,
    val hasKey: Boolean,
    val keyDraft: String,
    /** True when the field holds a key that differs from the saved one (it is saved only once a test passes). */
    val keyUnsaved: Boolean,
    val keyTest: KeyTestState,
    val models: List<String>,
    /** The model the user chose for this provider, or null until they choose one. */
    val selectedModel: String?,
    val modelsLoading: Boolean,
    val modelsError: Failure?,
    val expanded: Boolean,
    /** The cheapest current model in [models], shown as "Suggested". Never selected automatically. */
    val suggestedModel: String? = null,
) {
    /**
     * The card's tags: "Active" for the provider rewrites use, then whether it has a key. The active provider
     * shows "No key" too when it has none, since that is what will stop the next rewrite.
     */
    val tags: List<ProviderTag>
        get() = when {
            active && hasKey -> listOf(ProviderTag.Active)
            active -> listOf(ProviderTag.Active, ProviderTag.NoKey)
            hasKey -> listOf(ProviderTag.KeySaved)
            else -> listOf(ProviderTag.NoKey)
        }

    /** "Test key" works only on a non-blank key and not while a test runs. */
    val canTestKey: Boolean get() = keyDraft.isNotBlank() && keyTest != KeyTestState.Testing

    override fun toString(): String =
        "ProviderUiState(provider=$provider, active=$active, hasKey=$hasKey, keyDraft=<redacted>, keyUnsaved=$keyUnsaved, " +
            "keyTest=$keyTest, models=${models.size}, selectedModel=$selectedModel, suggestedModel=$suggestedModel, modelsLoading=$modelsLoading, " +
            "modelsError=$modelsError, expanded=$expanded)"
}
