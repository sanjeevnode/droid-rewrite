package com.sanjeevnode.droid_rewrite.presentation.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.debugInspectorInfo
import androidx.compose.ui.unit.LayoutDirection
import com.sanjeevnode.droid_rewrite.presentation.theme.RewriteAlpha
import com.sanjeevnode.droid_rewrite.presentation.theme.RewriteMotion
import com.sanjeevnode.droid_rewrite.presentation.theme.RewriteTextStyles
import com.sanjeevnode.droid_rewrite.presentation.theme.RewriteTheme

/**
 * The "working on it" sweep: a low-alpha band from gold (`tertiary`) to vermilion (`primary`) that crosses
 * the content every [RewriteMotion.SHIMMER] ms, in reading direction. Draws nothing when [enabled] is false
 * or the user turned on reduced motion.
 */
fun Modifier.shimmer(enabled: Boolean): Modifier {
    if (!enabled) return this
    return composed(
        inspectorInfo = debugInspectorInfo {
            name = "shimmer"
            properties["enabled"] = enabled
        },
    ) {
        if (RewriteTheme.reducedMotion) return@composed Modifier
        val gold = MaterialTheme.colorScheme.tertiary.copy(alpha = SHIMMER_ALPHA)
        val vermilion = MaterialTheme.colorScheme.primary.copy(alpha = SHIMMER_ALPHA)
        val progress by rememberInfiniteTransition(label = "shimmer").animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(tween(RewriteMotion.SHIMMER, easing = LinearEasing)),
            label = "shimmerProgress",
        )
        Modifier.drawWithContent {
            drawContent()
            val band = size.width * BAND_FRACTION
            val travelled = -band + (size.width + band) * progress
            val start = if (layoutDirection == LayoutDirection.Rtl) size.width - travelled else travelled
            val end = if (layoutDirection == LayoutDirection.Rtl) start - band else start + band
            drawRect(
                brush = Brush.linearGradient(
                    colors = listOf(Color.Transparent, gold, vermilion, Color.Transparent),
                    start = Offset(start, 0f),
                    end = Offset(end, size.height),
                ),
            )
        }
    }
}

/** How wide the sweep is, as a share of the content width. */
private const val BAND_FRACTION = 0.6f

/** Low enough that the text under the sweep stays readable. */
private const val SHIMMER_ALPHA = 0.28f

@ThemePreviews
@Composable
private fun ShimmerPreview() = PreviewSurface {
    Text(
        text = "Hi team, I wanted to quickly circle back on the thing we talked about.",
        style = RewriteTextStyles.rewriteText,
        modifier = Modifier
            .fillMaxWidth()
            .alpha(RewriteAlpha.FADED)
            .shimmer(enabled = true),
    )
}
