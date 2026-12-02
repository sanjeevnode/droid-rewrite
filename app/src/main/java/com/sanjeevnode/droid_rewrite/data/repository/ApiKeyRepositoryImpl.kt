package com.sanjeevnode.droid_rewrite.data.repository

import androidx.datastore.core.DataStore
import com.sanjeevnode.droid_rewrite.data.local.model.ApiKeys
import com.sanjeevnode.droid_rewrite.domain.model.Provider
import com.sanjeevnode.droid_rewrite.domain.repository.ApiKeyRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

/** [ApiKeyRepository] backed by the encrypted keys store. Never logs a key. */
class ApiKeyRepositoryImpl(private val store: DataStore<ApiKeys>) : ApiKeyRepository {

    /** In [Provider] declaration order. */
    override val configuredProviders: Flow<Set<Provider>> = store.data
        .map { keys -> Provider.entries.filterTo(LinkedHashSet()) { !keys.byProvider[it].isNullOrBlank() } }
        .distinctUntilChanged()

    override suspend fun getKey(provider: Provider): String? =
        store.data.first().byProvider[provider]?.takeIf { it.isNotBlank() }

    override suspend fun setKey(provider: Provider, key: String?) {
        val trimmed = key?.trim().orEmpty()
        store.updateData { keys ->
            val updated = if (trimmed.isEmpty()) keys.byProvider - provider else keys.byProvider + (provider to trimmed)
            keys.copy(byProvider = updated)
        }
    }
}
