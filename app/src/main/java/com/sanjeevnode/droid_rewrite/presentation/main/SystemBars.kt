package com.sanjeevnode.droid_rewrite.presentation.main

import android.graphics.Color
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.LocalActivity
import androidx.activity.enableEdgeToEdge
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.graphics.toArgb
import com.sanjeevnode.droid_rewrite.presentation.theme.RewriteTheme

/**
 * Keeps the activity edge-to-edge with system-bar icons that match the resolved theme (the user's Light or
 * Dark override, not only the system's). The status bar is transparent; on 3-button navigation the system's
 * scrim (or, on older versions, a translucent `surfaceContainer`) keeps the buttons visible.
 */
@Composable
internal fun SystemBarsFollowTheme() {
    val activity = LocalActivity.current as? ComponentActivity ?: return
    val dark = RewriteTheme.isDark
    val navigationScrim = MaterialTheme.colorScheme.surfaceContainer.copy(alpha = NAVIGATION_SCRIM_ALPHA).toArgb()
    LaunchedEffect(activity, dark, navigationScrim) {
        activity.enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT) { dark },
            navigationBarStyle = SystemBarStyle.auto(navigationScrim, navigationScrim) { dark },
        )
    }
}

private const val NAVIGATION_SCRIM_ALPHA = 0.9f
