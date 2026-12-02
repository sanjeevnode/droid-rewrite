package com.sanjeevnode.droid_rewrite.presentation.navigation

/** The app shell's navigation decisions, kept free of Compose so they can be unit tested. */
object NavigationRules {
    /** Onboarding until it has been completed once, then Home. */
    fun startDestination(onboardingCompleted: Boolean): String = if (onboardingCompleted) Routes.HOME else Routes.ONBOARDING

    /** The bottom bar shows on the three tabs only; onboarding, the editor, About and Licences are full screen. */
    fun showsNavigationBar(route: String?): Boolean = route in Routes.tabs

    /** The index of [route] in [Routes.tabs], or -1 when it is not a tab. */
    fun tabIndex(route: String?): Int = Routes.tabs.indexOf(route)

    /** True when [extra] (the value of [MainIntentExtras.OPEN]) asks for the Settings tab. */
    fun opensSettings(extra: String?): Boolean = extra == MainIntentExtras.OPEN_SETTINGS

    /**
     * A pending "open settings" request opens the Settings tab once navigation has a destination that is not
     * onboarding. During onboarding, [answersSettingsInOnboarding] takes the request instead.
     */
    fun shouldOpenSettings(pending: Boolean, currentRoute: String?): Boolean =
        pending && currentRoute != null && currentRoute != Routes.ONBOARDING

    /**
     * True when a pending "open settings" request arrives while onboarding shows (the rewrite sheet's "Open
     * settings" after a "Try it" without a key or model). Onboarding's own provider step sets the key and the
     * model, so it answers the request: the user fixes the setup without losing their place, and the request ends.
     */
    fun answersSettingsInOnboarding(pending: Boolean, currentRoute: String?): Boolean =
        pending && currentRoute == Routes.ONBOARDING

    /** The personality id carried by the editor route's [argument]; [Routes.NEW_PERSONALITY] (or nothing) means a new one. */
    fun editorPersonalityId(argument: String?): String? = argument?.takeUnless { it.isBlank() || it == Routes.NEW_PERSONALITY }

    /** True when moving from [from] to [to] switches between two bottom-bar tabs. */
    fun isTabSwitch(from: String?, to: String?): Boolean = from in Routes.tabs && to in Routes.tabs

    /** True when either side of a transition is the personality editor, which animates with a shared container. */
    fun involvesEditor(from: String?, to: String?): Boolean = from == Routes.EDITOR || to == Routes.EDITOR
}
