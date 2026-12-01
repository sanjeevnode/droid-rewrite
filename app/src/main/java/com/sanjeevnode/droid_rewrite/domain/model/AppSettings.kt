package com.sanjeevnode.droid_rewrite.domain.model

enum class ThemeMode { SYSTEM, LIGHT, DARK }

/** Every user setting except API keys (those live in [com.sanjeevnode.droid_rewrite.domain.repository.ApiKeyRepository]). */
data class AppSettings(
    val activeProvider: Provider = Provider.GEMINI,
    /** The model the user chose per provider. A provider with no entry has no model until the user picks one. */
    val selectedModels: Map<Provider, String> = emptyMap(),
    val activePersonalityId: String = DefaultPersonalities.PLAIN_ENGLISH_ID,
    val askEachTime: Boolean = false,
    val autoReplace: Boolean = false,
    val historyEnabled: Boolean = true,
    val timeoutSeconds: Int = DEFAULT_TIMEOUT_SECONDS,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    /** Material You wallpaper colours (Android 12+). Off by default: brand colours lead. */
    val matchWallpaperColors: Boolean = false,
    val onboardingCompleted: Boolean = false,
) {
    companion object {
        const val DEFAULT_TIMEOUT_SECONDS = 30
        val TIMEOUT_CHOICES = listOf(15, 30, 60, 90)
    }
}
