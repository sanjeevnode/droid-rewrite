package com.sanjeevnode.droid_rewrite.data.local.datastore

import com.sanjeevnode.droid_rewrite.domain.model.StorageStatus
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlin.coroutines.cancellation.CancellationException

/**
 * Which stores cannot be read right now because the Keystore fails ([StoreUnavailableException]), and the
 * app-wide [status] that follows from it.
 *
 * A store is marked unavailable by [awaitRecovery] and stays so until a probe has read it. Probes run on [scope]
 * (the stores' own scope), not on the reader's coroutine: a store recovers, and [status] says so, even when every
 * screen that waited for it has gone. Each store has at most one probe at a time; it reads again after each of
 * [retryDelayMillis] (1, 2, 4 and 8 seconds, then every 10 seconds by default), on top of the serializer's own
 * short retries.
 *
 * A probe that fails for any other reason ends too, and marks the store available: the failure is then not the
 * Keystore's, and the readers see it when they read again.
 */
class StoreAvailability(
    private val scope: CoroutineScope,
    private val retryDelayMillis: (attempt: Int) -> Long = ::defaultRetryDelayMillis,
) {
    private val lock = Any()
    private val unavailableStores = MutableStateFlow<Set<LocalStore>>(emptySet())
    private val statusState = MutableStateFlow(StorageStatus.AVAILABLE)
    private val probes = HashMap<LocalStore, Job>()

    /** [StorageStatus.UNAVAILABLE] while at least one store cannot be read. */
    val status: StateFlow<StorageStatus> = statusState.asStateFlow()

    /** The stores that cannot be read right now. */
    val unavailable: StateFlow<Set<LocalStore>> = unavailableStores.asStateFlow()

    /**
     * Marks [store] unavailable, makes sure a probe retries [read] for it, and suspends until a probe has read it.
     * [read] reads the store once and throws when it cannot.
     */
    suspend fun awaitRecovery(store: LocalStore, read: suspend () -> Unit) {
        synchronized(lock) {
            setUnavailable(store, true)
            if (probes[store]?.isActive != true) probes[store] = scope.launch { probe(store, read) }
        }
        unavailableStores.first { store !in it }
    }

    private suspend fun probe(store: LocalStore, read: suspend () -> Unit) {
        var attempt = 0
        do {
            delay(retryDelayMillis(attempt++))
            val stillUnavailable = try {
                read()
                false
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (failure: Exception) {
                failure.isStoreUnavailable()
            }
        } while (stillUnavailable)
        synchronized(lock) {
            probes.remove(store)
            setUnavailable(store, false)
        }
    }

    /** Call with [lock] held. */
    private fun setUnavailable(store: LocalStore, unavailable: Boolean) {
        val stores = if (unavailable) unavailableStores.value + store else unavailableStores.value - store
        unavailableStores.value = stores
        statusState.value = if (stores.isEmpty()) StorageStatus.AVAILABLE else StorageStatus.UNAVAILABLE
    }

    companion object {
        /** The first waits between probes; after them, [MAX_RETRY_DELAY_MILLIS]. */
        val RETRY_DELAYS_MILLIS: List<Long> = listOf(1_000L, 2_000L, 4_000L, 8_000L)

        /** The longest wait between probes. */
        const val MAX_RETRY_DELAY_MILLIS = 10_000L

        /** The wait before probe number [attempt] (from 0): 1, 2, 4, 8 seconds, then 10 seconds. */
        fun defaultRetryDelayMillis(attempt: Int): Long = RETRY_DELAYS_MILLIS.getOrElse(attempt) { MAX_RETRY_DELAY_MILLIS }
    }
}
