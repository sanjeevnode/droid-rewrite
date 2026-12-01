package com.sanjeevnode.droid_rewrite.data.local.datastore

import androidx.datastore.core.DataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.retryWhen

/**
 * A [DataStore] whose [data] waits out a failing Keystore instead of failing.
 *
 * When [delegate] cannot be read because the Keystore fails ([StoreUnavailableException], after the serializer's
 * own retries), [data] neither throws nor emits a made-up default: it reports [store] to [availability], waits until
 * a probe has read it, and reads again. The saved values then appear on their own. A collector that only needs
 * the first value (`first()`) waits the same way; it is cancelled like any other suspension. Every other failure
 * passes through unchanged.
 *
 * [updateData] is [delegate]'s own: while the store cannot be read a write still fails with an IOException, so the
 * caller reports it, and the file is never overwritten.
 */
class RetryingDataStore<T>(
    private val store: LocalStore,
    private val delegate: DataStore<T>,
    private val availability: StoreAvailability,
) : DataStore<T> {

    override val data: Flow<T> = delegate.data.retryWhen { cause, _ ->
        val unavailable = cause.isStoreUnavailable()
        if (unavailable) availability.awaitRecovery(store) { delegate.data.first() }
        unavailable
    }

    override suspend fun updateData(transform: suspend (t: T) -> T): T = delegate.updateData(transform)
}
