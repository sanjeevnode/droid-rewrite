package com.sanjeevnode.droid_rewrite.domain.usecase

import com.sanjeevnode.droid_rewrite.domain.model.Provider
import com.sanjeevnode.droid_rewrite.domain.model.RewriteError
import com.sanjeevnode.droid_rewrite.domain.repository.ApiKeyRepository
import com.sanjeevnode.droid_rewrite.domain.repository.ModelRepository

/**
 * Reloads a provider's model list with its saved key and caches it. It never chooses a model: the user does,
 * with the app's suggestion shown in the list.
 */
class RefreshModelsUseCase(
    private val apiKeys: ApiKeyRepository,
    private val models: ModelRepository,
) {
    /**
     * Returns the new model list of [provider]. Throws [RewriteError.MissingKey] when no key is saved, and the
     * repository's [RewriteError] when loading fails (the cache is unchanged then).
     */
    suspend operator fun invoke(provider: Provider): List<String> {
        val apiKey = apiKeys.getKey(provider)?.takeIf { it.isNotBlank() } ?: throw RewriteError.MissingKey(provider)
        val list = models.refreshModels(provider, apiKey)
        return list
    }
}
