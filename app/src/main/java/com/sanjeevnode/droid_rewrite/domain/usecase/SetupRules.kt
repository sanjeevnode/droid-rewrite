package com.sanjeevnode.droid_rewrite.domain.usecase

import com.sanjeevnode.droid_rewrite.domain.model.AppSettings
import com.sanjeevnode.droid_rewrite.domain.model.Personality
import com.sanjeevnode.droid_rewrite.domain.model.Provider
import com.sanjeevnode.droid_rewrite.domain.repository.SettingsRepository
import com.sanjeevnode.droid_rewrite.domain.text.DefaultModelSelector

/** How a personality and the settings decide the provider and model. Shared so every use case agrees. */
internal object SetupRules {
    /** The personality's provider override, else the active provider. */
    fun provider(personality: Personality, settings: AppSettings): Provider =
        personality.providerOverride ?: settings.activeProvider

    /**
     * The model the user chose: the personality's model override, else the model selected for [provider].
     * Null means the default from the cached model list applies.
     */
    fun chosenModel(personality: Personality, settings: AppSettings, provider: Provider): String? =
        personality.modelOverride?.takeIf { it.isNotBlank() } ?: settings.selectedModels[provider]?.takeIf { it.isNotBlank() }
}

/** Stores the default model among [models] as the selected model of [provider] when it has none. */
internal suspend fun SettingsRepository.selectDefaultModelIfMissing(provider: Provider, models: List<String>) {
    val choice = DefaultModelSelector.choose(provider, models) ?: return
    update { current ->
        if (current.selectedModels[provider].isNullOrBlank()) {
            current.copy(selectedModels = current.selectedModels + (provider to choice))
        } else {
            current
        }
    }
}
