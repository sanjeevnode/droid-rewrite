package com.sanjeevnode.droid_rewrite.presentation.components

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.unit.dp

/**
 * A straight progress bar with square ends ([StrokeCap.Butt], no gap, no stop dot). Indeterminate when
 * [progress] is null; otherwise [progress] returns 0..1. `primary` on a `surfaceContainerHighest` track.
 */
@Composable
fun RewriteLinearProgress(
    modifier: Modifier = Modifier,
    progress: (() -> Float)? = null,
) {
    val color = MaterialTheme.colorScheme.primary
    val track = MaterialTheme.colorScheme.surfaceContainerHighest
    if (progress == null) {
        LinearProgressIndicator(
            modifier = modifier,
            color = color,
            trackColor = track,
            strokeCap = StrokeCap.Butt,
            gapSize = 0.dp,
        )
    } else {
        LinearProgressIndicator(
            progress = progress,
            modifier = modifier,
            color = color,
            trackColor = track,
            strokeCap = StrokeCap.Butt,
            gapSize = 0.dp,
            drawStopIndicator = {},
        )
    }
}

@ThemePreviews
@Composable
private fun RewriteLinearProgressPreview() = PreviewSurface {
    RewriteLinearProgress(Modifier.fillMaxWidth())
    RewriteLinearProgress(Modifier.fillMaxWidth(), progress = { 0.6f })
}
