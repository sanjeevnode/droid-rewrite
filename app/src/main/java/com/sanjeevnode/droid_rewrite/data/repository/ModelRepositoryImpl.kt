package com.sanjeevnode.droid_rewrite.data.repository

import com.sanjeevnode.droid_rewrite.data.local.ModelCacheDataSource
import com.sanjeevnode.droid_rewrite.data.remote.LlmClient
import com.sanjeevnode.droid_rewrite.domain.model.Provider
import com.sanjeevnode.droid_rewrite.domain.repository.ModelRepository
import kotlinx.coroutines.flow.Flow

/** Model lists: loaded live with the provider's [LlmClient] and kept in [cache] per provider. */
class ModelRepositoryImpl(
    private val clients: Map<Provider, LlmClient>,
    private val cache: ModelCacheDataSource,
) : ModelRepository {

    override fun cachedModels(provider: Provider): Flow<List<String>> = cache.models(provider)

    /** Saves the list only after the client returned it; a failure leaves the cache as it was. */
    override suspend fun refreshModels(provider: Provider, apiKey: String): List<String> {
        val client = checkNotNull(clients[provider]) { "No LlmClient for $provider" }
        val models = client.listModels(apiKey)
        cache.save(provider, models)
        return models
    }
}
