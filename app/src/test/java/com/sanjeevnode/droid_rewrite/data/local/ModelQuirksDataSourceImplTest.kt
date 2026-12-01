package com.sanjeevnode.droid_rewrite.data.local

import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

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
}
