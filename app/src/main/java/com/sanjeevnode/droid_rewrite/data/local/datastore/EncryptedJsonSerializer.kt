package com.sanjeevnode.droid_rewrite.data.local.datastore

import androidx.datastore.core.CorruptionException
import androidx.datastore.core.Serializer
import com.sanjeevnode.droid_rewrite.data.local.crypto.AeadCipher
import kotlinx.coroutines.delay
import org.json.JSONException
import org.json.JSONObject
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.security.GeneralSecurityException
import javax.crypto.AEADBadTagException

/**
 * A DataStore [Serializer] that writes `encrypt(UTF-8(JSON))`.
 *
 * The store's name is the associated data, so a file cannot be decrypted as another store. An empty
 * file reads as [defaultValue]. Only a file that is really unreadable throws [CorruptionException], which the
 * store's corruption handler answers by resetting it: one whose authentication tag does not match (sealed
 * with another or a lost key, tampered with, truncated), or whose decrypted text cannot be parsed.
 *
 * Any other failure of the cipher (a busy or failing Keystore: `ProviderException`, `KeyStoreException`,
 * `UnrecoverableKeyException`, an operation the Keystore dropped) says nothing about the file. It is retried
 * after each of [retryDelaysMillis]; if it still fails, [StoreUnavailableException] fails the read or write and
 * the file is kept as it is, so a later read can still succeed.
 *
 * Exception messages never contain the stored text: org.json echoes its input in parse errors, so the
 * original exception is not attached as the cause, only its type is named.
 */
class EncryptedJsonSerializer<T>(
    private val storeName: String,
    override val defaultValue: T,
    private val mapper: JsonMapper<T>,
    private val cipher: AeadCipher,
    private val retryDelaysMillis: List<Long> = DEFAULT_RETRY_DELAYS_MILLIS,
) : Serializer<T> {

    private val associatedData = storeName.toByteArray(Charsets.UTF_8)

    override suspend fun readFrom(input: InputStream): T {
        val bytes = input.readBytes()
        if (bytes.isEmpty()) return defaultValue
        val plaintext = withRetries("read") {
            try {
                cipher.decrypt(bytes, associatedData)
            } catch (e: AEADBadTagException) {
                // The one cipher failure that is about the file itself: it can never be read with this key.
                throw corruption(e)
            }
        }
        return try {
            mapper.fromJson(JSONObject(String(plaintext, Charsets.UTF_8)))
        } catch (e: JSONException) {
            // A checked exception on Android; its message quotes the input, so it is never passed on.
            throw corruption(e)
        } catch (e: RuntimeException) {
            // A mapper failure on a value it cannot represent.
            throw corruption(e)
        }
    }

    override suspend fun writeTo(t: T, output: OutputStream) {
        val plaintext = mapper.toJson(t).toString().toByteArray(Charsets.UTF_8)
        output.write(withRetries("write") { cipher.encrypt(plaintext, associatedData) })
    }

    /**
     * Runs [operation], retrying a Keystore failure after each of [retryDelaysMillis]. When the last attempt fails
     * too, throws [StoreUnavailableException] (an [IOException] that is not a [CorruptionException], so the store
     * is not reset). A [CorruptionException] from [operation] is thrown at once.
     */
    private suspend fun <R> withRetries(action: String, operation: () -> R): R {
        var attempt = 0
        while (true) {
            val failure = try {
                return operation()
            } catch (e: GeneralSecurityException) {
                e
            } catch (e: RuntimeException) {
                e
            }
            val wait = retryDelaysMillis.getOrNull(attempt++)
                ?: throw StoreUnavailableException("Could not $action the '$storeName' store: the Keystore failed", failure)
            delay(wait)
        }
    }

    private fun corruption(cause: Exception) =
        CorruptionException("Could not decrypt or parse the '$storeName' store (${cause.javaClass.simpleName})", null)

    companion object {
        /** Waits between attempts when the Keystore fails: about two seconds in all before giving up. */
        val DEFAULT_RETRY_DELAYS_MILLIS: List<Long> = listOf(100L, 400L, 1_600L)
    }
}

/**
 * A store could not be read or written because the Keystore failed, not because its file is bad. The file is
 * left as it was; the next read tries again.
 */
class StoreUnavailableException(message: String, cause: Throwable) : IOException(message, cause)

/** True when this failure, or one of its causes, is a [StoreUnavailableException]. DataStore wraps it in its own IOException. */
internal fun Throwable.isStoreUnavailable(): Boolean =
    generateSequence(this) { it.cause }.take(MAX_CAUSE_DEPTH).any { it is StoreUnavailableException }

/** How far down a cause chain [isStoreUnavailable] looks; a chain that loops back on itself must still end. */
private const val MAX_CAUSE_DEPTH = 8
