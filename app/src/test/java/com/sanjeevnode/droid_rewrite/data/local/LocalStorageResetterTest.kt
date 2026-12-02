package com.sanjeevnode.droid_rewrite.data.local

import com.sanjeevnode.droid_rewrite.data.local.datastore.EncryptedDataStores
import com.sanjeevnode.droid_rewrite.data.local.datastore.LocalStore
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.security.KeyStoreException

@OptIn(ExperimentalCoroutinesApi::class)
class LocalStorageResetterTest {
    @get:Rule val tmp = TemporaryFolder()

    private val events = mutableListOf<String>()

    /** `filesDir` with every store file and a DataStore temporary file, plus an unrelated file next to the stores. */
    private fun filesDir(): File = tmp.newFolder().also { filesDir ->
        val stores = EncryptedDataStores.directory(filesDir).apply { mkdirs() }
        LocalStore.entries.forEach { File(stores, it.fileName).writeBytes(byteArrayOf(1, 2, 3)) }
        File(stores, "${LocalStore.SETTINGS.fileName}.tmp").writeBytes(byteArrayOf(4))
        File(filesDir, "other.txt").writeText("not a store")
    }

    @Test
    fun deletesTheKeyAndThenEveryStoreFile() = runTest {
        val filesDir = filesDir()
        val directory = EncryptedDataStores.directory(filesDir)
        val resetter = LocalStorageResetter(
            deleteKey = { events += "key deleted, files there: ${directory.exists()}" },
            directory = directory,
            ioDispatcher = StandardTestDispatcher(testScheduler),
        )

        resetter.resetAll()

        assertEquals(listOf("key deleted, files there: true"), events)
        assertFalse(directory.exists())
        assertTrue(File(filesDir, "other.txt").exists())
    }

    @Test
    fun aKeyThatCannotBeDeletedKeepsTheFiles() = runTest {
        val filesDir = filesDir()
        val directory = EncryptedDataStores.directory(filesDir)
        val resetter = LocalStorageResetter(
            deleteKey = { throw KeyStoreException("Keystore is not answering") },
            directory = directory,
            ioDispatcher = StandardTestDispatcher(testScheduler),
        )

        try {
            resetter.resetAll()
            fail("The reset must fail when the key stays")
        } catch (_: KeyStoreException) {
            // Expected: the screen says the reset did not work.
        }

        LocalStore.entries.forEach { assertTrue(it.fileName, File(directory, it.fileName).exists()) }
    }

    @Test
    fun aResetWithNothingSavedYetSucceeds() = runTest {
        val directory = EncryptedDataStores.directory(tmp.newFolder())
        var keyDeletes = 0
        val resetter = LocalStorageResetter({ keyDeletes++ }, directory, StandardTestDispatcher(testScheduler))

        resetter.resetAll()

        assertEquals(1, keyDeletes)
        assertFalse(directory.exists())
    }
}
