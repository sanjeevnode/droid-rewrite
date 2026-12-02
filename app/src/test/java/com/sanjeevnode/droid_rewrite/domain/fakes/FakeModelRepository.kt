package com.sanjeevnode.droid_rewrite.domain.fakes

import com.sanjeevnode.droid_rewrite.domain.model.Provider
import com.sanjeevnode.droid_rewrite.domain.repository.ModelRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update

/**
 * In-memory [ModelRepository]. [remote] is what the provider would list; [failure] makes the next refreshes
 * throw instead. Refreshes are recorded in [refreshes] as provider and key.
 */
class FakeModelRepository(
    cached: Map<Provider, List<String>> = emptyMap(),
    var remote: Map<Provider, List<String>> = emptyMap(),
) : ModelRepository {
    private val cache = MutableStateFlow(cached)

    /** When set, [refreshModels] throws it and leaves the cache unchanged. */
    var failure: Throwable? = null

    val refreshes = mutableListOf<Pair<Provider, String>>()

    override fun cachedModels(provider: Provider): Flow<List<String>> = cache.map { it[provider].orEmpty() }

    override suspend fun refreshModels(provider: Provider, apiKey: String): List<String> {
        refreshes += provider to apiKey
        failure?.let { throw it }
        val list = remote[provider].orEmpty()
        cache.update { it + (provider to list) }
        return list
    }

    /** Replaces the cached list of [provider], as if it was loaded earlier. */
    fun setCached(provider: Provider, models: List<String>) = cache.update { it + (provider to models) }

    /** The cached list of [provider], for assertions. */
    fun cachedNow(provider: Provider): List<String> = cache.value[provider].orEmpty()
}
