package com.sanjeevnode.droid_rewrite.data.local.crypto

/**
 * Authenticated encryption with associated data (AEAD).
 *
 * The associated data is authenticated but not encrypted: decrypting with different associated data
 * fails, which binds a ciphertext to the context it was written for (for example the store's name).
 */
interface AeadCipher {
    /** Encrypts [plaintext]. The result carries everything [decrypt] needs except the key and [associatedData]. */
    fun encrypt(plaintext: ByteArray, associatedData: ByteArray): ByteArray

    /**
     * Reverses [encrypt].
     *
     * @throws java.security.GeneralSecurityException when the key, the associated data or the ciphertext
     * do not match (wrong key, tampering, truncation).
     */
    fun decrypt(ciphertext: ByteArray, associatedData: ByteArray): ByteArray
}
