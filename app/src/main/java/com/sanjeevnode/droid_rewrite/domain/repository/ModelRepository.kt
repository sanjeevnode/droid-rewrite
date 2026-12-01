package com.sanjeevnode.droid_rewrite.domain.repository

import com.sanjeevnode.droid_rewrite.domain.model.Provider
import kotlinx.coroutines.flow.Flow

interface ModelRepository {
    /** The last model list loaded for [provider] (sorted, filtered to text models), or empty. */
    fun cachedModels(provider: Provider): Flow<List<String>>

    /**
     * Loads the live model list with [apiKey], caches it, and returns it.
     * Throws [com.sanjeevnode.droid_rewrite.domain.model.RewriteError] on failure; the cache is unchanged then.
     */
    suspend fun refreshModels(provider: Provider, apiKey: String): List<String>
}
