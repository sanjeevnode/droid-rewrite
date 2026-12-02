package com.sanjeevnode.droid_rewrite.presentation.settings

import androidx.compose.runtime.Stable
import com.sanjeevnode.droid_rewrite.domain.model.Provider
import com.sanjeevnode.droid_rewrite.domain.model.ThemeMode

/** Everything the Settings screen can ask for. Every action does nothing by default, which previews and tests use. */
@Stable
interface SettingsActions {
    fun toggleExpanded(provider: Provider) = Unit

    fun onKeyChange(provider: Provider, value: String) = Unit

    /** Paste was tapped in the key field of [provider]. */
    fun pasteKey(provider: Provider) = Unit

    fun testKey(provider: Provider) = Unit

    /** Called after the user confirmed. */
    fun removeKey(provider: Provider) = Unit

    fun refreshModels(provider: Provider) = Unit

    fun selectModel(provider: Provider, model: String) = Unit

    fun useProvider(provider: Provider) = Unit

    fun openUrl(url: String) = Unit

    fun setAskEachTime(enabled: Boolean) = Unit

    fun setAutoReplace(enabled: Boolean) = Unit

    fun setHistoryEnabled(enabled: Boolean) = Unit

    fun setTimeout(seconds: Int) = Unit

    /** Called after the user confirmed. */
    fun clearHistory() = Unit

    fun setThemeMode(mode: ThemeMode) = Unit

    fun setMatchWallpaperColors(enabled: Boolean) = Unit

    fun openAbout() = Unit

    companion object {
        /** Ignores everything. */
        val None: SettingsActions = object : SettingsActions {}
    }
}
