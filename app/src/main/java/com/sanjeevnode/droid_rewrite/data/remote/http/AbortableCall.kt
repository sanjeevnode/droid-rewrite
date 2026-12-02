package com.sanjeevnode.droid_rewrite.data.remote.http

import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import java.io.IOException
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Runs the blocking [block] in the current coroutine. If that coroutine is cancelled while [block] is still
 * running, [abort] is called from another thread of the current dispatcher to unblock it (for example by
 * disconnecting the connection that [block] reads from), and the cancellation is rethrown instead of whatever
 * the abort made [block] throw (usually an [IOException], but some connection implementations fail otherwise).
 * When the coroutine is already cancelled, [block] does not run.
 *
 * Call it on a dispatcher with more than one thread, such as Dispatchers.IO.
 */
internal suspend fun <T> abortable(abort: () -> Unit, block: () -> T): T = coroutineScope {
    val settled = AtomicBoolean(false)
    val watcher = launch(start = CoroutineStart.UNDISPATCHED) {
        try {
            awaitCancellation()
        } finally {
            if (settled.compareAndSet(false, true)) abort()
        }
    }
    try {
        ensureActive()
        val result = block()
        // Lost the race to the watcher: the call was aborted because this coroutine is being cancelled.
        if (!settled.compareAndSet(false, true)) ensureActive()
        result
    } catch (e: Exception) {
        ensureActive()
        throw e
    } finally {
        settled.set(true)
        watcher.cancel()
    }
}
