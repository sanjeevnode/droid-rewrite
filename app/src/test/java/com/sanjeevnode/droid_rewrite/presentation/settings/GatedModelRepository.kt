package com.sanjeevnode.droid_rewrite.presentation.settings

import com.sanjeevnode.droid_rewrite.domain.fakes.FakeModelRepository
import com.sanjeevnode.droid_rewrite.domain.model.Provider
import com.sanjeevnode.droid_rewrite.domain.repository.ModelRepository
import kotlinx.coroutines.CompletableDeferred

/** A [ModelRepository] whose refreshes wait for [open], so tests can see the in-between "testing" state. */
class GatedModelRepository(private val delegate: FakeModelRepository) : ModelRepository by delegate {
    private val gate = CompletableDeferred<Unit>()

    fun open() {
        gate.complete(Unit)
    }

    override suspend fun refreshModels(provider: Provider, apiKey: String): List<String> {
        gate.await()
        return delegate.refreshModels(provider, apiKey)
    }
}
