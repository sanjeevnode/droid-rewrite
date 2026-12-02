package com.sanjeevnode.droid_rewrite.presentation.main

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import com.sanjeevnode.droid_rewrite.R
import com.sanjeevnode.droid_rewrite.domain.model.ThemeMode
import com.sanjeevnode.droid_rewrite.presentation.components.ErrorPanel
import com.sanjeevnode.droid_rewrite.presentation.components.RewriteButton
import com.sanjeevnode.droid_rewrite.presentation.components.RewriteButtonVariant
import com.sanjeevnode.droid_rewrite.presentation.settings.ConfirmDialog
import com.sanjeevnode.droid_rewrite.presentation.theme.RewriteDimens
import com.sanjeevnode.droid_rewrite.presentation.theme.RewriteTheme

/** Test tags of the storage notice. */
internal object StorageUnavailableTags {
    const val RESET = "main.storage.reset"
}

/**
 * The full screen shown over the app while saved data cannot be opened: what happened ([problem]), that nothing was
 * deleted, and "Reset app data" as the last resort. The reset asks first; [onReset] runs once the user confirms.
 */
@Composable
internal fun StorageUnavailableScreen(
    problem: StorageProblem,
    reset: StorageResetState,
    onReset: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var confirming by rememberSaveable { mutableStateOf(false) }
    StorageUnavailableContent(problem = problem, reset = reset, onResetClick = { confirming = true }, modifier = modifier)
    if (confirming) {
        ConfirmDialog(
            title = stringResource(R.string.main_storage_reset_confirm_title),
            body = stringResource(R.string.main_storage_reset_confirm_body),
            confirmLabel = stringResource(R.string.main_storage_reset_confirm),
            onConfirm = onReset,
            onDismiss = { confirming = false },
        )
    }
}

/**
 * The notice itself, without the confirmation: an [ErrorPanel] that names the key store only when it is the
 * [problem], and the Danger "Reset app data" button, centred on the surface and scrolling at large font sizes.
 * While the reset runs the button says so and is disabled; a failed reset adds a line under it.
 */
@Composable
internal fun StorageUnavailableContent(
    problem: StorageProblem,
    reset: StorageResetState,
    onResetClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val busy = reset == StorageResetState.Resetting || reset == StorageResetState.Done
    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surface),
    ) {
        val viewportHeight = if (constraints.hasBoundedHeight) maxHeight else null
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                // At least as tall as the screen, so short content sits in the middle and long content scrolls.
                .then(if (viewportHeight != null) Modifier.heightIn(min = viewportHeight) else Modifier)
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = RewriteDimens.space24, vertical = RewriteDimens.space32),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Column(
                modifier = Modifier.widthIn(max = RewriteDimens.sheetMaxWidth).fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(RewriteDimens.space24),
            ) {
                ErrorPanel(
                    title = stringResource(R.string.main_storage_unavailable_title),
                    message = stringResource(
                        when (problem) {
                            StorageProblem.KeyStore -> R.string.main_storage_unavailable_body
                            StorageProblem.ReadFailed -> R.string.main_storage_read_failed_body
                        },
                    ),
                )
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    RewriteButton(
                        text = stringResource(if (busy) R.string.main_storage_resetting else R.string.main_storage_reset_action),
                        onClick = onResetClick,
                        variant = RewriteButtonVariant.Danger,
                        leadingIcon = R.drawable.ic_delete,
                        enabled = !busy,
                        modifier = Modifier.testTag(StorageUnavailableTags.RESET),
                    )
                }
                if (reset == StorageResetState.Failed) ResetFailedNote()
            }
        }
    }
}

/** A failed reset, in words and with the error icon. Announced when it appears. */
@Composable
private fun ResetFailedNote() {
    Row(
        modifier = Modifier.semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite },
        horizontalArrangement = Arrangement.spacedBy(RewriteDimens.space8),
    ) {
        Icon(
            painter = painterResource(R.drawable.ic_error),
            contentDescription = null,
            tint = MaterialTheme.colorScheme.error,
            modifier = Modifier.size(RewriteDimens.iconSmall),
        )
        Text(
            text = stringResource(R.string.main_storage_reset_failed),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.error,
        )
    }
}

@Preview(name = "Storage unavailable, light", showBackground = true, widthDp = 360, heightDp = 640)
@Composable
private fun StorageUnavailableLightPreview() = RewriteTheme(themeMode = ThemeMode.LIGHT) {
    StorageUnavailableContent(problem = StorageProblem.KeyStore, reset = StorageResetState.Idle, onResetClick = {})
}

@Preview(name = "Storage unavailable, dark", showBackground = true, widthDp = 360, heightDp = 640)
@Composable
private fun StorageUnavailableDarkPreview() = RewriteTheme(themeMode = ThemeMode.DARK) {
    StorageUnavailableContent(problem = StorageProblem.KeyStore, reset = StorageResetState.Idle, onResetClick = {})
}

@Preview(name = "Settings unreadable, light", showBackground = true, widthDp = 360, heightDp = 640)
@Composable
private fun ReadFailedLightPreview() = RewriteTheme(themeMode = ThemeMode.LIGHT) {
    StorageUnavailableContent(problem = StorageProblem.ReadFailed, reset = StorageResetState.Idle, onResetClick = {})
}

@Preview(name = "Settings unreadable, dark", showBackground = true, widthDp = 360, heightDp = 640)
@Composable
private fun ReadFailedDarkPreview() = RewriteTheme(themeMode = ThemeMode.DARK) {
    StorageUnavailableContent(problem = StorageProblem.ReadFailed, reset = StorageResetState.Idle, onResetClick = {})
}

@Preview(name = "Reset failed, dark", showBackground = true, widthDp = 360, heightDp = 640)
@Composable
private fun ResetFailedDarkPreview() = RewriteTheme(themeMode = ThemeMode.DARK) {
    StorageUnavailableContent(problem = StorageProblem.KeyStore, reset = StorageResetState.Failed, onResetClick = {})
}

@Preview(name = "Storage unavailable, 200% text", showBackground = true, widthDp = 360, heightDp = 1200, fontScale = 2f)
@Composable
private fun StorageUnavailableLargeTextPreview() = RewriteTheme(themeMode = ThemeMode.LIGHT) {
    StorageUnavailableContent(problem = StorageProblem.KeyStore, reset = StorageResetState.Resetting, onResetClick = {})
}
