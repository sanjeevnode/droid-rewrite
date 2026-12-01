package com.sanjeevnode.droid_rewrite.data.local.crypto

import android.security.keystore.KeyProperties
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** The Keystore itself is not available on the JVM; this checks the key's parameters. */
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
    fun defaultAliasIsVersioned() {
        assertEquals("rewrite_data_key_v1", AndroidKeystoreKeyProvider.DEFAULT_ALIAS)
    }
}
