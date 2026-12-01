package com.sanjeevnode.droid_rewrite.data.local

import com.sanjeevnode.droid_rewrite.domain.model.Provider
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class ModelCacheDataSourceImplTest {
    @get:Rule val tmp = TemporaryFolder()

    @Test
    fun emptyUntilSaved() = runTest {
        val source = ModelCacheDataSourceImpl(testStores(tmp.newFolder()).modelCache)
        Provider.entries.forEach { assertEquals(emptyList<String>(), source.models(it).first()) }
    }

    @Test
    fun savesPerProviderInOrder() = runTest {
        val source = ModelCacheDataSourceImpl(testStores(tmp.newFolder()).modelCache)
        source.save(Provider.GEMINI, listOf("b", "a"))
        source.save(Provider.OPENAI, listOf("x"))
        assertEquals(listOf("b", "a"), source.models(Provider.GEMINI).first())
        assertEquals(listOf("x"), source.models(Provider.OPENAI).first())
        assertEquals(emptyList<String>(), source.models(Provider.ANTHROPIC).first())
    }

    @Test
    fun saveReplacesAndEmptyClears() = runTest {
        val source = ModelCacheDataSourceImpl(testStores(tmp.newFolder()).modelCache)
        source.save(Provider.GEMINI, listOf("old"))
        source.save(Provider.GEMINI, listOf("new-1", "new-2"))
        assertEquals(listOf("new-1", "new-2"), source.models(Provider.GEMINI).first())
        source.save(Provider.GEMINI, emptyList())
        assertEquals(emptyList<String>(), source.models(Provider.GEMINI).first())
    }

    @Test
    fun survivesReopening() = runTest {
        val directory = tmp.newFolder()
        val cipher = softwareCipher()
        ModelCacheDataSourceImpl(testStores(directory, cipher).modelCache).save(Provider.ANTHROPIC, listOf("m"))
        val copy = tmp.newFolder().also { directory.copyRecursively(it, overwrite = true) }
        assertEquals(listOf("m"), ModelCacheDataSourceImpl(testStores(copy, cipher).modelCache).models(Provider.ANTHROPIC).first())
    }
}
