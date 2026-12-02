package com.sanjeevnode.droid_rewrite.domain.usecase

import com.sanjeevnode.droid_rewrite.domain.model.DefaultPersonalities
import com.sanjeevnode.droid_rewrite.domain.model.Provider
import com.sanjeevnode.droid_rewrite.domain.repository.ApiKeyRepository
import com.sanjeevnode.droid_rewrite.domain.repository.ModelRepository
import com.sanjeevnode.droid_rewrite.domain.repository.PersonalityRepository
import com.sanjeevnode.droid_rewrite.domain.repository.SettingsRepository
import com.sanjeevnode.droid_rewrite.domain.text.ModelSuggester
import com.sanjeevnode.droid_rewrite.domain.text.ModelNames
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

/**
 * Observes the setup the next rewrite will use: the active personality, its provider and model (resolved
 * exactly as [RewriteTextUseCase] resolves them) and whether that provider has a key.
 */
class ObserveActiveSetupUseCase(
    private val settings: SettingsRepository,
    private val personalities: PersonalityRepository,
    private val apiKeys: ApiKeyRepository,
    private val models: ModelRepository,
) {
    /** Emits the current [ActiveSetup] and again whenever it changes. */
    operator fun invoke(): Flow<ActiveSetup> {
        val cachedModels: Flow<Map<Provider, List<String>>> =
            combine(Provider.entries.map { provider -> models.cachedModels(provider).map { provider to it } }) { it.toMap() }
        return combine(settings.settings, personalities.personalities, apiKeys.configuredProviders, cachedModels) { current, list, keys, cached ->
            val personality = list.firstOrNull { it.id == current.activePersonalityId }
                ?: list.firstOrNull { it.id == DefaultPersonalities.PLAIN_ENGLISH_ID }
                ?: DefaultPersonalities.plainEnglish
            val provider = SetupRules.provider(personality, current)
            val model = SetupRules.chosenModel(personality, current, provider)
            ActiveSetup(
                provider = provider,
                model = model,
                modelDisplayName = model?.let { ModelNames.display(provider, it) },
                personality = personality,
                hasKey = provider in keys,
                suggestedModel = ModelSuggester.suggest(provider, cached[provider].orEmpty()),
            )
        }.distinctUntilChanged()
    }
}
