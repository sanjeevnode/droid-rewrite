package com.sanjeevnode.droid_rewrite.domain.fakes

import com.sanjeevnode.droid_rewrite.domain.model.HistoryEntry
import com.sanjeevnode.droid_rewrite.domain.repository.HistoryRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update

/** In-memory [HistoryRepository]: newest first, capped at [HistoryEntry.MAX_ENTRIES]. */
class FakeHistoryRepository : HistoryRepository {
    private val state = MutableStateFlow<List<HistoryEntry>>(emptyList())

    /** When set, [add] throws it and stores nothing. */
    var failure: Throwable? = null

    override val entries: StateFlow<List<HistoryEntry>> = state

    override suspend fun add(entry: HistoryEntry) {
        failure?.let { throw it }
        state.update { (listOf(entry) + it).take(HistoryEntry.MAX_ENTRIES) }
    }

    override suspend fun clear() {
        state.value = emptyList()
    }
}
