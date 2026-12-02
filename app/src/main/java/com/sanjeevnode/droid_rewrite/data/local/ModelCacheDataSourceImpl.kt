package com.sanjeevnode.droid_rewrite.data.local

import androidx.datastore.core.DataStore
import com.sanjeevnode.droid_rewrite.data.local.model.ModelCache
import com.sanjeevnode.droid_rewrite.domain.model.Provider
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

/** [ModelCacheDataSource] backed by the encrypted model-cache store. */
class ModelCacheDataSourceImpl(private val store: DataStore<ModelCache>) : ModelCacheDataSource {

    override fun models(provider: Provider): Flow<List<String>> =
        store.data.map { it.byProvider[provider].orEmpty() }.distinctUntilChanged()

    /** Replaces [provider]'s list with [models], keeping their order. An empty list clears the entry. */
    override suspend fun save(provider: Provider, models: List<String>) {
        store.updateData { cache ->
            val updated = if (models.isEmpty()) cache.byProvider - provider else cache.byProvider + (provider to models.toList())
            cache.copy(byProvider = updated)
        }
    }
}
