package com.sanjeevnode.droid_rewrite.presentation.navigation

import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.res.stringResource
import com.sanjeevnode.droid_rewrite.R

/**
 * While [storageReset] is true, explains in [hostState] that saved data was reset (the Keystore key changed)
 * and, once the snackbar is dismissed or times out, calls [onShown] so it is not shown again. If the activity is
 * recreated while it shows, it shows again: it is only acknowledged once the user could read it.
 */
@Composable
internal fun StorageResetNotice(storageReset: Boolean, hostState: SnackbarHostState, onShown: () -> Unit) {
    val message = stringResource(R.string.main_storage_reset)
    val shown by rememberUpdatedState(onShown)
    LaunchedEffect(storageReset, hostState) {
        if (storageReset) {
            hostState.showSnackbar(message, withDismissAction = true, duration = SnackbarDuration.Long)
            shown()
        }
    }
}
