package com.sanjeevnode.droid_rewrite.presentation.main

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sanjeevnode.droid_rewrite.presentation.navigation.AppNavHost
import com.sanjeevnode.droid_rewrite.presentation.navigation.NavigationRules
import com.sanjeevnode.droid_rewrite.presentation.theme.RewriteTheme

/**
 * The app's root: the surface colour alone until settings load, then [RewriteTheme] driven by the user's theme
 * and wallpaper-colour settings around the navigation shell. While saved data cannot be opened it shows
 * [StorageUnavailableScreen] instead; once "Reset app data" has deleted everything it calls [onRestart].
 */
@Composable
internal fun MainApp(viewModel: MainViewModel, onRestart: () -> Unit) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val openSettingsRequested by viewModel.openSettingsRequested.collectAsStateWithLifecycle()
    val storageReset by viewModel.storageReset.collectAsStateWithLifecycle()
    val restart by rememberUpdatedState(onRestart)
    when (val current = state) {
        MainUiState.Loading -> RewriteTheme {
            Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surface))
        }
        is MainUiState.StorageUnavailable -> RewriteTheme(themeMode = current.themeMode, matchWallpaperColors = current.matchWallpaperColors) {
            SystemBarsFollowTheme()
            StorageUnavailableScreen(reset = current.reset, onReset = viewModel::resetAppData)
            val done = current.reset == StorageResetState.Done
            LaunchedEffect(done) { if (done) restart() }
        }
        is MainUiState.Ready -> RewriteTheme(themeMode = current.themeMode, matchWallpaperColors = current.matchWallpaperColors) {
            SystemBarsFollowTheme()
            // Decided once: finishing onboarding navigates on from here instead of rebuilding the graph.
            val startDestination = remember { NavigationRules.startDestination(current.onboardingCompleted) }
            AppNavHost(
                startDestination = startDestination,
                openSettingsRequested = openSettingsRequested,
                onOpenSettingsHandled = viewModel::onOpenSettingsHandled,
                storageReset = storageReset,
                onStorageResetShown = viewModel::onStorageResetShown,
            )
        }
    }
}
