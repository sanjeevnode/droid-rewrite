package com.sanjeevnode.droid_rewrite.data.local.crypto

import com.sanjeevnode.droid_rewrite.data.local.containsUtf8
import com.sanjeevnode.droid_rewrite.data.local.softwareCipher
import com.sanjeevnode.droid_rewrite.data.local.softwareKey
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Test
import java.security.GeneralSecurityException
import javax.crypto.Cipher
import javax.crypto.spec.GCMParameterSpec

class AesGcmCipherTest {
    private val key = softwareKey()
    private val cipher = softwareCipher(key)
    private val plaintext = "sk-ant-api03-SECRET-text to keep private".toByteArray(Charsets.UTF_8)
    private val ad = "keys".toByteArray(Charsets.UTF_8)

    @Test
    fun roundTripRestoresThePlaintext() {
        assertArrayEquals(plaintext, cipher.decrypt(cipher.encrypt(plaintext, ad), ad))
    }

    @Test
    fun emptyPlaintextRoundTrips() {
        val sealed = cipher.encrypt(ByteArray(0), ad)
        assertEquals(AesGcmCipher.IV_LENGTH_BYTES + 16, sealed.size)
        assertEquals(0, cipher.decrypt(sealed, ad).size)
    }

    @Test
    fun outputIsTwelveByteIvThenCiphertextAndSixteenByteTag() {
        assertEquals(12 + plaintext.size + 16, cipher.encrypt(plaintext, ad).size)
    }

    @Test
    fun ciphertextDoesNotContainThePlaintext() {
        val sealed = cipher.encrypt(plaintext, ad)
        assertFalse(sealed.containsUtf8("SECRET"))
        assertFalse(sealed.containsUtf8("private"))
    }

    @Test
    fun ivIsFreshForEveryEncryption() {
        val first = cipher.encrypt(plaintext, ad)
        val second = cipher.encrypt(plaintext, ad)
        assertFalse(first.copyOfRange(0, 12).contentEquals(second.copyOfRange(0, 12)))
        assertFalse(first.contentEquals(second))
    }

    @Test
    fun anotherKeyCannotDecrypt() {
        val sealed = cipher.encrypt(plaintext, ad)
        assertThrows(GeneralSecurityException::class.java) { softwareCipher().decrypt(sealed, ad) }
    }

    @Test
    fun otherAssociatedDataCannotDecrypt() {
        val sealed = cipher.encrypt(plaintext, ad)
        assertThrows(GeneralSecurityException::class.java) { cipher.decrypt(sealed, "settings".toByteArray()) }
    }

    @Test
    fun tamperedCiphertextIsRejected() {
        val sealed = cipher.encrypt(plaintext, ad)
        sealed[sealed.size / 2] = (sealed[sealed.size / 2].toInt() xor 0x01).toByte()
        assertThrows(GeneralSecurityException::class.java) { cipher.decrypt(sealed, ad) }
    }

    @Test
    fun truncatedCiphertextIsRejected() {
        assertThrows(GeneralSecurityException::class.java) { cipher.decrypt(ByteArray(20), ad) }
        val sealed = cipher.encrypt(plaintext, ad)
        assertThrows(GeneralSecurityException::class.java) { cipher.decrypt(sealed.copyOf(sealed.size - 1), ad) }
    }

    @Test
    fun keyIsFetchedFromTheProviderOnEveryCall() {
        var calls = 0
        val counting = AesGcmCipher { calls++; key }
        counting.decrypt(counting.encrypt(plaintext, ad), ad)
        assertEquals(2, calls)
    }

    @Test
    fun layoutIsIvPrefixThenGcmOutputWithTheAssociatedData() {
        val sealed = cipher.encrypt(plaintext, ad)
        val raw = Cipher.getInstance("AES/GCM/NoPadding").apply {
            init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(128, sealed.copyOfRange(0, 12)))
            updateAAD(ad)
        }
        assertArrayEquals(plaintext, raw.doFinal(sealed, 12, sealed.size - 12))
    }

    @Test
    fun outputOfAPlainGcmCipherWithAPrefixedIvDecrypts() {
        val iv = ByteArray(12) { it.toByte() }
        val raw = Cipher.getInstance("AES/GCM/NoPadding").apply {
            init(Cipher.ENCRYPT_MODE, key, GCMParameterSpec(128, iv))
            updateAAD(ad)
        }
        assertArrayEquals(plaintext, cipher.decrypt(iv + raw.doFinal(plaintext), ad))
    }
}
