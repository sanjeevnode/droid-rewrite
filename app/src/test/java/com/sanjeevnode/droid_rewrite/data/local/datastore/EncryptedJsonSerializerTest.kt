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
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream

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
}
