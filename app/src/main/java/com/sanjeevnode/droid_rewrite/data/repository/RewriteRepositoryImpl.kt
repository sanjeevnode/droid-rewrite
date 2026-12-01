package com.sanjeevnode.droid_rewrite.data.repository

import com.sanjeevnode.droid_rewrite.data.remote.LlmClient
import com.sanjeevnode.droid_rewrite.domain.model.Provider
import com.sanjeevnode.droid_rewrite.domain.repository.RewriteRepository
import kotlinx.coroutines.flow.Flow

/** Streams rewrites through the provider's [LlmClient]. The timeout setting applies to connect and to each read. */
class RewriteRepositoryImpl(
    private val clients: Map<Provider, LlmClient>,
) : RewriteRepository {

    override fun rewrite(
        provider: Provider,
        apiKey: String,
        model: String,
        systemPrompt: String,
        text: String,
        timeoutSeconds: Int,
    ): Flow<String> {
        val client = checkNotNull(clients[provider]) { "No LlmClient for $provider" }
        return client.rewrite(
            apiKey = apiKey,
            model = model,
            system = systemPrompt,
            text = text,
            timeoutMillis = timeoutSeconds.coerceIn(MIN_TIMEOUT_SECONDS, MAX_TIMEOUT_SECONDS) * MILLIS_PER_SECOND,
        )
    }

    private companion object {
        const val MIN_TIMEOUT_SECONDS = 1
        const val MAX_TIMEOUT_SECONDS = 600
        const val MILLIS_PER_SECOND = 1000
    }
}
