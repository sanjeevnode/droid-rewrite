package com.sanjeevnode.droid_rewrite.presentation.settings

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.sanjeevnode.droid_rewrite.R
import com.sanjeevnode.droid_rewrite.presentation.components.RewriteButton
import com.sanjeevnode.droid_rewrite.presentation.components.RewriteButtonVariant
import com.sanjeevnode.droid_rewrite.presentation.theme.RewriteShapes

/**
 * Asks before a destructive action. The confirm button is the outlined Danger button (never a red fill);
 * Cancel is a text button.
 */
@Composable
fun ConfirmDialog(
    title: String,
    body: String,
    confirmLabel: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { Text(body, style = MaterialTheme.typography.bodyMedium) },
        confirmButton = {
            RewriteButton(
                text = confirmLabel,
                onClick = {
                    onDismiss()
                    onConfirm()
                },
                variant = RewriteButtonVariant.Danger,
            )
        },
        dismissButton = {
            RewriteButton(text = stringResource(R.string.settings_cancel), onClick = onDismiss, variant = RewriteButtonVariant.Text)
        },
        shape = RewriteShapes.lg,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
    )
}
