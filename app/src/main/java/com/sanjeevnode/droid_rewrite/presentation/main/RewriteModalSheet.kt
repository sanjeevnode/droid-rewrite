package com.sanjeevnode.droid_rewrite.presentation.main

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetValue
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import com.sanjeevnode.droid_rewrite.presentation.theme.RewriteAlpha
import com.sanjeevnode.droid_rewrite.presentation.theme.RewriteDimens
import com.sanjeevnode.droid_rewrite.presentation.theme.RewriteShapes

/**
 * The in-app bottom sheet (pickers on Home and in the editor): `surfaceContainerLow`, 8dp top corners, a square
 * drag handle, at most 640dp wide, over a 32% scrim. It always opens fully expanded.
 */
@OptIn(ExperimentalMaterial3Api::class) // ModalBottomSheet and its state are still experimental in Material 3.
@Composable
internal fun RewriteModalSheet(
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    ModalBottomSheet(
        onDismissRequest = onDismissRequest,
        modifier = modifier,
        sheetState = rememberBottomSheetState(
            initialValue = SheetValue.Hidden,
            enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded),
        ),
        sheetMaxWidth = RewriteDimens.sheetMaxWidth,
        shape = RewriteShapes.sheet,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        scrimColor = MaterialTheme.colorScheme.scrim.copy(alpha = RewriteAlpha.SCRIM),
        dragHandle = { SquareDragHandle() },
        content = content,
    )
}

/** A flat 32 x 4dp bar with 2dp corners: the square system's drag handle. */
@Composable
private fun SquareDragHandle() {
    Box(Modifier.fillMaxWidth().padding(vertical = RewriteDimens.space12), contentAlignment = Alignment.Center) {
        Box(
            Modifier
                .size(HANDLE_WIDTH, HANDLE_HEIGHT)
                .clip(RewriteShapes.xs)
                .background(MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = HANDLE_ALPHA)),
        )
    }
}

private val HANDLE_WIDTH = 32.dp
private val HANDLE_HEIGHT = 4.dp
private const val HANDLE_ALPHA = 0.4f
