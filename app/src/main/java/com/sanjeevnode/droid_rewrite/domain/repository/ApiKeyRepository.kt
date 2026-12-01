package com.sanjeevnode.droid_rewrite.domain.repository

import com.sanjeevnode.droid_rewrite.domain.model.Provider
import kotlinx.coroutines.flow.Flow

/** API keys, stored encrypted on the device. Implementations must never log a key. */
interface ApiKeyRepository {
    /** Providers that currently have a saved key. */
    val configuredProviders: Flow<Set<Provider>>

    suspend fun getKey(provider: Provider): String?

    /** Saves [key] trimmed. A null or blank key removes the saved key. */
    suspend fun setKey(provider: Provider, key: String?)
}
