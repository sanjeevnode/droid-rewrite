package com.sanjeevnode.droid_rewrite.domain.usecase

import com.sanjeevnode.droid_rewrite.domain.model.Provider
import com.sanjeevnode.droid_rewrite.domain.model.RewriteError
import com.sanjeevnode.droid_rewrite.domain.repository.ApiKeyRepository
import com.sanjeevnode.droid_rewrite.domain.repository.ModelRepository
import com.sanjeevnode.droid_rewrite.domain.repository.SettingsRepository

/**
 * Reloads a provider's model list with its saved key and caches it. When the provider has no selected model yet,
 * the default from the new list becomes the selected one.
 */
class RefreshModelsUseCase(
    private val settings: SettingsRepository,
    private val apiKeys: ApiKeyRepository,
    private val models: ModelRepository,
) {
    /**
     * Returns the new model list of [provider]. Throws [RewriteError.MissingKey] when no key is saved, and the
     * repository's [RewriteError] when loading fails (the cache and settings are unchanged then).
     */
    suspend operator fun invoke(provider: Provider): List<String> {
        val apiKey = apiKeys.getKey(provider)?.takeIf { it.isNotBlank() } ?: throw RewriteError.MissingKey(provider)
        val list = models.refreshModels(provider, apiKey)
        settings.selectDefaultModelIfMissing(provider, list)
        return list
    }
}
