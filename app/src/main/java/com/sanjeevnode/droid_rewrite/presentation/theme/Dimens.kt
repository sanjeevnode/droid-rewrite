package com.sanjeevnode.droid_rewrite.presentation.theme

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.ui.unit.dp

/** Spacing (8dp grid with a 4dp half step) and sizes from the design tokens. */
object RewriteDimens {
    val space2 = 2.dp
    val space4 = 4.dp
    val space8 = 8.dp
    val space12 = 12.dp
    val space16 = 16.dp
    val space24 = 24.dp
    val space32 = 32.dp
    val space48 = 48.dp

    /** Minimum touch target for every control. */
    val touch = 48.dp
    val icon = 24.dp
    val iconSmall = 18.dp
    val button = 40.dp
    /** Sheet and onboarding actions: the thumb-zone buttons. */
    val buttonLarge = 56.dp
    val chip = 40.dp
    /** Provider seal and personality icon tile in lists. */
    val monogram = 40.dp
    /** Maximum sheet width on tablets and foldables. */
    val sheetMaxWidth = 640.dp
    /** Phone gutter. */
    val gutter = 16.dp
}

object RewriteAlpha {
    const val SCRIM = 0.32f
    const val FADED = 0.5f
    const val DISABLED = 0.38f
    const val HOVER = 0.08f
    const val PRESSED = 0.10f
}

/** Tween durations and easings. Spatial movement uses MotionScheme.expressive() springs instead. */
object RewriteMotion {
    const val SHORT = 150
    const val MEDIUM = 250
    const val LONG = 300
    const val SHIMMER = 1200
    val Standard = CubicBezierEasing(0.2f, 0f, 0f, 1f)
    val EmphasizedDecelerate = CubicBezierEasing(0.05f, 0.7f, 0.1f, 1f)
    val EmphasizedAccelerate = CubicBezierEasing(0.3f, 0f, 0.8f, 0.15f)
}
