package com.sanjeevnode.droid_rewrite.data.local.datastore

import androidx.datastore.core.CorruptionException
import com.sanjeevnode.droid_rewrite.data.local.containsUtf8
import com.sanjeevnode.droid_rewrite.data.local.json.ApiKeysJsonMapper
import com.sanjeevnode.droid_rewrite.data.local.model.ApiKeys
import com.sanjeevnode.droid_rewrite.data.local.softwareCipher
import com.sanjeevnode.droid_rewrite.data.local.softwareKey
import com.sanjeevnode.droid_rewrite.domain.model.Provider
import kotlinx.coroutines.test.runTest
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import com.sanjeevnode.droid_rewrite.data.local.crypto.AeadCipher
import org.junit.Assert.assertSame
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.security.GeneralSecurityException
import java.security.KeyStoreException
import java.security.ProviderException
import java.security.UnrecoverableKeyException
import javax.crypto.IllegalBlockSizeException

@RunWith(RobolectricTestRunner::class)
class EncryptedJsonSerializerTest {
    private val key = softwareKey()
    private val serializer = EncryptedJsonSerializer("keys", ApiKeys(), ApiKeysJsonMapper, softwareCipher(key))
    private val secret = "AIzaSy-SECRET-gemini-key"
    private val value = ApiKeys(mapOf(Provider.GEMINI to secret, Provider.ANTHROPIC to "sk-ant-SECRET"))

    private suspend fun EncryptedJsonSerializer<ApiKeys>.bytesOf(value: ApiKeys): ByteArray =
        ByteArrayOutputStream().also { writeTo(value, it) }.toByteArray()

    private suspend fun EncryptedJsonSerializer<ApiKeys>.read(bytes: ByteArray): ApiKeys = readFrom(ByteArrayInputStream(bytes))

    private suspend fun assertCorruption(bytes: ByteArray, reader: EncryptedJsonSerializer<ApiKeys> = serializer): CorruptionException {
        try {
            reader.read(bytes)
        } catch (e: CorruptionException) {
            return e
        }
        fail("Expected CorruptionException")
        error("unreachable")
    }

    @Test
    fun roundTrip() = runTest {
        assertEquals(value, serializer.read(serializer.bytesOf(value)))
    }

    @Test
    fun emptyInputReadsAsDefault() = runTest {
        assertEquals(ApiKeys(), serializer.read(ByteArray(0)))
    }

    @Test
    fun storedBytesDoNotContainThePlaintext() = runTest {
        val bytes = serializer.bytesOf(value)
        assertFalse(bytes.containsUtf8(secret))
        assertFalse(bytes.containsUtf8("SECRET"))
        assertFalse(bytes.containsUtf8("GEMINI"))
        assertFalse(bytes.containsUtf8("\"keys\""))
    }

    @Test
    fun ivDiffersPerWrite() = runTest {
        val first = serializer.bytesOf(value)
        val second = serializer.bytesOf(value)
        assertFalse(first.copyOfRange(0, 12).contentEquals(second.copyOfRange(0, 12)))
    }

    @Test
    fun anotherKeyThrowsCorruptionWithoutTheCauseOrTheText() = runTest {
        val bytes = serializer.bytesOf(value)
        val other = EncryptedJsonSerializer("keys", ApiKeys(), ApiKeysJsonMapper, softwareCipher())
        val error = assertCorruption(bytes, other)
        assertNull(error.cause)
        assertFalse(error.message.orEmpty().contains("SECRET"))
    }

    @Test
    fun anotherStoreCannotReadTheFile() = runTest {
        val bytes = serializer.bytesOf(value)
        val otherStore = EncryptedJsonSerializer("settings", ApiKeys(), ApiKeysJsonMapper, softwareCipher(key))
        assertCorruption(bytes, otherStore)
    }

    @Test
    fun garbageThrowsCorruption() = runTest {
        assertCorruption(ByteArray(64) { it.toByte() })
        assertCorruption(byteArrayOf(1, 2, 3))
    }

    @Test
    fun decryptableButInvalidJsonThrowsCorruptionWithoutLeakingTheText() = runTest {
        val notJson = softwareCipher(key).encrypt("not json sk-SECRET".toByteArray(), "keys".toByteArray())
        val error = assertCorruption(notJson)
        assertNull(error.cause)
        assertFalse(error.message.orEmpty().contains("SECRET"))
        assertTrue(error.message.orEmpty().contains("keys"))
    }

    @Test
    fun storedBytesAreTheMapperJsonEncryptedWithTheStoreNameAsAssociatedData() = runTest {
        val bytes = serializer.bytesOf(value)
        val plaintext = String(softwareCipher(key).decrypt(bytes, "keys".toByteArray(Charsets.UTF_8)), Charsets.UTF_8)
        assertEquals(ApiKeysJsonMapper.toJson(value).toString(), JSONObject(plaintext).toString())
    }

    @Test
    fun aMapperFailureThrowsCorruption() = runTest {
        val failing = object : JsonMapper<ApiKeys> by ApiKeysJsonMapper {
            override fun fromJson(json: JSONObject): ApiKeys = throw IllegalStateException("bad shape")
        }
        val reader = EncryptedJsonSerializer("keys", ApiKeys(), failing, softwareCipher(key))
        assertCorruption(serializer.bytesOf(value), reader)
    }

    /** A cipher that fails with [failure] for its first [failures] calls, then works like [delegate]. */
    private class FlakyCipher(
        private val delegate: AeadCipher,
        private val failures: Int,
        private val failure: () -> Exception,
    ) : AeadCipher {
        var calls = 0
            private set

        private fun <R> call(block: () -> R): R {
            if (calls++ < failures) throw failure()
            return block()
        }

        override fun encrypt(plaintext: ByteArray, associatedData: ByteArray) = call { delegate.encrypt(plaintext, associatedData) }

        override fun decrypt(ciphertext: ByteArray, associatedData: ByteArray) = call { delegate.decrypt(ciphertext, associatedData) }
    }

    private fun flakyReader(failures: Int, failure: () -> Exception) =
        FlakyCipher(softwareCipher(key), failures, failure).let { it to EncryptedJsonSerializer("keys", ApiKeys(), ApiKeysJsonMapper, it) }

    private suspend fun assertUnavailable(bytes: ByteArray, reader: EncryptedJsonSerializer<ApiKeys>): IOException {
        try {
            reader.read(bytes)
        } catch (e: CorruptionException) {
            fail("A Keystore failure must not count as a corrupt file: the store would be reset")
        } catch (e: IOException) {
            return e
        }
        fail("Expected the read to fail")
        error("unreachable")
    }

    @Test
    fun aPassingKeystoreFailureIsRetriedAndTheValueRead() = runTest {
        val bytes = serializer.bytesOf(value)
        val (cipher, reader) = flakyReader(failures = 2) { ProviderException("Keystore operation failed") }
        assertEquals(value, reader.read(bytes))
        assertEquals(3, cipher.calls)
    }

    @Test
    fun keystoreFailuresThatDoNotStopFailTheReadWithoutCountingAsCorruption() = runTest {
        val bytes = serializer.bytesOf(value)
        val failures = listOf<() -> Exception>(
            { ProviderException("Keystore operation failed") },
            { KeyStoreException("busy") },
            { UnrecoverableKeyException("Failed to obtain information about key") },
            { IllegalBlockSizeException("Keystore operation failed") },
        )
        failures.forEach { failure ->
            val (cipher, reader) = flakyReader(failures = Int.MAX_VALUE, failure)
            val error = assertUnavailable(bytes, reader)
            assertTrue(error is StoreUnavailableException)
            assertEquals(1 + EncryptedJsonSerializer.DEFAULT_RETRY_DELAYS_MILLIS.size, cipher.calls)
            assertFalse(error.message.orEmpty().contains("SECRET"))
        }
    }

    @Test
    fun aWrongKeyIsNotRetried() = runTest {
        val bytes = serializer.bytesOf(value)
        val counting = FlakyCipher(softwareCipher(), failures = 0) { error("unused") }
        assertCorruption(bytes, EncryptedJsonSerializer("keys", ApiKeys(), ApiKeysJsonMapper, counting))
        assertEquals(1, counting.calls)
    }

    @Test
    fun aKeystoreFailureWhileWritingIsRetriedThenFailsTheWrite() = runTest {
        val passing = FlakyCipher(softwareCipher(key), failures = 1) { ProviderException() }
        val writer = EncryptedJsonSerializer("keys", ApiKeys(), ApiKeysJsonMapper, passing)
        assertEquals(value, serializer.read(writer.bytesOf(value)))

        val failure = KeyStoreException("busy")
        val failing = EncryptedJsonSerializer("keys", ApiKeys(), ApiKeysJsonMapper, FlakyCipher(softwareCipher(key), Int.MAX_VALUE) { failure })
        try {
            failing.bytesOf(value)
            fail("Expected the write to fail")
        } catch (e: StoreUnavailableException) {
            assertSame(failure, e.cause)
            assertTrue(e.cause is GeneralSecurityException)
        }
    }
}
