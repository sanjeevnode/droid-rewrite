package com.sanjeevnode.droid_rewrite.data.repository

import com.sanjeevnode.droid_rewrite.data.local.testStores
import com.sanjeevnode.droid_rewrite.domain.model.HistoryEntry
import com.sanjeevnode.droid_rewrite.domain.model.Provider
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class HistoryRepositoryImplTest {
    @get:Rule val tmp = TemporaryFolder()

    private fun entry(n: Int) =
        HistoryEntry("id-$n", "original $n", "result $n", "Shorter", "content_cut", Provider.GEMINI, "gemini-model-a", n.toLong())

    @Test
    fun emptyOnFirstRun() = runTest {
        assertEquals(emptyList<HistoryEntry>(), HistoryRepositoryImpl(testStores(tmp.newFolder()).history).entries.first())
    }

    @Test
    fun newestFirst() = runTest {
        val repository = HistoryRepositoryImpl(testStores(tmp.newFolder()).history)
        repository.add(entry(1))
        repository.add(entry(2))
        repository.add(entry(3))
        assertEquals(listOf(entry(3), entry(2), entry(1)), repository.entries.first())
    }

    @Test
    fun keepsAtMostMaxEntriesDroppingTheOldest() = runTest {
        val repository = HistoryRepositoryImpl(testStores(tmp.newFolder()).history)
        val total = HistoryEntry.MAX_ENTRIES + 5
        (1..total).forEach { repository.add(entry(it)) }
        val entries = repository.entries.first()
        assertEquals(HistoryEntry.MAX_ENTRIES, entries.size)
        assertEquals(entry(total), entries.first())
        assertEquals(entry(total - HistoryEntry.MAX_ENTRIES + 1), entries.last())
    }

    @Test
    fun sameIdReplacesAndMovesToTop() = runTest {
        val repository = HistoryRepositoryImpl(testStores(tmp.newFolder()).history)
        repository.add(entry(1))
        repository.add(entry(2))
        val edited = entry(1).copy(result = "edited")
        repository.add(edited)
        assertEquals(listOf(edited, entry(2)), repository.entries.first())
    }

    @Test
    fun clearRemovesEverything() = runTest {
        val repository = HistoryRepositoryImpl(testStores(tmp.newFolder()).history)
        repository.add(entry(1))
        repository.add(entry(2))
        repository.clear()
        assertEquals(emptyList<HistoryEntry>(), repository.entries.first())
    }

    @Test
    fun oversizedStoredListIsCappedOnRead() = runTest {
        val stores = testStores(tmp.newFolder())
        stores.history.updateData { (1..30).map(::entry) }
        assertEquals(HistoryEntry.MAX_ENTRIES, HistoryRepositoryImpl(stores.history).entries.first().size)
    }
}
