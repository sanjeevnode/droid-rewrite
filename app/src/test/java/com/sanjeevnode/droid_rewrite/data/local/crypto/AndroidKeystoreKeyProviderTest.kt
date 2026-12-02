package com.sanjeevnode.droid_rewrite.data.local.crypto

import android.os.Build
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.security.keystore.StrongBoxUnavailableException
import com.sanjeevnode.droid_rewrite.data.local.softwareKey
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.security.InvalidAlgorithmParameterException
import java.security.KeyStoreException
import java.security.ProviderException
import java.security.UnrecoverableKeyException
import javax.crypto.SecretKey

/** The Keystore itself is not available on the JVM; this checks the key's parameters and the StrongBox fallback. */
@RunWith(RobolectricTestRunner::class)
class AndroidKeystoreKeyProviderTest {

    @Test
    fun keyIsAes256GcmForEncryptAndDecryptWithRandomizedEncryptionAndNoUserAuth() {
        val spec = AndroidKeystoreKeyProvider.keySpec("alias", strongBox = false)
        assertEquals("alias", spec.keystoreAlias)
        assertEquals(KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT, spec.purposes)
        assertEquals(256, spec.keySize)
        assertArrayEquals(arrayOf(KeyProperties.BLOCK_MODE_GCM), spec.blockModes)
        assertArrayEquals(arrayOf(KeyProperties.ENCRYPTION_PADDING_NONE), spec.encryptionPaddings)
        assertTrue(spec.isRandomizedEncryptionRequired)
        assertFalse(spec.isUserAuthenticationRequired)
        assertFalse(spec.isStrongBoxBacked)
    }

    @Test
    fun strongBoxIsRequestedWhenAsked() {
        assertTrue(AndroidKeystoreKeyProvider.keySpec("alias", strongBox = true).isStrongBoxBacked)
    }

    @Test
    fun deletingAKeyThatIsGoneSucceedsEvenWhenTheKeystoreComplains() {
        var deletes = 0
        AndroidKeystoreKeyProvider.deleteEntry(delete = { deletes++ }, contains = { error("not asked") })
        AndroidKeystoreKeyProvider.deleteEntry(delete = { throw KeyStoreException("no such alias") }, contains = { false })
        assertEquals(1, deletes)
    }

    @Test
    fun aKeyTheKeystoreCannotDeleteFailsTheDelete() {
        assertThrows(KeyStoreException::class.java) {
            AndroidKeystoreKeyProvider.deleteEntry(delete = { throw KeyStoreException("busy") }, contains = { true })
        }
    }

    @Test
    fun defaultAliasIsVersioned() {
        assertEquals("rewrite_data_key_v1", AndroidKeystoreKeyProvider.DEFAULT_ALIAS)
    }

    /** Records the StrongBox flag of every spec it is asked to generate, failing as [failure] says. */
    private class RecordingGenerator(private val failure: (KeyGenParameterSpec) -> Exception?) : (KeyGenParameterSpec) -> SecretKey {
        val strongBoxRequests = mutableListOf<Boolean>()
        val key: SecretKey = softwareKey()

        override fun invoke(spec: KeyGenParameterSpec): SecretKey {
            strongBoxRequests += spec.isStrongBoxBacked
            failure(spec)?.let { throw it }
            return key
        }
    }

    @Test
    fun strongBoxIsUsedWhenAvailable() {
        val generator = RecordingGenerator { null }
        val key = AndroidKeystoreKeyProvider.createPreferringStrongBox("alias", Build.VERSION_CODES.P, generator)
        assertSame(generator.key, key)
        assertEquals(listOf(true), generator.strongBoxRequests)
    }

    @Test
    fun missingStrongBoxFallsBackToTheRegularKeystore() {
        val generator = RecordingGenerator { if (it.isStrongBoxBacked) StrongBoxUnavailableException() else null }
        val key = AndroidKeystoreKeyProvider.createPreferringStrongBox("alias", Build.VERSION_CODES.TIRAMISU, generator)
        assertSame(generator.key, key)
        assertEquals(listOf(true, false), generator.strongBoxRequests)
    }

    @Test
    fun aStrongBoxSpecRejectedAtInitFallsBackToo() {
        val generator = RecordingGenerator { if (it.isStrongBoxBacked) InvalidAlgorithmParameterException() else null }
        AndroidKeystoreKeyProvider.createPreferringStrongBox("alias", Build.VERSION_CODES.P, generator)
        assertEquals(listOf(true, false), generator.strongBoxRequests)
    }

    @Test
    fun strongBoxIsNotTriedBeforeApi28() {
        val generator = RecordingGenerator { null }
        AndroidKeystoreKeyProvider.createPreferringStrongBox("alias", Build.VERSION_CODES.O_MR1, generator)
        assertEquals(listOf(false), generator.strongBoxRequests)
    }

    @Test
    fun aRegularKeystoreFailureIsNotSwallowed() {
        val generator = RecordingGenerator { if (it.isStrongBoxBacked) ProviderException() else KeyStoreException("unavailable") }
        assertThrows(KeyStoreException::class.java) {
            AndroidKeystoreKeyProvider.createPreferringStrongBox("alias", Build.VERSION_CODES.P, generator)
        }
        assertEquals(listOf(true, false), generator.strongBoxRequests)
    }

    @Test
    fun aMissingKeyIsCreated() {
        val created = softwareKey()
        assertSame(created, AndroidKeystoreKeyProvider.loadOrCreate(load = { null }, create = { created }))
    }

    @Test
    fun aStoredKeyIsUsedAsItIs() {
        val stored = softwareKey()
        assertSame(stored, AndroidKeystoreKeyProvider.loadOrCreate(load = { stored }, create = { error("must not create") }))
    }

    @Test
    fun aKeystoreErrorWhileLoadingIsThrownAndNeverReplacesTheKey() {
        var created = 0
        val failure = UnrecoverableKeyException("Failed to obtain information about key")
        val thrown = assertThrows(UnrecoverableKeyException::class.java) {
            AndroidKeystoreKeyProvider.loadOrCreate(load = { throw failure }, create = { created++; softwareKey() })
        }
        assertSame(failure, thrown)
        assertEquals(0, created)
    }
}
