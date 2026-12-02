package com.sanjeevnode.droid_rewrite.data.local

import com.sanjeevnode.droid_rewrite.domain.model.Provider
import kotlinx.coroutines.flow.Flow

/** Persists the last model list per provider (encrypted, like everything the app stores). */
interface ModelCacheDataSource {
    fun models(provider: Provider): Flow<List<String>>
    suspend fun save(provider: Provider, models: List<String>)
}
