package com.sanjeevnode.droid_rewrite.presentation.settings

import com.sanjeevnode.droid_rewrite.domain.fakes.FakeModelRepository
import com.sanjeevnode.droid_rewrite.domain.model.Provider
import com.sanjeevnode.droid_rewrite.domain.repository.ModelRepository
import kotlinx.coroutines.CompletableDeferred

/** A [ModelRepository] whose first refresh waits for [open]; later refreshes run at once. */
class FirstCallGatedModelRepository(private val delegate: FakeModelRepository) : ModelRepository by delegate {
    private val gate = CompletableDeferred<Unit>()

    /** How many refreshes were started, including one still waiting. */
    var calls = 0
        private set

    fun open() {
        gate.complete(Unit)
    }

    override suspend fun refreshModels(provider: Provider, apiKey: String): List<String> {
        if (calls++ == 0) gate.await()
        return delegate.refreshModels(provider, apiKey)
    }
}
