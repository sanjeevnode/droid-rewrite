package com.sanjeevnode.droid_rewrite.domain.usecase

import com.sanjeevnode.droid_rewrite.domain.model.AppSettings
import com.sanjeevnode.droid_rewrite.domain.model.Personality
import com.sanjeevnode.droid_rewrite.domain.model.Provider

/** How a personality and the settings decide the provider and model. Shared so every use case agrees. */
internal object SetupRules {
    /** The personality's provider override, else the active provider. */
    fun provider(personality: Personality, settings: AppSettings): Provider =
        personality.providerOverride ?: settings.activeProvider

    /**
     * The model the user chose: the personality's model override, else the model selected for [provider].
     * Null means the user has not chosen one yet. The app suggests a model but never chooses for the user.
     */
    fun chosenModel(personality: Personality, settings: AppSettings, provider: Provider): String? =
        personality.modelOverride?.takeIf { it.isNotBlank() } ?: settings.selectedModels[provider]?.takeIf { it.isNotBlank() }
}
