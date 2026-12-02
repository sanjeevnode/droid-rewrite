package com.sanjeevnode.droid_rewrite.presentation.components

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.InlineTextContent
import androidx.compose.foundation.text.appendInlineContent
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.Placeholder
import androidx.compose.ui.text.PlaceholderVerticalAlign
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.isSpecified
import com.sanjeevnode.droid_rewrite.presentation.theme.RewriteTextStyles
import com.sanjeevnode.droid_rewrite.presentation.theme.RewriteTheme

/**
 * The gold (`tertiary`) caret shown after the text while a rewrite streams in. It blinks, or stays solid
 * under reduced motion. Its height follows the current text style's line height, so it scales with the font.
 * To put it at the end of a paragraph use [appendStreamingCaret] with [streamingCaretInlineContent].
 */
@Composable
fun StreamingCaret(modifier: Modifier = Modifier) {
    val color = MaterialTheme.colorScheme.tertiary
    val style = LocalTextStyle.current
    val height: Dp = with(LocalDensity.current) {
        when {
            style.lineHeight.isSpecified -> style.lineHeight.toDp()
            style.fontSize.isSpecified -> style.fontSize.toDp()
            else -> DEFAULT_HEIGHT
        }
    }
    val alpha: State<Float>? = if (RewriteTheme.reducedMotion) {
        null
    } else {
        rememberInfiniteTransition(label = "caret").animateFloat(
            initialValue = 1f,
            targetValue = 0f,
            animationSpec = infiniteRepeatable(tween(BLINK_MILLIS), RepeatMode.Reverse),
            label = "caretAlpha",
        )
    }
    Box(
        modifier
            .width(CARET_WIDTH)
            .height(height)
            .drawBehind { drawRect(color, alpha = alpha?.value ?: 1f) },
    )
}

/** Inline-content id for the caret; see [appendStreamingCaret]. */
const val STREAMING_CARET_ID = "rewrite.streamingCaret"

/**
 * Appends the caret placeholder to an annotated string; render it with [streamingCaretInlineContent].
 * Compose needs a non-empty stand-in character for the placeholder: a word joiner is invisible, silent for
 * TalkBack, and keeps the caret on the same line as the last word.
 */
fun AnnotatedString.Builder.appendStreamingCaret() {
    appendInlineContent(STREAMING_CARET_ID, alternateText = CARET_STAND_IN)
}

/** U+2060 WORD JOINER. */
private const val CARET_STAND_IN = "\u2060"

/** Inline content that draws [StreamingCaret] wherever [appendStreamingCaret] placed it. */
@Composable
fun streamingCaretInlineContent(): Map<String, InlineTextContent> = remember {
    mapOf(
        STREAMING_CARET_ID to InlineTextContent(
            Placeholder(width = CARET_PLACEHOLDER_WIDTH, height = 1.em, placeholderVerticalAlign = PlaceholderVerticalAlign.TextCenter),
        ) {
            StreamingCaret(Modifier.fillMaxHeight())
        },
    )
}

private val CARET_WIDTH = 2.dp
private val DEFAULT_HEIGHT = 20.dp
private val CARET_PLACEHOLDER_WIDTH = 0.3.em
private const val BLINK_MILLIS = 500

@ThemePreviews
@Composable
private fun StreamingCaretPreview() = PreviewSurface {
    Text(
        text = buildAnnotatedString {
            append("Hi team, I want to follow up on ")
            appendStreamingCaret()
        },
        inlineContent = streamingCaretInlineContent(),
        style = RewriteTextStyles.rewriteText,
    )
}
