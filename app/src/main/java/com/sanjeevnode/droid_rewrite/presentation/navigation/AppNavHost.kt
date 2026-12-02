package com.sanjeevnode.droid_rewrite.presentation.navigation

import androidx.compose.animation.AnimatedContentScope
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.dropUnlessResumed
import androidx.navigation.NamedNavArgument
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.sanjeevnode.droid_rewrite.presentation.about.AboutScreen
import com.sanjeevnode.droid_rewrite.presentation.about.LicensesScreen
import com.sanjeevnode.droid_rewrite.presentation.home.HomeScreen
import com.sanjeevnode.droid_rewrite.presentation.onboarding.OnboardingScreen
import com.sanjeevnode.droid_rewrite.presentation.personalities.PersonalitiesScreen
import com.sanjeevnode.droid_rewrite.presentation.personalities.PersonalityEditorScreen
import com.sanjeevnode.droid_rewrite.presentation.settings.SettingsScreen
import com.sanjeevnode.droid_rewrite.presentation.theme.RewriteShapes
import com.sanjeevnode.droid_rewrite.presentation.theme.RewriteTheme

/**
 * The app's navigation shell: a [Scaffold] with the three-tab [RewriteTabBar] (hidden on full-screen
 * destinations), a snackbar host, and the NavHost inside a [SharedTransitionLayout] so a personality card can
 * morph into the editor.
 *
 * [openSettingsRequested] is a pending "open the Settings tab" request (from the rewrite sheet); it is carried
 * out on the Settings tab, or by onboarding's provider step while onboarding shows, and then acknowledged with
 * [onOpenSettingsHandled]. When [storageReset] is true a snackbar explains that saved data was reset, then
 * [onStorageResetShown] is called.
 */
@Composable
fun AppNavHost(
    startDestination: String,
    openSettingsRequested: Boolean,
    onOpenSettingsHandled: () -> Unit,
    storageReset: Boolean,
    onStorageResetShown: () -> Unit,
    modifier: Modifier = Modifier,
    navController: NavHostController = rememberNavController(),
) {
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route
    val showBar = NavigationRules.showsNavigationBar(currentRoute)
    val snackbarHostState = remember { SnackbarHostState() }
    val openSettingsHandled by rememberUpdatedState(onOpenSettingsHandled)
    val pendingOpenSettings = rememberUpdatedState(openSettingsRequested)

    StorageResetNotice(storageReset = storageReset, hostState = snackbarHostState, onShown = onStorageResetShown)
    LaunchedEffect(openSettingsRequested, currentRoute) {
        if (NavigationRules.shouldOpenSettings(openSettingsRequested, currentRoute)) {
            navController.navigateToTab(Routes.SETTINGS)
            openSettingsHandled()
        }
    }

    Scaffold(
        modifier = modifier,
        bottomBar = {
            if (showBar) {
                RewriteTabBar(currentRoute = currentRoute, onSelect = { route -> navController.navigateToTab(route) })
            }
        },
        snackbarHost = {
            SnackbarHost(
                hostState = snackbarHostState,
                // Without the bar the snackbar must clear the system navigation bar itself.
                modifier = if (showBar) Modifier else Modifier.windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom)),
            ) { data -> Snackbar(data, shape = RewriteShapes.sm) }
        },
        containerColor = MaterialTheme.colorScheme.surface,
        // Each screen pads for the status bar itself; the bar (or the screen, without the bar) handles the bottom.
        contentWindowInsets = WindowInsets(0),
    ) { padding ->
        val reducedMotion = RewriteTheme.reducedMotion
        val transitions = remember(reducedMotion) { NavTransitions(reducedMotion) }
        SharedTransitionLayout {
            CompositionLocalProvider(LocalSharedTransitionScope provides this) {
                NavHost(
                    navController = navController,
                    startDestination = startDestination,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(padding)
                        .consumeWindowInsets(padding),
                    enterTransition = transitions.enter,
                    exitTransition = transitions.exit,
                    popEnterTransition = transitions.popEnter,
                    popExitTransition = transitions.popExit,
                ) {
                    appDestinations(
                        navController = navController,
                        pendingOpenSettings = pendingOpenSettings,
                        onOpenSettingsHandled = { openSettingsHandled() },
                    )
                }
            }
        }
    }
}

private fun NavGraphBuilder.appDestinations(
    navController: NavHostController,
    pendingOpenSettings: State<Boolean>,
    onOpenSettingsHandled: () -> Unit,
) {
    destination(Routes.ONBOARDING) {
        OnboardingScreen(
            onFinished = dropUnlessResumed {
                navController.navigate(Routes.HOME) { popUpTo(Routes.ONBOARDING) { inclusive = true } }
            },
            setupRequested = NavigationRules.answersSettingsInOnboarding(pendingOpenSettings.value, Routes.ONBOARDING),
            onSetupRequestHandled = onOpenSettingsHandled,
        )
    }
    destination(Routes.HOME) {
        HomeScreen(
            onOpenPersonalities = { navController.navigateToTab(Routes.PERSONALITIES) },
            onOpenSettings = { navController.navigateToTab(Routes.SETTINGS) },
        )
    }
    destination(Routes.PERSONALITIES) { entry ->
        PersonalitiesScreen(onOpenEditor = { id -> navController.openEditor(from = entry, personalityId = id) })
    }
    destination(
        route = Routes.EDITOR,
        arguments = listOf(navArgument(Routes.EDITOR_ARG_ID) { type = NavType.StringType }),
    ) { entry ->
        PersonalityEditorScreen(
            personalityId = NavigationRules.editorPersonalityId(entry.arguments?.getString(Routes.EDITOR_ARG_ID)),
            onClose = dropUnlessResumed { navController.popBackStack() },
        )
    }
    destination(Routes.SETTINGS) {
        SettingsScreen(onOpenAbout = dropUnlessResumed { navController.navigate(Routes.ABOUT) })
    }
    destination(Routes.ABOUT) {
        AboutScreen(
            onBack = dropUnlessResumed { navController.popBackStack() },
            onOpenLicenses = dropUnlessResumed { navController.navigate(Routes.LICENSES) },
        )
    }
    destination(Routes.LICENSES) {
        LicensesScreen(onBack = dropUnlessResumed { navController.popBackStack() })
    }
}

/** A destination that exposes its animation scope to [editorSharedBounds] through [LocalNavAnimatedVisibilityScope]. */
private fun NavGraphBuilder.destination(
    route: String,
    arguments: List<NamedNavArgument> = emptyList(),
    content: @Composable AnimatedContentScope.(NavBackStackEntry) -> Unit,
) {
    composable(route = route, arguments = arguments) { entry ->
        CompositionLocalProvider(LocalNavAnimatedVisibilityScope provides this) { content(entry) }
    }
}

/**
 * Opens the editor for [personalityId] (null for a new personality) from the destination [from]. Like
 * dropUnlessResumed, for a callback with an argument: a second tap while the editor is already opening, or a tap
 * during [from]'s own transition, is dropped instead of stacking another editor.
 */
fun NavController.openEditor(from: NavBackStackEntry, personalityId: String?) {
    if (from.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) navigate(Routes.editor(personalityId))
}

/**
 * Switches to the tab [route]: pops back to Home (saving the state of what is popped), restores the tab's
 * saved state and never stacks a second copy. Home is the root once onboarding is done.
 */
fun NavController.navigateToTab(route: String) {
    navigate(route) {
        popUpTo(Routes.HOME) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
}
