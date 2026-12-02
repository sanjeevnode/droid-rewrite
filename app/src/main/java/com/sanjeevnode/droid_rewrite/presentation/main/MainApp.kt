package com.sanjeevnode.droid_rewrite.presentation.main

import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sanjeevnode.droid_rewrite.domain.model.ThemeMode
import com.sanjeevnode.droid_rewrite.presentation.navigation.AppNavHost
import com.sanjeevnode.droid_rewrite.presentation.navigation.NavigationRules
import com.sanjeevnode.droid_rewrite.presentation.theme.RewriteTheme

/**
 * The app's root: the surface colour alone until settings load, then [RewriteTheme] driven by the user's theme
 * and wallpaper-colour settings around the navigation shell. While saved data cannot be opened,
 * [StorageUnavailableScreen] covers the navigation; once "Reset app data" has deleted everything it calls
 * [onRestart].
 *
 * The navigation and the notice are drawn from one place, so the notice coming and going never rebuilds the
 * navigation: its back stack, each screen's ViewModel and anything typed but not saved stay as they were.
 */
@Composable
internal fun MainApp(viewModel: MainViewModel, onRestart: () -> Unit) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val openSettingsRequested by viewModel.openSettingsRequested.collectAsStateWithLifecycle()
    val storageReset by viewModel.storageReset.collectAsStateWithLifecycle()
    val restart by rememberUpdatedState(onRestart)
    val current = state
    if (current == MainUiState.Loading) {
        RewriteTheme {
            Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surface))
        }
    } else {
        val notice = current as? MainUiState.StorageUnavailable
        val app = notice?.app ?: current as? MainUiState.Ready
        RewriteTheme(themeMode = app?.themeMode ?: ThemeMode.SYSTEM, matchWallpaperColors = app?.matchWallpaperColors ?: false) {
            SystemBarsFollowTheme()
            Box(Modifier.fillMaxSize()) {
                if (app != null) {
                    // Decided once: finishing onboarding navigates on from here instead of rebuilding the graph.
                    val startDestination = remember { NavigationRules.startDestination(app.onboardingCompleted) }
                    AppNavHost(
                        startDestination = startDestination,
                        // Both wait until the notice has gone, so the user sees them happen.
                        openSettingsRequested = openSettingsRequested && notice == null,
                        onOpenSettingsHandled = viewModel::onOpenSettingsHandled,
                        storageReset = storageReset && notice == null,
                        onStorageResetShown = viewModel::onStorageResetShown,
                        modifier = Modifier.unreachableWhen(notice != null),
                    )
                }
                if (notice != null) {
                    StorageNotice(notice, onReset = viewModel::resetAppData)
                    val done = notice.reset == StorageResetState.Done
                    LaunchedEffect(done) { if (done) restart() }
                }
            }
        }
    }
}

/**
 * [StorageUnavailableScreen] over whatever is drawn under it. It takes every touch, keyboard focus leaves what it
 * covers (closing the keyboard, so nothing is typed into a field the user cannot see), and Back leaves the app as
 * it would from Home, without popping the screens underneath.
 */
@Composable
private fun StorageNotice(notice: MainUiState.StorageUnavailable, onReset: () -> Unit) {
    val focusManager = LocalFocusManager.current
    LaunchedEffect(Unit) { focusManager.clearFocus(force = true) }
    val activity = LocalActivity.current
    BackHandler { activity?.moveTaskToBack(true) }
    StorageUnavailableScreen(problem = notice.problem, reset = notice.reset, onReset = onReset, modifier = Modifier.takeEveryTouch())
}

/**
 * While [covered], what this modifies stays composed but cannot be reached: TalkBack does not see it and keyboard
 * focus does not move into it. Touches are taken by what covers it ([takeEveryTouch]).
 */
private fun Modifier.unreachableWhen(covered: Boolean): Modifier =
    if (covered) clearAndSetSemantics {}.focusProperties { onEnter = { cancelFocusChange() } }.focusGroup() else this

/**
 * Takes every touch inside its bounds. Compose gives a touch to the topmost sibling that handles pointer input, so
 * none reaches what is drawn underneath.
 */
private fun Modifier.takeEveryTouch(): Modifier = pointerInput(Unit) {
    awaitPointerEventScope {
        while (true) awaitPointerEvent()
    }
}
