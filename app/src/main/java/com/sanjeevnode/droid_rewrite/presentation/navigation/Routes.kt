package com.sanjeevnode.droid_rewrite.presentation.navigation

/** Navigation Compose routes (plain strings; no serialization plugin). */
object Routes {
    const val ONBOARDING = "onboarding"
    const val HOME = "home"
    const val PERSONALITIES = "personalities"
    const val SETTINGS = "settings"
    const val ABOUT = "about"
    const val LICENSES = "licenses"

    const val EDITOR_ARG_ID = "id"
    const val EDITOR = "personality/{$EDITOR_ARG_ID}"

    /** The editor for [id], or a new personality when [id] is null. */
    fun editor(id: String?): String = "personality/${id ?: NEW_PERSONALITY}"

    const val NEW_PERSONALITY = "new"

    /** The three bottom-navigation tabs, in order. */
    val tabs = listOf(HOME, PERSONALITIES, SETTINGS)
}

/** Intent extras MainActivity understands (for example, "Open settings" from the rewrite sheet). */
object MainIntentExtras {
    const val OPEN = "com.sanjeevnode.droid_rewrite.extra.OPEN"
    const val OPEN_SETTINGS = "settings"
}
