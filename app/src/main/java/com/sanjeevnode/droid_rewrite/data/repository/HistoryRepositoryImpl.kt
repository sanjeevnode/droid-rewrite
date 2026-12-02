package com.sanjeevnode.droid_rewrite.data.repository

import androidx.datastore.core.DataStore
import com.sanjeevnode.droid_rewrite.domain.model.HistoryEntry
import com.sanjeevnode.droid_rewrite.domain.repository.HistoryRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/**
 * [HistoryRepository] backed by the encrypted history store. Order is insertion order, newest first.
 * Whether history is enabled is a setting checked by the caller, not here.
 */
class HistoryRepositoryImpl(private val store: DataStore<List<HistoryEntry>>) : HistoryRepository {

    override val entries: Flow<List<HistoryEntry>> = store.data.map { it.take(HistoryEntry.MAX_ENTRIES) }

    /** An entry with the same id as an existing one replaces it and moves to the top. */
    override suspend fun add(entry: HistoryEntry) {
        store.updateData { current ->
            (listOf(entry) + current.filterNot { it.id == entry.id }).take(HistoryEntry.MAX_ENTRIES)
        }
    }

    override suspend fun clear() {
        store.updateData { emptyList() }
    }
}
