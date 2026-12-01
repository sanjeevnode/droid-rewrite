package com.sanjeevnode.droid_rewrite.domain.usecase

import com.sanjeevnode.droid_rewrite.domain.model.Provider
import com.sanjeevnode.droid_rewrite.domain.model.RewriteError
import com.sanjeevnode.droid_rewrite.domain.repository.ApiKeyRepository
import com.sanjeevnode.droid_rewrite.domain.repository.ModelRepository
import com.sanjeevnode.droid_rewrite.domain.repository.SettingsRepository

/**
 * Checks an API key by loading the provider's model list with it. Only a key that works is saved.
 * On success the model list is cached and, when the provider has no selected model yet, its default is selected.
 */
class TestApiKeyUseCase(
    private val settings: SettingsRepository,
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
        settings.selectDefaultModelIfMissing(provider, list)
        return list.size
    }
}
