package com.sanjeevnode.droid_rewrite.presentation.rewrite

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
 * Closing animates the sheet away first, then calls [onFinish] with the result to send back (null cancels) or
 * [onOpenSettings]. Any dismissal (swipe down, back, a tap on the scrim) cancels the request.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RewriteSheet(
    viewModel: RewriteViewModel,
    onFinish: (String?) -> Unit,
    onOpenSettings: () -> Unit,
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
    val finish by rememberUpdatedState(onFinish)
    val openSettings by rememberUpdatedState(onOpenSettings)

    LaunchedEffect(viewModel, sheetState) {
        viewModel.effects.collect { effect ->
            when (effect) {
                is RewriteEffect.Finish -> {
                    if (effect.result != null) haptics.confirm()
                    sheetState.hideQuietly()
                    finish(effect.result)
                }
                RewriteEffect.OpenSettings -> {
                    sheetState.hideQuietly()
                    openSettings()
                }
                is RewriteEffect.Copy -> {
                    haptics.confirm()
                    val systemConfirms = context.copyText(effect.text, label = clipLabel)
                    if (!systemConfirms) viewModel.showCopied()
                }
                is RewriteEffect.Share -> context.shareText(effect.text)
                RewriteEffect.Succeeded -> haptics.confirm()
                RewriteEffect.Failed -> haptics.reject()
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

private val DRAG_HANDLE_WIDTH = 32.dp
private val DRAG_HANDLE_HEIGHT = 4.dp
private const val DRAG_HANDLE_ALPHA = 0.4f
