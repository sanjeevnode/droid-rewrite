package com.sanjeevnode.droid_rewrite.data.local.datastore

import androidx.datastore.core.DataStore
import com.sanjeevnode.droid_rewrite.data.local.FlakyCipher
import com.sanjeevnode.droid_rewrite.data.local.crypto.AeadCipher
import com.sanjeevnode.droid_rewrite.data.local.model.ApiKeys
import com.sanjeevnode.droid_rewrite.data.local.softwareCipher
import com.sanjeevnode.droid_rewrite.data.local.softwareKey
import com.sanjeevnode.droid_rewrite.data.local.testStores
import com.sanjeevnode.droid_rewrite.domain.model.AppSettings
import com.sanjeevnode.droid_rewrite.domain.model.Provider
import com.sanjeevnode.droid_rewrite.domain.model.StorageStatus
import com.sanjeevnode.droid_rewrite.domain.model.ThemeMode
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.File
import java.io.IOException
import java.security.ProviderException

/**
 * The stores' `data` when the Keystore fails: it keeps the file, emits nothing made up, retries, and reports the
 * stores as unavailable until the cipher answers again.
 */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class RetryingDataStoreTest {
    @get:Rule val tmp = TemporaryFolder()

    private val key = softwareKey()
    private val savedKeys = ApiKeys(mapOf(Provider.OPENAI to "sk-SECRET"))
    private val savedSettings = AppSettings(themeMode = ThemeMode.DARK, onboardingCompleted = true)

    /** A directory with keys and settings saved under [key], that no open store uses. */
    private suspend fun TestScope.savedStores(): File {
        val directory = tmp.newFolder()
        val stores = testStores(directory, softwareCipher(key))
        stores.apiKeys.updateData { savedKeys }
        stores.settings.updateData { savedSettings }
        return tmp.newFolder().also { copy -> directory.listFiles().orEmpty().forEach { it.copyTo(File(copy, it.name)) } }
    }

    private fun TestScope.record(flow: Flow<*>): List<Any?> {
        val values = mutableListOf<Any?>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { flow.toList(values) }
        return values
    }

    @Test
    fun aFailingKeystoreKeepsTheFileEmitsNothingAndTheDataAppearsWhenItRecovers() = runTest {
        val directory = savedStores()
        val file = File(directory, LocalStore.API_KEYS.fileName)
        val sealed = file.readBytes()
        // The first read (four attempts inside the serializer) and the first probe (four more) fail.
        val cipher = FlakyCipher(softwareCipher(key), failures = 2 * READ_ATTEMPTS)
        val availability = StoreAvailability(backgroundScope)
        val resets = mutableListOf<LocalStore>()
        val stores = testStores(directory, cipher, onReset = { resets += it }, availability = availability)
        val statuses = record(availability.status)

        val values = record(stores.apiKeys.data)
        advanceTimeBy(SERIALIZER_RETRIES_MILLIS + 1)

        assertEquals(emptyList<Any?>(), values)
        assertEquals(StorageStatus.UNAVAILABLE, availability.status.value)
        assertEquals(setOf(LocalStore.API_KEYS), availability.unavailable.value)
        assertArrayEquals(sealed, file.readBytes())

        advanceTimeBy(ONE_MINUTE_MILLIS)

        assertEquals(listOf(savedKeys), values)
        assertEquals(listOf(StorageStatus.AVAILABLE, StorageStatus.UNAVAILABLE, StorageStatus.AVAILABLE), statuses)
        assertEquals(emptyList<LocalStore>(), resets)
        assertArrayEquals(sealed, file.readBytes())
        assertTrue("the read was retried after the first failures", cipher.calls > 2 * READ_ATTEMPTS)
    }

    @Test
    fun everyWaitingReaderGetsTheData() = runTest {
        val directory = savedStores()
        val cipher = FlakyCipher(softwareCipher(key), failures = READ_ATTEMPTS)
        val availability = StoreAvailability(backgroundScope)
        val stores = testStores(directory, cipher, availability = availability)

        val first = record(stores.settings.data)
        val second = record(stores.settings.data)
        advanceTimeBy(ONE_MINUTE_MILLIS)

        assertEquals(listOf(savedSettings), first)
        assertEquals(listOf(savedSettings), second)
        assertEquals(StorageStatus.AVAILABLE, availability.status.value)
    }

    @Test
    fun firstWaitsForTheKeystoreInsteadOfThrowing() = runTest {
        val directory = savedStores()
        val cipher = FlakyCipher(softwareCipher(key), failures = 3 * READ_ATTEMPTS)
        val stores = testStores(directory, cipher)

        assertEquals(savedKeys, stores.apiKeys.data.first())
        assertEquals(0, cipher.remainingFailures)
    }

    @Test
    fun aWriteWhileTheStoreCannotBeReadFailsAndKeepsTheFile() = runTest {
        val directory = savedStores()
        val file = File(directory, LocalStore.API_KEYS.fileName)
        val sealed = file.readBytes()
        val cipher = FlakyCipher(softwareCipher(key), failures = Int.MAX_VALUE)
        val availability = StoreAvailability(backgroundScope)
        val stores = testStores(directory, cipher, availability = availability)
        val values = record(stores.apiKeys.data)

        try {
            stores.apiKeys.updateData { ApiKeys() }
            fail("A write must not go through while the store cannot be read")
        } catch (_: IOException) {
            // Expected: writes fail loudly; the screens report it.
        }
        advanceTimeBy(TEN_MINUTES_MILLIS)

        assertEquals(emptyList<Any?>(), values)
        assertEquals(StorageStatus.UNAVAILABLE, availability.status.value)
        assertArrayEquals(sealed, file.readBytes())
    }

    @Test
    fun aKeystoreFailureWhileABadFileIsResetWaitsToo() = runTest {
        val directory = savedStores()
        // A key that cannot open the saved files, so the store resets them; writing the default needs the Keystore.
        val otherKey = softwareCipher()
        var keystoreFails = true
        val cipher = object : AeadCipher {
            override fun encrypt(plaintext: ByteArray, associatedData: ByteArray): ByteArray =
                if (keystoreFails) throw ProviderException("Keystore operation failed") else otherKey.encrypt(plaintext, associatedData)

            override fun decrypt(ciphertext: ByteArray, associatedData: ByteArray): ByteArray = otherKey.decrypt(ciphertext, associatedData)
        }
        val availability = StoreAvailability(backgroundScope)
        val resets = mutableListOf<LocalStore>()
        val stores = testStores(directory, cipher, availability) { resets += it }

        // DataStore throws the reset's CorruptionException, with the failed write attached as a suppressed exception.
        val values = record(stores.apiKeys.data)
        advanceTimeBy(SERIALIZER_RETRIES_MILLIS + 1)

        assertEquals(emptyList<Any?>(), values)
        assertEquals(StorageStatus.UNAVAILABLE, availability.status.value)

        keystoreFails = false
        advanceTimeBy(ONE_MINUTE_MILLIS)

        assertEquals(listOf(ApiKeys()), values)
        assertEquals(StorageStatus.AVAILABLE, availability.status.value)
        assertEquals(setOf(LocalStore.API_KEYS), resets.toSet())
    }

    @Test
    fun anotherFailurePassesThroughAndLeavesTheStatusAlone() = runTest {
        val availability = StoreAvailability(backgroundScope)
        val broken = object : DataStore<String> {
            override val data: Flow<String> = flow { throw IOException("disk on fire") }
            override suspend fun updateData(transform: suspend (t: String) -> String): String = throw IOException("disk on fire")
        }
        val store = RetryingDataStore(LocalStore.SETTINGS, broken, availability)

        val error = runCatching { store.data.first() }.exceptionOrNull()

        assertEquals("disk on fire", error?.message)
        assertEquals(StorageStatus.AVAILABLE, availability.status.value)
    }

    private companion object {
        /** The serializer tries the cipher this many times per read: once, then after each of its retry delays. */
        val READ_ATTEMPTS = EncryptedJsonSerializer.DEFAULT_RETRY_DELAYS_MILLIS.size + 1

        val SERIALIZER_RETRIES_MILLIS = EncryptedJsonSerializer.DEFAULT_RETRY_DELAYS_MILLIS.sum()

        /** Everything here runs on the background scope, which advanceUntilIdle leaves alone: time is moved on instead. */
        const val ONE_MINUTE_MILLIS = 60 * 1_000L

        const val TEN_MINUTES_MILLIS = 10 * ONE_MINUTE_MILLIS
    }
}
