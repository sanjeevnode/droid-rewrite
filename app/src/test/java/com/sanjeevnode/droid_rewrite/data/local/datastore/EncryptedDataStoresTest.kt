package com.sanjeevnode.droid_rewrite.data.local.datastore

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.sanjeevnode.droid_rewrite.data.local.containsUtf8
import com.sanjeevnode.droid_rewrite.data.local.model.ApiKeys
import com.sanjeevnode.droid_rewrite.data.local.model.ModelCache
import com.sanjeevnode.droid_rewrite.data.local.model.ModelQuirks
import com.sanjeevnode.droid_rewrite.data.local.softwareCipher
import com.sanjeevnode.droid_rewrite.data.local.softwareKey
import com.sanjeevnode.droid_rewrite.data.local.testStores
import com.sanjeevnode.droid_rewrite.domain.model.AppSettings
import com.sanjeevnode.droid_rewrite.domain.model.DefaultPersonalities
import com.sanjeevnode.droid_rewrite.domain.model.HistoryEntry
import com.sanjeevnode.droid_rewrite.domain.model.Provider
import com.sanjeevnode.droid_rewrite.domain.model.ThemeMode
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withTimeoutOrNull
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import com.sanjeevnode.droid_rewrite.data.local.crypto.AeadCipher
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.fail
import java.io.File
import java.io.IOException
import java.security.ProviderException

@RunWith(RobolectricTestRunner::class)
class EncryptedDataStoresTest {
    @get:Rule val tmp = TemporaryFolder()

    private val changedSettings = AppSettings(activeProvider = Provider.ANTHROPIC, themeMode = ThemeMode.DARK, timeoutSeconds = 60)

    /** Copies every store file to a fresh directory, as a second process (or a restore) would see them. */
    private fun copyOfStoreFiles(from: File): File {
        val to = tmp.newFolder()
        from.listFiles().orEmpty().filter { it.name.endsWith(LocalStore.FILE_SUFFIX) }.forEach { it.copyTo(File(to, it.name)) }
        return to
    }

    @Test
    fun everyStoreHasItsOwnEncFile() {
        val names = LocalStore.entries.map { it.fileName }
        assertEquals(names.size, names.toSet().size)
        assertTrue(names.all { it.endsWith(".enc") })
        assertEquals(
            listOf("settings.enc", "keys.enc", "personalities.enc", "history.enc", "models.enc", "quirks.enc"),
            names,
        )
    }

    @Test
    fun contextStoresLiveInFilesDirDatastore() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val stores = EncryptedDataStores.create(context, softwareCipher(), backgroundScope)
        stores.settings.updateData { changedSettings }
        stores.apiKeys.updateData { ApiKeys(mapOf(Provider.OPENAI to "sk-SECRET")) }
        val directory = File(context.filesDir, "datastore")
        assertTrue(File(directory, "settings.enc").isFile)
        assertTrue(File(directory, "keys.enc").isFile)
    }

    @Test
    fun freshStoresReadDefaults() = runTest {
        val stores = testStores(tmp.newFolder())
        assertEquals(AppSettings(), stores.settings.data.first())
        assertEquals(ApiKeys(), stores.apiKeys.data.first())
        assertEquals(DefaultPersonalities.initial, stores.personalities.data.first())
        assertEquals(emptyList<HistoryEntry>(), stores.history.data.first())
        assertTrue(stores.modelCache.data.first().byProvider.isEmpty())
        assertTrue(stores.modelQuirks.data.first().rejectsThinkingBudget.isEmpty())
    }

    @Test
    fun valuesPersistAndFilesHoldNoPlaintext() = runTest {
        val key = softwareKey()
        val directory = tmp.newFolder()
        val stores = testStores(directory, softwareCipher(key))
        stores.settings.updateData { changedSettings }
        stores.apiKeys.updateData { ApiKeys(mapOf(Provider.GEMINI to "AIza-SECRET-key")) }
        stores.history.updateData {
            listOf(HistoryEntry("h1", "my private draft", "my private result", "Shorter", "content_cut", Provider.GEMINI, "gemini-model-x", 1L))
        }

        val reopened = testStores(copyOfStoreFiles(directory), softwareCipher(key))
        assertEquals(changedSettings, reopened.settings.data.first())
        assertEquals("AIza-SECRET-key", reopened.apiKeys.data.first().byProvider[Provider.GEMINI])
        assertEquals("my private draft", reopened.history.data.first().single().original)

        directory.listFiles().orEmpty().forEach { file ->
            val bytes = file.readBytes()
            assertFalse(file.name, bytes.containsUtf8("SECRET"))
            assertFalse(file.name, bytes.containsUtf8("private"))
            assertFalse(file.name, bytes.containsUtf8("ANTHROPIC"))
        }
    }

    @Test
    fun anotherKeyResetsEachStoreToDefaultsInsteadOfCrashing() = runTest {
        val directory = tmp.newFolder()
        val original = testStores(directory, softwareCipher())
        original.settings.updateData { changedSettings }
        original.apiKeys.updateData { ApiKeys(mapOf(Provider.OPENAI to "sk-SECRET")) }
        original.personalities.updateData { listOf(DefaultPersonalities.plainEnglish) }
        original.history.updateData {
            listOf(HistoryEntry("h1", "draft", "result", "Shorter", "content_cut", Provider.GEMINI, "gemini-model-x", 1L))
        }
        original.modelCache.updateData { ModelCache(mapOf(Provider.GEMINI to listOf("gemini-model-x"))) }
        original.modelQuirks.updateData { ModelQuirks(setOf("gemma-model-a")) }

        val resets = mutableListOf<LocalStore>()
        val lostKey = testStores(copyOfStoreFiles(directory), softwareCipher()) { resets += it }
        assertEquals(AppSettings(), lostKey.settings.data.first())
        assertEquals(ApiKeys(), lostKey.apiKeys.data.first())
        assertEquals(DefaultPersonalities.initial, lostKey.personalities.data.first())
        assertEquals(emptyList<HistoryEntry>(), lostKey.history.data.first())
        assertEquals(ModelCache(), lostKey.modelCache.data.first())
        assertEquals(ModelQuirks(), lostKey.modelQuirks.data.first())
        assertEquals(LocalStore.entries.toSet(), resets.toSet())

        lostKey.settings.updateData { it.copy(onboardingCompleted = true) }
        assertTrue(lostKey.settings.data.first().onboardingCompleted)
    }

    @Test
    fun garbageFileResetsToDefault() = runTest {
        val directory = tmp.newFolder()
        File(directory, LocalStore.SETTINGS.fileName).writeBytes(ByteArray(100) { (it * 7).toByte() })
        val resets = mutableListOf<LocalStore>()
        val stores = testStores(directory) { resets += it }
        assertEquals(AppSettings(), stores.settings.data.first())
        assertEquals(listOf(LocalStore.SETTINGS), resets)
    }

    @Test
    fun aFileCopiedOverAnotherStoreIsRejected() = runTest {
        val directory = tmp.newFolder()
        val key = softwareKey()
        val stores = testStores(directory, softwareCipher(key))
        stores.history.updateData { emptyList() }
        stores.apiKeys.updateData { ApiKeys(mapOf(Provider.OPENAI to "sk-SECRET")) }

        val swapped = tmp.newFolder()
        File(directory, LocalStore.API_KEYS.fileName).copyTo(File(swapped, LocalStore.HISTORY.fileName))
        val resets = mutableListOf<LocalStore>()
        val reopened = testStores(swapped, softwareCipher(key)) { resets += it }
        assertEquals(emptyList<HistoryEntry>(), reopened.history.data.first())
        assertEquals(listOf(LocalStore.HISTORY), resets)
    }

    @Test
    fun aKeystoreFailureKeepsTheFileSoALaterReadGetsTheData() = runTest {
        val key = softwareKey()
        val directory = tmp.newFolder()
        testStores(directory, softwareCipher(key)).apiKeys.updateData { ApiKeys(mapOf(Provider.OPENAI to "sk-SECRET")) }
        val copy = copyOfStoreFiles(directory)
        val file = File(copy, LocalStore.API_KEYS.fileName)
        val sealed = file.readBytes()

        val failingKeystore = object : AeadCipher {
            override fun encrypt(plaintext: ByteArray, associatedData: ByteArray): ByteArray = throw ProviderException("Keystore operation failed")
            override fun decrypt(ciphertext: ByteArray, associatedData: ByteArray): ByteArray = throw ProviderException("Keystore operation failed")
        }
        val resets = mutableListOf<LocalStore>()
        val failing = testStores(copy, failingKeystore) { resets += it }
        // The read neither fails nor makes up a default: it waits for the Keystore.
        assertNull(withTimeoutOrNull(WAIT_MILLIS) { failing.apiKeys.data.first() })
        try {
            failing.apiKeys.updateData { ApiKeys() }
            fail("A write must not replace a file that could not be read")
        } catch (_: IOException) {
            // Expected: the store could not be read, so nothing is written.
        }
        assertEquals(emptyList<LocalStore>(), resets)
        assertArrayEquals(sealed, file.readBytes())

        val later = testStores(copyOfStoreFiles(copy), softwareCipher(key))
        assertEquals("sk-SECRET", later.apiKeys.data.first().byProvider[Provider.OPENAI])
    }

    private companion object {
        /** Long enough for the serializer's retries and several probes, in virtual time. */
        const val WAIT_MILLIS = 60_000L
    }
}
