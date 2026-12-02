package com.sanjeevnode.droid_rewrite.presentation.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import com.sanjeevnode.droid_rewrite.presentation.theme.RewriteDimens

/**
 * [start] and [end] on one line, [end] at the far end and both centred vertically, when both fit at their
 * natural widths. Otherwise [end] moves to its own line below, still at the end. A weighted Row would instead
 * squeeze [end] (the personality chip, the model id) into a sliver on narrow screens and at large font sizes.
 * [spacing] separates the two on one line; [lineSpacing] separates the lines.
 */
@Composable
internal fun EndWrappingRow(
    start: @Composable () -> Unit,
    end: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    spacing: Dp = RewriteDimens.space16,
    lineSpacing: Dp = RewriteDimens.space4,
) {
    Layout(contents = listOf(start, end), modifier = modifier) { (startMeasurables, endMeasurables), constraints ->
        val loose = Constraints(maxWidth = constraints.maxWidth, maxHeight = constraints.maxHeight)
        val startPlaceables = startMeasurables.map { it.measure(loose) }
        val endPlaceables = endMeasurables.map { it.measure(loose) }
        val startWidth = startPlaceables.maxOfOrNull { it.width } ?: 0
        val startHeight = startPlaceables.maxOfOrNull { it.height } ?: 0
        val endWidth = endPlaceables.maxOfOrNull { it.width } ?: 0
        val endHeight = endPlaceables.maxOfOrNull { it.height } ?: 0
        val gap = if (startWidth == 0 || endWidth == 0) 0 else spacing.roundToPx()
        val oneLineWidth = startWidth + gap + endWidth
        val width = if (constraints.hasBoundedWidth) constraints.maxWidth else oneLineWidth
        val oneLine = oneLineWidth <= width
        val contentHeight = if (oneLine) maxOf(startHeight, endHeight) else startHeight + lineSpacing.roundToPx() + endHeight
        val height = contentHeight.coerceIn(constraints.minHeight, constraints.maxHeight)
        layout(width, height) {
            if (oneLine) {
                startPlaceables.forEach { it.placeRelative(0, (height - it.height) / 2) }
                endPlaceables.forEach { it.placeRelative(width - it.width, (height - it.height) / 2) }
            } else {
                val top = (height - contentHeight) / 2
                startPlaceables.forEach { it.placeRelative(0, top) }
                val endTop = top + startHeight + lineSpacing.roundToPx()
                endPlaceables.forEach { it.placeRelative(width - it.width, endTop) }
            }
        }
    }
}
