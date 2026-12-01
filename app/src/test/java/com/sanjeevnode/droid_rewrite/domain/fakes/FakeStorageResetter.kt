package com.sanjeevnode.droid_rewrite.domain.fakes

import com.sanjeevnode.droid_rewrite.domain.repository.StorageResetter
import kotlinx.coroutines.CompletableDeferred

/** Counts resets. With [failure] set, a reset throws it; with [gate] set, a reset waits for it first. */
class FakeStorageResetter : StorageResetter {
    var resets = 0
        private set
    var failure: Exception? = null
    var gate: CompletableDeferred<Unit>? = null

    override suspend fun resetAll() {
        gate?.await()
        failure?.let { throw it }
        resets++
    }
}
