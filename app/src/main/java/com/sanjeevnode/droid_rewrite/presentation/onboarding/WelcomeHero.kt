package com.sanjeevnode.droid_rewrite.presentation.onboarding

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.sanjeevnode.droid_rewrite.R
import com.sanjeevnode.droid_rewrite.presentation.theme.RewriteDimens
import com.sanjeevnode.droid_rewrite.presentation.theme.RewriteShapes
import com.sanjeevnode.droid_rewrite.presentation.theme.RewriteTheme

/** One frame of the welcome animation: how far each part is shown, from 0 (hidden) to 1 (fully shown). */
@Immutable
internal data class HeroFrame(val selection: Float, val toolbar: Float, val pressed: Float, val result: Float) {
    companion object {
        /** The still frame shown under reduced motion: the rewritten sentence. */
        val Final = HeroFrame(selection = 0f, toolbar = 0f, pressed = 0f, result = 1f)
    }
}

/**
 * The welcome loop: the sentence is selected, the selection toolbar appears, Rewrite is pressed, the toolbar
 * leaves and the sentence turns into the rewritten one, which stays a moment before the loop starts again.
 */
internal object HeroTimeline {
    const val LOOP_MILLIS = 6_400

    /** The frame at [millis] into the loop (any value; it wraps). */
    fun frameAt(millis: Float): HeroFrame {
        val t = millis.mod(LOOP_MILLIS.toFloat())
        return HeroFrame(
            selection = ramp(t, SELECT_START, SELECT_END) - ramp(t, MORPH_START, MORPH_END),
            toolbar = ramp(t, TOOLBAR_START, TOOLBAR_END) - ramp(t, RELEASE_START, RELEASE_END),
            pressed = ramp(t, PRESS_START, PRESS_END) - ramp(t, RELEASE_START, RELEASE_END),
            result = ramp(t, MORPH_START, MORPH_END) - ramp(t, RESET_START, RESET_END),
        )
    }

    private fun ramp(t: Float, start: Int, end: Int): Float = ((t - start) / (end - start)).coerceIn(0f, 1f)

    private const val SELECT_START = 600
    private const val SELECT_END = 1_000
    private const val TOOLBAR_START = 1_200
    private const val TOOLBAR_END = 1_500
    private const val PRESS_START = 2_100
    private const val PRESS_END = 2_250
    private const val RELEASE_START = 2_700
    private const val RELEASE_END = 2_950
    private const val MORPH_START = 3_000
    private const val MORPH_END = 3_500
    private const val RESET_START = 5_800
    private const val RESET_END = 6_300
}

/**
 * The welcome hero: a seal-coloured panel ([RewriteShapes.lg]) where a sentence is selected, "Cut · Copy · Rewrite"
 * appears, Rewrite is pressed and the sentence turns into its rewrite, in a loop. Under reduced motion it shows
 * the final frame and does not move. TalkBack reads one description of the whole animation.
 */
@Composable
internal fun WelcomeHero(modifier: Modifier = Modifier) {
    val reducedMotion = RewriteTheme.reducedMotion
    val frame = if (reducedMotion) {
        HeroFrame.Final
    } else {
        val transition = rememberInfiniteTransition(label = "welcomeHero")
        val millis by transition.animateFloat(
            initialValue = 0f,
            targetValue = HeroTimeline.LOOP_MILLIS.toFloat(),
            animationSpec = infiniteRepeatable(tween(HeroTimeline.LOOP_MILLIS, easing = LinearEasing)),
            label = "welcomeHeroClock",
        )
        HeroTimeline.frameAt(millis)
    }
    val description = stringResource(R.string.onboarding_demo_description)
    val density = LocalDensity.current
    // The hero is an illustration (TalkBack reads [description] instead), so its text grows only up to 150%:
    // at 200% the mock toolbar would no longer fit on one line. The step's title and body still scale fully.
    val illustrationDensity = Density(density.density, density.fontScale.coerceAtMost(HERO_MAX_FONT_SCALE))
    CompositionLocalProvider(LocalDensity provides illustrationDensity) {
        // A column, not an overlay: the toolbar takes its own height, so it never covers the sentence at any text size.
        Column(
            modifier = modifier
                .fillMaxWidth()
                .heightIn(min = HERO_MIN_HEIGHT)
                .clip(RewriteShapes.lg)
                .background(RewriteTheme.colors.seal)
                .clearAndSetSemantics { contentDescription = description }
                .padding(RewriteDimens.space24),
            verticalArrangement = Arrangement.spacedBy(RewriteDimens.space12, Alignment.CenterVertically),
        ) {
            // The still frame has no toolbar, so leave no empty space for it.
            if (!reducedMotion) DemoToolbar(frame = frame, modifier = Modifier.padding(start = RewriteDimens.space16))
            DemoText(frame)
        }
    }
}

@Composable
private fun DemoText(frame: HeroFrame) {
    val scheme = MaterialTheme.colorScheme
    val before = stringResource(R.string.onboarding_demo_before)
    val selected = stringResource(R.string.onboarding_demo_selected)
    val highlight = RewriteTheme.colors.seal.copy(alpha = SELECTION_ALPHA * frame.selection)
    val original = buildAnnotatedString {
        append(before)
        val start = before.indexOf(selected)
        if (start >= 0 && frame.selection > 0f) addStyle(SpanStyle(background = highlight), start, start + selected.length)
    }
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RewriteShapes.sm)
            .background(scheme.surfaceContainerLowest)
            .padding(RewriteDimens.space16),
    ) {
        Text(
            text = original,
            style = MaterialTheme.typography.bodyLarge,
            color = scheme.onSurface,
            modifier = Modifier.graphicsLayer { alpha = 1f - frame.result },
        )
        Row(
            modifier = Modifier.graphicsLayer { alpha = frame.result },
            horizontalArrangement = Arrangement.spacedBy(RewriteDimens.space8),
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_auto_awesome),
                contentDescription = null,
                tint = scheme.tertiary,
                modifier = Modifier
                    .padding(top = RewriteDimens.space2)
                    .size(RewriteDimens.iconSmall),
            )
            Text(stringResource(R.string.onboarding_demo_after), style = MaterialTheme.typography.bodyLarge, color = scheme.onSurface)
        }
    }
}

/** The text-selection toolbar of the demo. The pointing hand sits outside the clipped bar so it can overlap it. */
@Composable
private fun DemoToolbar(frame: HeroFrame, modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    val shown = frame.toolbar
    Box(
        modifier = modifier.graphicsLayer {
            alpha = shown
            translationY = (1f - shown) * TOOLBAR_RISE.toPx()
        },
    ) {
        Row(
            modifier = Modifier
                .shadow(TOOLBAR_ELEVATION, RewriteShapes.sm)
                .clip(RewriteShapes.sm)
                .background(scheme.surfaceContainerHigh),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ToolbarItem(stringResource(R.string.onboarding_demo_cut), scheme.onSurface)
            ToolbarItem(stringResource(R.string.onboarding_demo_copy), scheme.onSurface)
            Row(
                modifier = Modifier
                    .background(scheme.primaryContainer)
                    .drawWithContent {
                        drawContent()
                        drawRect(scheme.scrim, alpha = PRESSED_ALPHA * frame.pressed)
                    }
                    .padding(horizontal = RewriteDimens.space12, vertical = RewriteDimens.space8),
                horizontalArrangement = Arrangement.spacedBy(RewriteDimens.space4),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_auto_awesome),
                    contentDescription = null,
                    tint = scheme.onPrimaryContainer,
                    modifier = Modifier.size(RewriteDimens.iconSmall),
                )
                Text(stringResource(R.string.process_text_label), style = MaterialTheme.typography.labelLarge, color = scheme.onPrimaryContainer)
            }
        }
        Icon(
            painter = painterResource(R.drawable.ic_touch_app),
            contentDescription = null,
            tint = scheme.onSurface,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .offset(x = RewriteDimens.space4, y = RewriteDimens.space24)
                .graphicsLayer { alpha = frame.pressed }
                .size(HAND_SIZE),
        )
    }
}

@Composable
private fun ToolbarItem(label: String, color: Color) {
    Text(
        text = label,
        style = MaterialTheme.typography.labelLarge,
        color = color,
        modifier = Modifier.padding(horizontal = RewriteDimens.space12, vertical = RewriteDimens.space8),
    )
}

private val HERO_MIN_HEIGHT = 240.dp
private const val HERO_MAX_FONT_SCALE = 1.5f
private val TOOLBAR_RISE = 8.dp
private val TOOLBAR_ELEVATION = 4.dp
private val HAND_SIZE = 32.dp
private const val SELECTION_ALPHA = 0.24f
private const val PRESSED_ALPHA = 0.12f
