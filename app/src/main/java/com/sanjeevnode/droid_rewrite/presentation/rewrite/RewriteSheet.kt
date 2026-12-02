package com.sanjeevnode.droid_rewrite.presentation.rewrite

import android.os.SystemClock
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetState
import androidx.compose.material3.SheetValue
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sanjeevnode.droid_rewrite.R
import com.sanjeevnode.droid_rewrite.presentation.common.copyText
import com.sanjeevnode.droid_rewrite.presentation.common.shareText
import com.sanjeevnode.droid_rewrite.presentation.components.rememberHaptics
import com.sanjeevnode.droid_rewrite.presentation.theme.RewriteAlpha
import com.sanjeevnode.droid_rewrite.presentation.theme.RewriteDimens
import com.sanjeevnode.droid_rewrite.presentation.theme.RewriteShapes
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlin.coroutines.cancellation.CancellationException

/**
 * The rewrite sheet: a Material 3 modal bottom sheet over the still-visible source app, with the content for the
 * [viewModel]'s state. It handles the ViewModel's effects: copy and share through the system, haptics, and closing.
 * Closing animates the sheet away first, then calls [onClose] with how to close: finish with the result to send
 * back (null cancels), or open the settings. Any dismissal (swipe down, back, a tap on the scrim) cancels the request.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RewriteSheet(
    viewModel: RewriteViewModel,
    onClose: (RewriteEffect.Close) -> Unit,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    // No partially expanded stop: the sheet opens at its content's full height.
    val sheetState = rememberBottomSheetState(
        initialValue = SheetValue.Hidden,
        enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded),
    )
    val context = LocalContext.current
    val haptics = rememberHaptics()
    val clipLabel = stringResource(R.string.process_text_label)
    val close by rememberUpdatedState(onClose)
    val lifecycle = LocalLifecycleOwner.current.lifecycle

    LaunchedEffect(viewModel, sheetState) {
        // A rewrite can finish while the user is in another app: no buzz there.
        fun visible() = lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)
        var lastShareAt: Long? = null
        viewModel.effects.collect { effect ->
            when (effect) {
                is RewriteEffect.Close -> {
                    if (effect is RewriteEffect.Finish && effect.result != null && visible()) haptics.confirm()
                    sheetState.hideQuietly()
                    close(effect)
                }
                is RewriteEffect.Copy -> {
                    haptics.confirm()
                    val systemConfirms = context.copyText(effect.text, label = clipLabel)
                    if (!systemConfirms) viewModel.showCopied()
                }
                is RewriteEffect.Share -> {
                    // A double tap would otherwise stack two share sheets.
                    val now = SystemClock.uptimeMillis()
                    if (lastShareAt.let { it == null || now - it >= SHARE_GUARD_MILLIS }) {
                        lastShareAt = now
                        context.shareText(effect.text)
                    }
                }
                RewriteEffect.Succeeded -> if (visible()) haptics.confirm()
                RewriteEffect.Failed -> if (visible()) haptics.reject()
            }
        }
    }

    if (state == RewriteUiState.Waiting) return
    val scheme = MaterialTheme.colorScheme
    ModalBottomSheet(
        onDismissRequest = viewModel::dismiss,
        sheetState = sheetState,
        sheetMaxWidth = RewriteDimens.sheetMaxWidth,
        shape = RewriteShapes.sheet,
        containerColor = scheme.surfaceContainerLow,
        contentColor = scheme.onSurface,
        scrimColor = scheme.scrim.copy(alpha = RewriteAlpha.SCRIM),
        dragHandle = {
            BottomSheetDefaults.DragHandle(
                width = DRAG_HANDLE_WIDTH,
                height = DRAG_HANDLE_HEIGHT,
                shape = RectangleShape,
                color = scheme.onSurfaceVariant.copy(alpha = DRAG_HANDLE_ALPHA),
            )
        },
        // The bottom inset keeps the actions clear of the gesture bar; the top one keeps a tall sheet below the status bar.
        contentWindowInsets = { WindowInsets.safeDrawing },
    ) {
        RewriteSheetContent(state = state, events = viewModel)
    }
}

/** Hides the sheet. A drag that interrupts the animation does not stop the caller from closing. */
@OptIn(ExperimentalMaterial3Api::class)
private suspend fun SheetState.hideQuietly() {
    try {
        hide()
    } catch (_: CancellationException) {
        currentCoroutineContext().ensureActive()
    }
}

/** How long a second Share is ignored after the first. */
private const val SHARE_GUARD_MILLIS = 1_000L

private val DRAG_HANDLE_WIDTH = 32.dp
private val DRAG_HANDLE_HEIGHT = 4.dp
private const val DRAG_HANDLE_ALPHA = 0.4f
