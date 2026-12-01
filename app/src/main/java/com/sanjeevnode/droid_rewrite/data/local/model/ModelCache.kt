package com.sanjeevnode.droid_rewrite.data.local.model

import com.sanjeevnode.droid_rewrite.domain.model.Provider

/** The last model list loaded per provider, in the order it was saved. */
data class ModelCache(val byProvider: Map<Provider, List<String>> = emptyMap())
