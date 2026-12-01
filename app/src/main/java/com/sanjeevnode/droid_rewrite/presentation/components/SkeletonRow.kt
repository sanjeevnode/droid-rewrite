package com.sanjeevnode.droid_rewrite.presentation.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.dp
import com.sanjeevnode.droid_rewrite.presentation.theme.RewriteDimens
import com.sanjeevnode.droid_rewrite.presentation.theme.RewriteShapes

/**
 * A loading placeholder shaped like a list row: an optional 40dp tile and [lines] square text bars with the
 * [shimmer] sweep. Silent for TalkBack unless [contentDescription] is given (give it to one row, not each).
 */
@Composable
fun SkeletonRow(
    modifier: Modifier = Modifier,
    lines: Int = 2,
    showTile: Boolean = true,
    contentDescription: String? = null,
) {
    val fill = MaterialTheme.colorScheme.surfaceContainerHighest
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = RewriteDimens.gutter, vertical = RewriteDimens.space12)
            .clearAndSetSemantics { contentDescription?.let { this.contentDescription = it } },
        horizontalArrangement = Arrangement.spacedBy(RewriteDimens.space16),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (showTile) {
            Box(
                Modifier
                    .size(RewriteDimens.monogram)
                    .clip(RewriteShapes.xs)
                    .background(fill)
                    .shimmer(enabled = true),
            )
        }
        Column(verticalArrangement = Arrangement.spacedBy(RewriteDimens.space8)) {
            repeat(lines) { line ->
                Box(
                    Modifier
                        .fillMaxWidth(if (line == 0) FIRST_LINE_FRACTION else OTHER_LINE_FRACTION)
                        .height(BAR_HEIGHT)
                        .clip(RewriteShapes.xs)
                        .background(fill)
                        .shimmer(enabled = true),
                )
            }
        }
    }
}

private val BAR_HEIGHT = 12.dp
private const val FIRST_LINE_FRACTION = 0.7f
private const val OTHER_LINE_FRACTION = 0.45f

@ThemePreviews
@Composable
private fun SkeletonRowPreview() = PreviewSurface {
    SkeletonRow()
    SkeletonRow(lines = 1, showTile = false)
}
