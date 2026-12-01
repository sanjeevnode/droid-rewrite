package com.sanjeevnode.droid_rewrite.presentation.components

import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.snap
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import com.sanjeevnode.droid_rewrite.presentation.theme.RewriteTheme

/** Spatial motion (position, size, scale) from the theme's motion scheme; an instant snap under reduced motion. */
@Composable
internal fun <T> spatialSpec(): FiniteAnimationSpec<T> =
    if (RewriteTheme.reducedMotion) snap() else MaterialTheme.motionScheme.fastSpatialSpec()

/** Effects motion (colour, alpha, elevation) from the theme's motion scheme; an instant snap under reduced motion. */
@Composable
internal fun <T> effectsSpec(): FiniteAnimationSpec<T> =
    if (RewriteTheme.reducedMotion) snap() else MaterialTheme.motionScheme.fastEffectsSpec()
