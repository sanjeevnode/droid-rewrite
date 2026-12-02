package com.sanjeevnode.droid_rewrite.data.repository

import com.sanjeevnode.droid_rewrite.data.local.ModelCacheDataSource
import com.sanjeevnode.droid_rewrite.data.remote.LlmClient
import com.sanjeevnode.droid_rewrite.domain.model.Provider
import com.sanjeevnode.droid_rewrite.domain.model.RewriteError
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.fail
import org.junit.Test

class ModelRepositoryImplTest {
    private val cache = FakeModelCache()
    private val gemini = FakeListClient(listOf("gemini-2.5-flash", "gemini-2.5-pro"))
    private val openAi = FakeListClient(listOf("gpt-5"))
    private val repository = ModelRepositoryImpl(mapOf(Provider.GEMINI to gemini, Provider.OPENAI to openAi), cache)

    @Test
    fun refreshLoadsWithTheProvidersClientCachesAndReturnsTheList() = runTest {
        val models = repository.refreshModels(Provider.GEMINI, "key-1")

        assertEquals(listOf("gemini-2.5-flash", "gemini-2.5-pro"), models)
        assertEquals(listOf("key-1"), gemini.keys)
        assertEquals(emptyList<String>(), openAi.keys)
        assertEquals(mapOf(Provider.GEMINI to models), cache.saved.value)
    }

    @Test
    fun failedRefreshLeavesTheCacheUnchangedAndRethrows() = runTest {
        cache.saved.value = mapOf(Provider.OPENAI to listOf("gpt-4.1"))
        openAi.failure = RewriteError.InvalidKey(Provider.OPENAI, "Incorrect API key provided.", 401)

        try {
            repository.refreshModels(Provider.OPENAI, "bad")
            fail("Expected InvalidKey")
        } catch (e: RewriteError.InvalidKey) {
            assertEquals(401, e.httpStatus)
        }

        assertEquals(mapOf(Provider.OPENAI to listOf("gpt-4.1")), cache.saved.value)
        assertEquals(0, cache.saveCount)
    }

    @Test
    fun cachedModelsComeFromTheCache() = runTest {
        cache.saved.value = mapOf(Provider.GEMINI to listOf("gemini-2.5-flash"))

        assertEquals(listOf("gemini-2.5-flash"), repository.cachedModels(Provider.GEMINI).first())
        assertEquals(emptyList<String>(), repository.cachedModels(Provider.ANTHROPIC).first())
    }

    @Test
    fun cachedModelsFollowLaterRefreshes() = runTest {
        repository.refreshModels(Provider.OPENAI, "key")
        assertEquals(listOf("gpt-5"), repository.cachedModels(Provider.OPENAI).first())
    }

    private class FakeModelCache : ModelCacheDataSource {
        val saved = MutableStateFlow<Map<Provider, List<String>>>(emptyMap())
        var saveCount = 0
            private set

        override fun models(provider: Provider): Flow<List<String>> = saved.map { it[provider].orEmpty() }

        override suspend fun save(provider: Provider, models: List<String>) {
            saveCount++
            saved.value += provider to models
        }
    }

    private class FakeListClient(private val models: List<String>) : LlmClient {
        val keys = mutableListOf<String>()
        var failure: RewriteError? = null

        override suspend fun listModels(apiKey: String): List<String> {
            keys += apiKey
            failure?.let { throw it }
            return models
        }

        override fun rewrite(apiKey: String, model: String, system: String, text: String, timeoutMillis: Int): Flow<String> = emptyFlow()
    }
}
