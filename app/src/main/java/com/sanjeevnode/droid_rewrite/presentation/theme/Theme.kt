package com.sanjeevnode.droid_rewrite.presentation.theme

import android.os.Build
import android.provider.Settings
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalContext
import com.sanjeevnode.droid_rewrite.domain.model.ThemeMode

val LocalRewriteColors = staticCompositionLocalOf { RewriteLightExtras }

/** True when the user turned on "Remove animations" (animator duration scale 0). */
val LocalReducedMotion = staticCompositionLocalOf { false }

/** Whether the current theme is dark (after applying the user's theme override). */
val LocalIsDarkTheme = staticCompositionLocalOf { false }

/**
 * Rewrite's theme: brand colours from 日本の伝統色 by default, wallpaper colours when [matchWallpaperColors]
 * is on (Android 12+), square shapes, Manrope headings and the expressive motion scheme.
 */
@Composable
fun RewriteTheme(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    matchWallpaperColors: Boolean = false,
    content: @Composable () -> Unit,
) {
    val dark = when (themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }
    val context = LocalContext.current
    val scheme = when {
        matchWallpaperColors && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S ->
            if (dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        dark -> RewriteDarkScheme
        else -> RewriteLightScheme
    }
    val reducedMotion = remember(context) {
        Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
    }
    CompositionLocalProvider(
        LocalRewriteColors provides if (dark) RewriteDarkExtras else RewriteLightExtras,
        LocalReducedMotion provides reducedMotion,
        LocalIsDarkTheme provides dark,
    ) {
        MaterialExpressiveTheme(
            colorScheme = scheme,
            motionScheme = MotionScheme.expressive(),
            shapes = RewriteShapeScheme,
            typography = RewriteTypography,
            content = content,
        )
    }
}

/** Accessors for the brand roles Material 3 does not have: `RewriteTheme.colors.seal`. */
object RewriteTheme {
    val colors: RewriteColors
        @Composable @ReadOnlyComposable get() = LocalRewriteColors.current
    val reducedMotion: Boolean
        @Composable @ReadOnlyComposable get() = LocalReducedMotion.current
    val isDark: Boolean
        @Composable @ReadOnlyComposable get() = LocalIsDarkTheme.current
}
