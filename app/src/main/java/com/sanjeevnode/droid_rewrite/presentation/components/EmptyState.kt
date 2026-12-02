package com.sanjeevnode.droid_rewrite.presentation.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.sanjeevnode.droid_rewrite.presentation.theme.RewriteDimens
import com.sanjeevnode.droid_rewrite.presentation.theme.RewriteTheme

/**
 * What a list shows when it has nothing yet: a small drawing (a page of square text lines with a seal-red
 * sparkle), a [title], a [body] that says what to do, and an optional tonal action.
 */
@Composable
fun EmptyState(
    title: String,
    body: String,
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(RewriteDimens.space24),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(RewriteDimens.space8),
    ) {
        EmptyIllustration(Modifier.padding(bottom = RewriteDimens.space8))
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            textAlign = TextAlign.Center,
            modifier = Modifier.semantics { heading() },
        )
        Text(
            text = body,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        if (actionLabel != null && onAction != null) {
            RewriteButton(
                text = actionLabel,
                onClick = onAction,
                variant = RewriteButtonVariant.Tonal,
                modifier = Modifier.padding(top = RewriteDimens.space8),
            )
        }
    }
}

/** A page with four square text lines and a four-point sparkle at its top corner. Decorative. */
@Composable
private fun EmptyIllustration(modifier: Modifier = Modifier) {
    val page = MaterialTheme.colorScheme.surfaceContainerHighest
    val line = MaterialTheme.colorScheme.outlineVariant
    val sparkle = RewriteTheme.colors.seal
    Canvas(modifier.size(ILLUSTRATION_WIDTH, ILLUSTRATION_HEIGHT)) {
        val unit = size.width / UNITS_WIDE
        drawRect(page, topLeft = Offset(8 * unit, 12 * unit), size = Size(64 * unit, 64 * unit))
        LINE_WIDTHS.forEachIndexed { index, width ->
            drawRect(line, topLeft = Offset(16 * unit, (24 + index * 12) * unit), size = Size(width * unit, 6 * unit))
        }
        drawSparkle(center = Offset(78 * unit, 16 * unit), radius = 14 * unit, color = sparkle)
    }
}

/** A four-point star whose sides curve in towards the centre. */
private fun DrawScope.drawSparkle(center: Offset, radius: Float, color: Color) {
    val path = Path().apply {
        moveTo(center.x, center.y - radius)
        quadraticTo(center.x, center.y, center.x + radius, center.y)
        quadraticTo(center.x, center.y, center.x, center.y + radius)
        quadraticTo(center.x, center.y, center.x - radius, center.y)
        quadraticTo(center.x, center.y, center.x, center.y - radius)
        close()
    }
    drawPath(path, color)
}

private val ILLUSTRATION_WIDTH = 96.dp
private val ILLUSTRATION_HEIGHT = 80.dp

/** The drawing is laid out on a 96 x 80 grid scaled to the canvas. */
private const val UNITS_WIDE = 96f
private val LINE_WIDTHS = listOf(48, 40, 48, 28)

@ThemePreviews
@Composable
private fun EmptyStatePreview() = PreviewSurface {
    EmptyState(
        title = "No history yet",
        body = "Select text in any app and tap Rewrite. Your last 20 rewrites show here.",
        actionLabel = "Try it now",
        onAction = {},
    )
}
