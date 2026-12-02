package com.sanjeevnode.droid_rewrite.domain.repository

import com.sanjeevnode.droid_rewrite.domain.model.HistoryEntry
import kotlinx.coroutines.flow.Flow

interface HistoryRepository {
    /** Newest first, at most HistoryEntry.MAX_ENTRIES. */
    val entries: Flow<List<HistoryEntry>>

    /** Adds [entry] at the top and drops the oldest beyond HistoryEntry.MAX_ENTRIES. */
    suspend fun add(entry: HistoryEntry)

    suspend fun clear()
}
