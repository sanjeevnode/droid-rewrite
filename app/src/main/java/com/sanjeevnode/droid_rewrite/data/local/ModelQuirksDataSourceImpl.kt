package com.sanjeevnode.droid_rewrite.data.local

import androidx.datastore.core.DataStore
import com.sanjeevnode.droid_rewrite.data.local.model.ModelQuirks
import kotlinx.coroutines.flow.first

/** [ModelQuirksDataSource] backed by the encrypted quirks store. */
class ModelQuirksDataSourceImpl(private val store: DataStore<ModelQuirks>) : ModelQuirksDataSource {

    override suspend fun rejectsThinkingBudget(model: String): Boolean =
        model in store.data.first().rejectsThinkingBudget

    override suspend fun markRejectsThinkingBudget(model: String) {
        store.updateData { quirks ->
            if (model in quirks.rejectsThinkingBudget) quirks else quirks.copy(rejectsThinkingBudget = quirks.rejectsThinkingBudget + model)
        }
    }
}
