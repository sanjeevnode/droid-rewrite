package com.sanjeevnode.droid_rewrite.data.local.datastore

import androidx.datastore.core.CorruptionException
import com.sanjeevnode.droid_rewrite.domain.model.StorageStatus
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException
import java.security.ProviderException

@OptIn(ExperimentalCoroutinesApi::class)
class StoreAvailabilityTest {
    private val keystoreDown = IOException("Inoperable file", StoreUnavailableException("Keystore failed", ProviderException()))

    @Test
    fun probesBackOffToEveryTenSeconds() {
        assertEquals(
            listOf(1_000L, 2_000L, 4_000L, 8_000L, 10_000L, 10_000L, 10_000L),
            (0..6).map(StoreAvailability::defaultRetryDelayMillis),
        )
    }

    @Test
    fun aStoreIsProbedWithBackoffUntilItCanBeRead() = runTest {
        val availability = StoreAvailability(backgroundScope)
        val probedAt = mutableListOf<Long>()
        var failures = 5
        val reader = launch {
            availability.awaitRecovery(LocalStore.SETTINGS) {
                probedAt += currentTime
                if (failures-- > 0) throw keystoreDown
            }
        }
        runCurrent()
        assertEquals(StorageStatus.UNAVAILABLE, availability.status.value)

        advanceTimeBy(24_999)
        assertEquals(listOf(1_000L, 3_000L, 7_000L, 15_000L), probedAt)
        assertTrue(reader.isActive)

        advanceTimeBy(20_002)
        assertEquals(listOf(1_000L, 3_000L, 7_000L, 15_000L, 25_000L, 35_000L), probedAt)
        assertFalse(reader.isActive)
        assertEquals(StorageStatus.AVAILABLE, availability.status.value)
        assertEquals(emptySet<LocalStore>(), availability.unavailable.value)
    }

    @Test
    fun aStoreRecoversEvenAfterEveryReaderHasGone() = runTest {
        val availability = StoreAvailability(backgroundScope)
        var down = true
        val reader = launch { availability.awaitRecovery(LocalStore.HISTORY) { if (down) throw keystoreDown } }
        runCurrent()
        reader.cancel()
        advanceTimeBy(60_000)
        assertEquals(StorageStatus.UNAVAILABLE, availability.status.value)

        down = false
        advanceTimeBy(10_001)

        assertEquals(StorageStatus.AVAILABLE, availability.status.value)
    }

    @Test
    fun theStatusStaysUnavailableUntilEveryStoreRecovers() = runTest {
        val availability = StoreAvailability(backgroundScope)
        var settingsDown = true
        launch { availability.awaitRecovery(LocalStore.SETTINGS) { if (settingsDown) throw keystoreDown } }
        launch { availability.awaitRecovery(LocalStore.API_KEYS) {} }
        runCurrent()
        assertEquals(setOf(LocalStore.SETTINGS, LocalStore.API_KEYS), availability.unavailable.value)

        advanceTimeBy(1_001)
        assertEquals(setOf(LocalStore.SETTINGS), availability.unavailable.value)
        assertEquals(StorageStatus.UNAVAILABLE, availability.status.value)

        settingsDown = false
        advanceTimeBy(2_000)
        assertEquals(StorageStatus.AVAILABLE, availability.status.value)
    }

    @Test
    fun oneProbePerStoreHowEverManyReadersWait() = runTest {
        val availability = StoreAvailability(backgroundScope)
        var probes = 0
        repeat(3) {
            backgroundScope.launch {
                availability.awaitRecovery(LocalStore.PERSONALITIES) {
                    probes++
                    throw keystoreDown
                }
            }
        }
        advanceTimeBy(1_001)

        assertEquals(1, probes)
    }

    @Test
    fun aProbeThatFailsForAnotherReasonHandsTheFailureBackToTheReaders() = runTest {
        val availability = StoreAvailability(backgroundScope)
        val reader = launch { availability.awaitRecovery(LocalStore.MODEL_CACHE) { throw IOException("disk full") } }
        advanceTimeBy(1_001)

        // The readers read again and get the real failure themselves.
        assertFalse(reader.isActive)
        assertEquals(StorageStatus.AVAILABLE, availability.status.value)
    }

    @Test
    fun unavailabilityIsFoundBehindDataStoresOwnException() {
        assertTrue(keystoreDown.isStoreUnavailable())
        assertFalse(IOException("disk full").isStoreUnavailable())
    }

    @Test
    fun unavailabilityIsFoundWhereDataStoreSuppressedIt() {
        // DataStore throws the first CorruptionException of a reset and attaches a failed write of the default to it.
        val resetFailed = CorruptionException("bad file").apply { addSuppressed(keystoreDown) }
        assertTrue(resetFailed.isStoreUnavailable())
        assertTrue(IOException("read failed", resetFailed).isStoreUnavailable())
        assertFalse(CorruptionException("bad file").apply { addSuppressed(IOException("disk full")) }.isStoreUnavailable())
    }

    @Test
    fun aFailureThatRefersBackToItselfStillEnds() {
        val first = IOException("first")
        val second = IOException("second", first)
        first.initCause(second)
        first.addSuppressed(second)
        second.addSuppressed(first)
        assertFalse(first.isStoreUnavailable())
    }
}
