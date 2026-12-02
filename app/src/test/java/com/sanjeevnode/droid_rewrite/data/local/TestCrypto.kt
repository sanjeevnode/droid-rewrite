package com.sanjeevnode.droid_rewrite.data.local

import com.sanjeevnode.droid_rewrite.data.local.crypto.AeadCipher
import com.sanjeevnode.droid_rewrite.data.local.crypto.AesGcmCipher
import java.security.ProviderException
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey

/** A software AES-256 key: JVM tests cannot reach the Android Keystore. */
internal fun softwareKey(): SecretKey = KeyGenerator.getInstance("AES").apply { init(256) }.generateKey()

internal fun softwareCipher(key: SecretKey = softwareKey()): AeadCipher = AesGcmCipher { key }

/** True if [needle]'s UTF-8 bytes appear anywhere in this array. */
internal fun ByteArray.containsUtf8(needle: String): Boolean {
    val bytes = needle.toByteArray(Charsets.UTF_8)
    if (bytes.isEmpty()) return true
    return (0..size - bytes.size).any { start -> bytes.indices.all { this[start + it] == bytes[it] } }
}

/**
 * A cipher whose first [failures] calls fail the way a busy or broken Keystore does (`ProviderException`); after
 * that it is [delegate]. [calls] counts every attempt.
 */
internal class FlakyCipher(private val delegate: AeadCipher, failures: Int) : AeadCipher {
    var remainingFailures: Int = failures
    var calls: Int = 0
        private set

    override fun encrypt(plaintext: ByteArray, associatedData: ByteArray): ByteArray =
        attempt { delegate.encrypt(plaintext, associatedData) }

    override fun decrypt(ciphertext: ByteArray, associatedData: ByteArray): ByteArray =
        attempt { delegate.decrypt(ciphertext, associatedData) }

    private fun <T> attempt(operation: () -> T): T {
        calls++
        if (remainingFailures > 0) {
            remainingFailures--
            throw ProviderException("Keystore operation failed")
        }
        return operation()
    }
}
