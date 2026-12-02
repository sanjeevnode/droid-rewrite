package com.sanjeevnode.droid_rewrite.presentation.settings

import com.sanjeevnode.droid_rewrite.domain.fakes.FakeModelRepository
import com.sanjeevnode.droid_rewrite.domain.model.Provider
import com.sanjeevnode.droid_rewrite.domain.repository.ModelRepository
import kotlinx.coroutines.CompletableDeferred

/** A [ModelRepository] whose every refresh waits for its own gate, so tests can finish refreshes in any order. */
class PerCallGatedModelRepository(private val delegate: FakeModelRepository) : ModelRepository by delegate {
    private val gates = mutableListOf<CompletableDeferred<Unit>>()

    /** Lets the refresh started [index]th (from 0) finish. */
    fun open(index: Int) {
        gate(index).complete(Unit)
    }

    /** Makes the refresh started [index]th (from 0) fail with [failure]. */
    fun fail(index: Int, failure: Throwable) {
        gate(index).completeExceptionally(failure)
    }

    private fun gate(index: Int): CompletableDeferred<Unit> {
        while (gates.size <= index) gates += CompletableDeferred<Unit>()
        return gates[index]
    }

    private var calls = 0

    override suspend fun refreshModels(provider: Provider, apiKey: String): List<String> {
        gate(calls++).await()
        return delegate.refreshModels(provider, apiKey)
    }
}
