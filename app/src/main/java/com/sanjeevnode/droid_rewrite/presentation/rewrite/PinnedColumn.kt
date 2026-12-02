package com.sanjeevnode.droid_rewrite.presentation.rewrite

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.Placeable
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp

/**
 * [top], [middle] and [bottom], stacked. [middle] (the text card, which scrolls on its own) gets the height left
 * between the other two, so the header and the actions stay in place while a long text scrolls. When that would
 * leave [middle] less than [middleMinHeight] (large text on a small or landscape screen), [middle] keeps that
 * height and the whole column scrolls instead, so neither the text nor a button is ever cut off.
 */
@Composable
internal fun PinnedColumn(
    top: @Composable () -> Unit,
    middle: @Composable () -> Unit,
    bottom: @Composable () -> Unit,
    middleMinHeight: Dp,
    modifier: Modifier = Modifier,
) {
    BoxWithConstraints(modifier) {
        val viewport = constraints.maxHeight
        Layout(
            contents = listOf(top, middle, bottom),
            modifier = Modifier.verticalScroll(rememberScrollState()),
        ) { (topMeasurables, middleMeasurables, bottomMeasurables), constraints ->
            val loose = Constraints(maxWidth = constraints.maxWidth)
            val topPlaceables = topMeasurables.map { it.measure(loose) }
            val bottomPlaceables = bottomMeasurables.map { it.measure(loose) }
            val fixed = topPlaceables.sumOf { it.height } + bottomPlaceables.sumOf { it.height }
            val middleMax = if (viewport == Constraints.Infinity) {
                Constraints.Infinity
            } else {
                (viewport - fixed).coerceAtLeast(middleMinHeight.roundToPx())
            }
            val middlePlaceables = middleMeasurables.map { it.measure(loose.copy(maxHeight = middleMax)) }
            val placeables: List<Placeable> = topPlaceables + middlePlaceables + bottomPlaceables
            val width = if (constraints.hasBoundedWidth) constraints.maxWidth else placeables.maxOfOrNull { it.width } ?: 0
            layout(width, placeables.sumOf { it.height }) {
                var y = 0
                placeables.forEach { placeable ->
                    placeable.placeRelative(0, y)
                    y += placeable.height
                }
            }
        }
    }
}
