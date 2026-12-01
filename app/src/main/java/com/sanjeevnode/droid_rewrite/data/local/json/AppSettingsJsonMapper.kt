package com.sanjeevnode.droid_rewrite.data.local.json

import com.sanjeevnode.droid_rewrite.data.local.datastore.JsonMapper
import com.sanjeevnode.droid_rewrite.domain.model.AppSettings
import com.sanjeevnode.droid_rewrite.domain.model.Provider
import com.sanjeevnode.droid_rewrite.domain.model.ThemeMode
import org.json.JSONObject

/** Stores [AppSettings] as one JSON object. Field names are fixed here so renaming a Kotlin property never loses data. */
object AppSettingsJsonMapper : JsonMapper<AppSettings> {
    private const val ACTIVE_PROVIDER = "activeProvider"
    private const val SELECTED_MODELS = "selectedModels"
    private const val ACTIVE_PERSONALITY_ID = "activePersonalityId"
    private const val ASK_EACH_TIME = "askEachTime"
    private const val AUTO_REPLACE = "autoReplace"
    private const val AUTO_REPLACE_APPS = "autoReplaceApps"
    private const val HISTORY_ENABLED = "historyEnabled"
    private const val TIMEOUT_SECONDS = "timeoutSeconds"
    private const val THEME_MODE = "themeMode"
    private const val MATCH_WALLPAPER_COLORS = "matchWallpaperColors"
    private const val ONBOARDING_COMPLETED = "onboardingCompleted"

    override fun toJson(value: AppSettings): JSONObject = JSONObject()
        .put(ACTIVE_PROVIDER, value.activeProvider.name)
        .put(SELECTED_MODELS, JSONObject().also { models -> value.selectedModels.forEach { (p, m) -> models.put(p.name, m) } })
        .put(ACTIVE_PERSONALITY_ID, value.activePersonalityId)
        .put(ASK_EACH_TIME, value.askEachTime)
        .put(AUTO_REPLACE, value.autoReplace)
        .put(AUTO_REPLACE_APPS, value.autoReplaceApps.toJsonArray())
        .put(HISTORY_ENABLED, value.historyEnabled)
        .put(TIMEOUT_SECONDS, value.timeoutSeconds)
        .put(THEME_MODE, value.themeMode.name)
        .put(MATCH_WALLPAPER_COLORS, value.matchWallpaperColors)
        .put(ONBOARDING_COMPLETED, value.onboardingCompleted)

    override fun fromJson(json: JSONObject): AppSettings {
        val defaults = AppSettings()
        return AppSettings(
            activeProvider = enumOrNull<Provider>(json.stringOrNull(ACTIVE_PROVIDER)) ?: defaults.activeProvider,
            selectedModels = json.objectOrNull(SELECTED_MODELS)?.let(::selectedModels) ?: defaults.selectedModels,
            activePersonalityId = json.stringOrNull(ACTIVE_PERSONALITY_ID)?.takeIf { it.isNotBlank() }
                ?: defaults.activePersonalityId,
            askEachTime = json.boolean(ASK_EACH_TIME, defaults.askEachTime),
            autoReplace = json.boolean(AUTO_REPLACE, defaults.autoReplace),
            autoReplaceApps = json.arrayOrNull(AUTO_REPLACE_APPS)?.strings()?.filter { it.isNotBlank() }?.toSet()
                ?: defaults.autoReplaceApps,
            historyEnabled = json.boolean(HISTORY_ENABLED, defaults.historyEnabled),
            timeoutSeconds = json.int(TIMEOUT_SECONDS, defaults.timeoutSeconds).takeIf { it > 0 } ?: defaults.timeoutSeconds,
            themeMode = enumOrNull<ThemeMode>(json.stringOrNull(THEME_MODE)) ?: defaults.themeMode,
            matchWallpaperColors = json.boolean(MATCH_WALLPAPER_COLORS, defaults.matchWallpaperColors),
            onboardingCompleted = json.boolean(ONBOARDING_COMPLETED, defaults.onboardingCompleted),
        )
    }

    /** Unknown providers and blank or mistyped model ids are dropped. */
    private fun selectedModels(json: JSONObject): Map<Provider, String> = buildMap {
        for (key in json.keyList()) {
            val provider = enumOrNull<Provider>(key) ?: continue
            val model = json.stringOrNull(key)?.takeIf { it.isNotBlank() } ?: continue
            put(provider, model)
        }
    }
}
