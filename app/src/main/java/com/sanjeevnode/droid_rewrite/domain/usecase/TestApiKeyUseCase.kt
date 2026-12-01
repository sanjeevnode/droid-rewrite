package com.sanjeevnode.droid_rewrite.domain.usecase

import com.sanjeevnode.droid_rewrite.domain.model.Provider
import com.sanjeevnode.droid_rewrite.domain.model.RewriteError
import com.sanjeevnode.droid_rewrite.domain.repository.ApiKeyRepository
import com.sanjeevnode.droid_rewrite.domain.repository.ModelRepository

/**
 * Checks an API key by loading the provider's model list with it. Only a key that works is saved.
 * On success the model list is cached. It never chooses a model: the user does, with the app's suggestion shown.
 */
class TestApiKeyUseCase(
    private val apiKeys: ApiKeyRepository,
    private val models: ModelRepository,
) {
    /**
     * Tests [key] (trimmed) for [provider] and returns how many models it can use. Throws
     * [RewriteError.MissingKey] for a blank key and the repository's [RewriteError] when the key fails;
     * nothing is saved then.
     */
    suspend operator fun invoke(provider: Provider, key: String): Int {
        val trimmed = key.trim()
        if (trimmed.isEmpty()) throw RewriteError.MissingKey(provider)
        val list = models.refreshModels(provider, trimmed)
        apiKeys.setKey(provider, trimmed)
        return list.size
    }
}
