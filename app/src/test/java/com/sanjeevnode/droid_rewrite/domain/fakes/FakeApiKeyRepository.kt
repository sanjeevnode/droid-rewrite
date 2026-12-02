package com.sanjeevnode.droid_rewrite.domain.fakes

import com.sanjeevnode.droid_rewrite.domain.model.Provider
import com.sanjeevnode.droid_rewrite.domain.repository.ApiKeyRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update

/** In-memory [ApiKeyRepository]. Records how many times a key was saved. */
class FakeApiKeyRepository(initial: Map<Provider, String> = emptyMap()) : ApiKeyRepository {
    private val keys = MutableStateFlow(initial)

    /** Every [setKey] call, in order. */
    val saves = mutableListOf<Pair<Provider, String?>>()

    override val configuredProviders: Flow<Set<Provider>> = keys.map { it.keys }

    override suspend fun getKey(provider: Provider): String? = keys.value[provider]

    override suspend fun setKey(provider: Provider, key: String?) {
        saves += provider to key
        val trimmed = key?.trim()
        keys.update { if (trimmed.isNullOrEmpty()) it - provider else it + (provider to trimmed) }
    }

    /** The saved key of [provider], for assertions. */
    fun savedKey(provider: Provider): String? = keys.value[provider]
}
