package com.sanjeevnode.droid_rewrite.data.local.crypto

import java.security.GeneralSecurityException
import javax.crypto.AEADBadTagException
import javax.crypto.Cipher
import javax.crypto.spec.GCMParameterSpec

/**
 * AES-GCM ([TRANSFORMATION]) with a 128-bit tag.
 *
 * Output layout: `IV (12 bytes) || ciphertext || tag (16 bytes)`. The IV is fresh and random for every
 * call: the cipher provider generates it (Android Keystore keys with randomized encryption required do
 * not accept a caller-chosen IV), and this class checks its length before using it.
 */
class AesGcmCipher(private val keyProvider: SecretKeyProvider) : AeadCipher {

    override fun encrypt(plaintext: ByteArray, associatedData: ByteArray): ByteArray {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, keyProvider.key())
        val iv = cipher.iv
        if (iv == null || iv.size != IV_LENGTH_BYTES) {
            throw GeneralSecurityException("Cipher provider returned an IV of unexpected length")
        }
        cipher.updateAAD(associatedData)
        val sealed = cipher.doFinal(plaintext)
        if (sealed.size != plaintext.size + TAG_LENGTH_BYTES) {
            throw GeneralSecurityException("Cipher provider used an unexpected tag length")
        }
        return iv + sealed
    }

    override fun decrypt(ciphertext: ByteArray, associatedData: ByteArray): ByteArray {
        if (ciphertext.size < IV_LENGTH_BYTES + TAG_LENGTH_BYTES) {
            throw AEADBadTagException("Ciphertext is too short")
        }
        val cipher = Cipher.getInstance(TRANSFORMATION)
        val spec = GCMParameterSpec(TAG_LENGTH_BITS, ciphertext, 0, IV_LENGTH_BYTES)
        cipher.init(Cipher.DECRYPT_MODE, keyProvider.key(), spec)
        cipher.updateAAD(associatedData)
        return cipher.doFinal(ciphertext, IV_LENGTH_BYTES, ciphertext.size - IV_LENGTH_BYTES)
    }

    companion object {
        const val TRANSFORMATION = "AES/GCM/NoPadding"
        const val IV_LENGTH_BYTES = 12
        const val TAG_LENGTH_BITS = 128
        private const val TAG_LENGTH_BYTES = TAG_LENGTH_BITS / 8
    }
}
