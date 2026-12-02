package com.sanjeevnode.droid_rewrite.domain.usecase

import com.sanjeevnode.droid_rewrite.domain.model.Personality
import com.sanjeevnode.droid_rewrite.domain.model.Provider

/** The provider, model and personality the next rewrite will use, as shown on the home screen. */
data class ActiveSetup(
    val provider: Provider,
    /** The model the user chose for the next rewrite, or null when they have not chosen one yet. */
    val model: String?,
    /** A human name for [model], such as "Gemini 3.5 Flash", or null when [model] is null. */
    val modelDisplayName: String?,
    val personality: Personality,
    /** True when [provider] has a saved API key. */
    val hasKey: Boolean,
    /**
     * The model the app suggests for [provider] (the cheapest current one in its cached list), or null when no
     * list is cached. Only shown as a suggestion: the user decides.
     */
    val suggestedModel: String? = null,
)
