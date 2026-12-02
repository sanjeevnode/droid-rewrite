package com.sanjeevnode.droid_rewrite.data.local

import com.sanjeevnode.droid_rewrite.data.local.datastore.StoreAvailability
import com.sanjeevnode.droid_rewrite.domain.model.StorageStatus
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withTimeoutOrNull
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.IOException

@RunWith(RobolectricTestRunner::class)
class ModelQuirksDataSourceImplTest {
    @get:Rule val tmp = TemporaryFolder()

    @Test
    fun remembersMarkedModelsOnly() = runTest {
        val source = ModelQuirksDataSourceImpl(testStores(tmp.newFolder()).modelQuirks)
        assertFalse(source.rejectsThinkingBudget("gemma-model-a"))
        source.markRejectsThinkingBudget("gemma-model-a")
        source.markRejectsThinkingBudget("gemma-model-a")
        assertTrue(source.rejectsThinkingBudget("gemma-model-a"))
        assertFalse(source.rejectsThinkingBudget("gemini-model-a"))
    }

    @Test
    fun survivesReopening() = runTest {
        val directory = tmp.newFolder()
        val cipher = softwareCipher()
        ModelQuirksDataSourceImpl(testStores(directory, cipher).modelQuirks).markRejectsThinkingBudget("gemini-model-lite")
        val copy = tmp.newFolder().also { directory.copyRecursively(it, overwrite = true) }
        assertTrue(ModelQuirksDataSourceImpl(testStores(copy, cipher).modelQuirks).rejectsThinkingBudget("gemini-model-lite"))
    }

    @Test
    fun aFailingKeystoreFailsTheHintInsteadOfHoldingUpTheRewrite() = runTest {
        val key = softwareKey()
        val directory = tmp.newFolder()
        ModelQuirksDataSourceImpl(testStores(directory, softwareCipher(key)).modelQuirks).markRejectsThinkingBudget("gemini-model-lite")
        val copy = tmp.newFolder().also { directory.copyRecursively(it, overwrite = true) }
        val availability = StoreAvailability(backgroundScope)
        val locked = testStores(copy, FlakyCipher(softwareCipher(key), failures = Int.MAX_VALUE), availability)
        val source = ModelQuirksDataSourceImpl(locked.modelQuirks)

        // GeminiClient reads the hint before it sends the request, and goes on without it when the read fails.
        val outcome = withTimeoutOrNull(ONE_MINUTE_MILLIS) {
            try {
                source.rejectsThinkingBudget("gemini-model-lite")
                "read"
            } catch (_: IOException) {
                "failed"
            }
        }

        assertEquals("The read should fail after the serializer's retries, not wait for the Keystore", "failed", outcome)
        // A hint the app can do without is no reason to cover the app with "Can't open your data".
        assertEquals(StorageStatus.AVAILABLE, availability.status.value)
    }

    private companion object {
        const val ONE_MINUTE_MILLIS = 60_000L
    }
}
