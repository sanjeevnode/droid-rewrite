package com.sanjeevnode.droid_rewrite.data.local.datastore

import androidx.datastore.core.CorruptionException
import androidx.datastore.core.Serializer
import com.sanjeevnode.droid_rewrite.data.local.crypto.AeadCipher
import org.json.JSONException
import org.json.JSONObject
import java.io.InputStream
import java.io.OutputStream
import java.security.GeneralSecurityException

/**
 * A DataStore [Serializer] that writes `encrypt(UTF-8(JSON))`.
 *
 * The store's name is the associated data, so a file cannot be decrypted as another store. An empty
 * file reads as [defaultValue]. A file that cannot be decrypted (wrong or lost key, tampering) or parsed
 * throws [CorruptionException]; build the DataStore with a corruption handler that returns the default.
 *
 * Exception messages never contain the stored text: org.json echoes its input in parse errors, so the
 * original exception is not attached as the cause, only its type is named.
 */
class EncryptedJsonSerializer<T>(
    private val storeName: String,
    override val defaultValue: T,
    private val mapper: JsonMapper<T>,
    private val cipher: AeadCipher,
) : Serializer<T> {

    private val associatedData = storeName.toByteArray(Charsets.UTF_8)

    override suspend fun readFrom(input: InputStream): T {
        val bytes = input.readBytes()
        if (bytes.isEmpty()) return defaultValue
        return try {
            val plaintext = cipher.decrypt(bytes, associatedData)
            mapper.fromJson(JSONObject(String(plaintext, Charsets.UTF_8)))
        } catch (e: GeneralSecurityException) {
            throw corruption(e)
        } catch (e: JSONException) {
            // A checked exception on Android; its message quotes the input, so it is never passed on.
            throw corruption(e)
        } catch (e: RuntimeException) {
            // ProviderException from the Keystore, or a mapper failure.
            throw corruption(e)
        }
    }

    override suspend fun writeTo(t: T, output: OutputStream) {
        val plaintext = mapper.toJson(t).toString().toByteArray(Charsets.UTF_8)
        output.write(cipher.encrypt(plaintext, associatedData))
    }

    private fun corruption(cause: Exception) =
        CorruptionException("Could not decrypt or parse the '$storeName' store (${cause.javaClass.simpleName})", null)
}
