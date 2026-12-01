package com.sanjeevnode.droid_rewrite.presentation.main

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlin.coroutines.cancellation.CancellationException

/**
 * Runs a write to the encrypted stores in this ViewModel's scope. If it fails (a full disk, a Keystore error)
 * [onFailure] runs instead of the app crashing. The screens draw what the stores hold, so a failed write leaves
 * nothing stale on screen; [onFailure] only tells the user.
 */
internal fun ViewModel.launchWrite(onFailure: suspend () -> Unit, block: suspend () -> Unit): Job = viewModelScope.launch {
    try {
        block()
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (_: Exception) {
        onFailure()
    }
}
