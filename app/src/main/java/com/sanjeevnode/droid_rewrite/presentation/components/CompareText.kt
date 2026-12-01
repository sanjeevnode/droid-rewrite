package com.sanjeevnode.droid_rewrite.presentation.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withStyle
import com.sanjeevnode.droid_rewrite.R
import com.sanjeevnode.droid_rewrite.domain.text.DiffKind
import com.sanjeevnode.droid_rewrite.domain.text.DiffSegment
import com.sanjeevnode.droid_rewrite.domain.text.WordDiff
import com.sanjeevnode.droid_rewrite.domain.text.WordDiffResult
import com.sanjeevnode.droid_rewrite.presentation.theme.RewriteColors
import com.sanjeevnode.droid_rewrite.presentation.theme.RewriteDimens
import com.sanjeevnode.droid_rewrite.presentation.theme.RewriteTextStyles
import com.sanjeevnode.droid_rewrite.presentation.theme.RewriteTheme

/**
 * The sheet's Compare view: the original with removed words struck through in `diffRemove`, then the
 * result with added words on a `diffAdd` highlight in `onDiffAdd`. The diff is word-level ([WordDiff]),
 * computed here; use the [WordDiffResult] overload when it is already computed (for example off the main thread).
 */
@Composable
fun CompareText(
    original: String,
    result: String,
    modifier: Modifier = Modifier,
    style: TextStyle = RewriteTextStyles.rewriteText,
    color: Color = Color.Unspecified,
) {
    val diff = remember(original, result) { WordDiff.diff(original, result) }
    CompareText(diff = diff, modifier = modifier, style = style, color = color)
}

/** The Compare view of a precomputed [diff]: removed words struck through, then added words highlighted. */
@Composable
fun CompareText(
    diff: WordDiffResult,
    modifier: Modifier = Modifier,
    style: TextStyle = RewriteTextStyles.rewriteText,
    color: Color = Color.Unspecified,
) {
    val colors = RewriteTheme.colors
    val originalText = remember(diff, colors) { diff.original.toAnnotatedString(colors) }
    val resultText = remember(diff, colors) { diff.result.toAnnotatedString(colors) }
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(RewriteDimens.space8)) {
        CompareLabel(stringResource(R.string.components_original))
        Text(originalText, style = style, color = color)
        CompareLabel(stringResource(R.string.components_result))
        Text(resultText, style = style, color = color)
    }
}

@Composable
private fun CompareLabel(text: String) {
    Text(text, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

/**
 * Styles one side of a diff. Only the words are marked: the whitespace after a changed run stays plain so
 * highlights do not bleed into the gap before the next word.
 */
internal fun List<DiffSegment>.toAnnotatedString(colors: RewriteColors): AnnotatedString = buildAnnotatedString {
    for (segment in this@toAnnotatedString) {
        val style = when (segment.kind) {
            DiffKind.Same -> null
            DiffKind.Removed -> SpanStyle(color = colors.diffRemove, textDecoration = TextDecoration.LineThrough)
            DiffKind.Added -> SpanStyle(color = colors.onDiffAdd, background = colors.diffAdd)
        }
        if (style == null) {
            append(segment.text)
        } else {
            val words = segment.text.trimEnd()
            withStyle(style) { append(words) }
            append(segment.text.substring(words.length))
        }
    }
}

@ThemePreviews
@Composable
private fun CompareTextPreview() = PreviewSurface {
    CompareText(
        original = "hey can u send me the report by tmrw, need it for the meeting thx",
        result = "Hi, can you send me the report by tomorrow? I need it for the meeting. Thanks.",
    )
}
