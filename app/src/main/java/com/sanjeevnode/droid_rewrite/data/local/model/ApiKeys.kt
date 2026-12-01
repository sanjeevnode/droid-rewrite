package com.sanjeevnode.droid_rewrite.data.local.model

import com.sanjeevnode.droid_rewrite.domain.model.Provider

/** The saved API key per provider, as stored in the encrypted keys store. Values are trimmed and never blank. */
data class ApiKeys(val byProvider: Map<Provider, String> = emptyMap()) {
    /** Deliberately hides the keys so they can never end up in a log or an exception message. */
    override fun toString(): String = "ApiKeys(providers=${byProvider.keys})"
}
