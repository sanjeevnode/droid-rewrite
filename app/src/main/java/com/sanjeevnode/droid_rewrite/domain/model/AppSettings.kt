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
    /**
     * The apps (package names, most recent last) the user has tapped Replace in. Auto-replace applies only in
     * these, so no app can get rewrites of text of its choosing back without the user ever choosing Replace there.
     */
    val autoReplaceApps: Set<String> = emptySet(),
    val historyEnabled: Boolean = true,
    val timeoutSeconds: Int = DEFAULT_TIMEOUT_SECONDS,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    /** Material You wallpaper colours (Android 12+). Off by default: brand colours lead. */
    val matchWallpaperColors: Boolean = false,
    val onboardingCompleted: Boolean = false,
) {
    companion object {
        const val DEFAULT_TIMEOUT_SECONDS = 30

        /** At most this many [autoReplaceApps] are kept; the least recently used drop out first. */
        const val MAX_AUTO_REPLACE_APPS = 50
        val TIMEOUT_CHOICES = listOf(15, 30, 60, 90)
    }
}

/** These settings with [packageName] as the most recently approved auto-replace app. */
fun AppSettings.withAutoReplaceApp(packageName: String): AppSettings =
    copy(autoReplaceApps = (autoReplaceApps - packageName + packageName).toList().takeLast(AppSettings.MAX_AUTO_REPLACE_APPS).toSet())
