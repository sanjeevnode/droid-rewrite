package com.sanjeevnode.droid_rewrite.data.repository

import com.sanjeevnode.droid_rewrite.data.local.softwareCipher
import com.sanjeevnode.droid_rewrite.data.local.testStores
import com.sanjeevnode.droid_rewrite.domain.model.DefaultPersonalities
import com.sanjeevnode.droid_rewrite.domain.model.DefaultPersonalities.PLAIN_ENGLISH_ID
import com.sanjeevnode.droid_rewrite.domain.model.Personality
import com.sanjeevnode.droid_rewrite.domain.model.Provider
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class PersonalityRepositoryImplTest {
    @get:Rule val tmp = TemporaryFolder()

    private val initialIds = DefaultPersonalities.initial.map { it.id }
    private val custom = Personality(id = "custom-1", name = "Legal", icon = "gavel", prompt = "Be formal.")

    private var nextId = 0
    private fun TestScope.repository() = PersonalityRepositoryImpl(testStores(tmp.newFolder()).personalities) { "new-${++nextId}" }

    private suspend fun PersonalityRepositoryImpl.ids() = personalities.first().map { it.id }

    @Test
    fun firstRunIsSeededWithTheInitialSet() = runTest {
        assertEquals(DefaultPersonalities.initial, repository().personalities.first())
    }

    @Test
    fun getFindsByIdOrReturnsNull() = runTest {
        val repository = repository()
        assertEquals(DefaultPersonalities.plainEnglish, repository.get(PLAIN_ENGLISH_ID))
        assertNull(repository.get("missing"))
    }

    @Test
    fun upsertAppendsANewPersonality() = runTest {
        val repository = repository()
        repository.upsert(custom)
        assertEquals(initialIds + custom.id, repository.ids())
        assertEquals(custom, repository.get(custom.id))
    }

    @Test
    fun upsertReplacesInPlace() = runTest {
        val repository = repository()
        val edited = DefaultPersonalities.starters[1].copy(name = "Chatty", providerOverride = Provider.OPENAI, modelOverride = "openai-model-a")
        repository.upsert(edited)
        assertEquals(initialIds, repository.ids())
        assertEquals(edited, repository.personalities.first()[2])
    }

    @Test
    fun editingTheBuiltInKeepsItBuiltIn() = runTest {
        val repository = repository()
        repository.upsert(DefaultPersonalities.plainEnglish.copy(prompt = "Mine", builtIn = false))
        val builtIn = repository.get(PLAIN_ENGLISH_ID)
        assertEquals("Mine", builtIn?.prompt)
        assertEquals(true, builtIn?.builtIn)
    }

    @Test
    fun onlyTheBuiltInIdCanBeBuiltIn() = runTest {
        val repository = repository()
        repository.upsert(custom.copy(builtIn = true))
        assertEquals(false, repository.get(custom.id)?.builtIn)
        assertTrue(repository.delete(custom.id))
    }

    @Test
    fun duplicateInsertsACopyRightAfterTheOriginal() = runTest {
        val repository = repository()
        val original = DefaultPersonalities.starters[0]
        val copy = repository.duplicate(original.id)
        assertEquals(original.copy(id = "new-1", name = "${original.name} copy"), copy)
        assertEquals(listOf(initialIds[0], initialIds[1], "new-1") + initialIds.drop(2), repository.ids())
        assertEquals(copy, repository.get("new-1"))
    }

    @Test
    fun duplicatingTheBuiltInMakesAnOrdinaryPersonality() = runTest {
        val repository = repository()
        val copy = repository.duplicate(PLAIN_ENGLISH_ID)
        assertEquals("Plain English (STE) copy", copy?.name)
        assertEquals(false, copy?.builtIn)
        assertEquals(DefaultPersonalities.plainEnglish.prompt, copy?.prompt)
        assertEquals(listOf(PLAIN_ENGLISH_ID, "new-1"), repository.ids().take(2))
        assertTrue(repository.delete("new-1"))
    }

    @Test
    fun duplicateOfAnUnknownIdReturnsNullAndChangesNothing() = runTest {
        val repository = repository()
        assertNull(repository.duplicate("missing"))
        assertEquals(initialIds, repository.ids())
    }

    @Test
    fun theBuiltInCannotBeDeleted() = runTest {
        val repository = repository()
        assertFalse(repository.delete(PLAIN_ENGLISH_ID))
        assertEquals(DefaultPersonalities.initial, repository.personalities.first())
    }

    @Test
    fun deleteRemovesAStarter() = runTest {
        val repository = repository()
        val starter = DefaultPersonalities.starters[2].id
        assertTrue(repository.delete(starter))
        assertEquals(initialIds - starter, repository.ids())
        assertFalse(repository.delete(starter))
    }

    @Test
    fun deletingEverythingElseLeavesTheBuiltIn() = runTest {
        val repository = repository()
        DefaultPersonalities.starters.forEach { repository.delete(it.id) }
        assertEquals(listOf(DefaultPersonalities.plainEnglish), repository.personalities.first())
    }

    @Test
    fun reorderAppliesTheNewOrder() = runTest {
        val repository = repository()
        val reversed = initialIds.reversed()
        repository.reorder(reversed)
        assertEquals(reversed, repository.ids())
    }

    @Test
    fun reorderKeepsUnlistedIdsAtTheEndInTheirOrderAndIgnoresUnknownOnes() = runTest {
        val repository = repository()
        repository.upsert(custom)
        repository.reorder(listOf(custom.id, "missing", initialIds[3], custom.id))
        assertEquals(listOf(custom.id, initialIds[3]) + initialIds.filterNot { it == initialIds[3] }, repository.ids())
    }

    @Test
    fun resetBuiltInRestoresTheDefaultAndKeepsItsPosition() = runTest {
        val repository = repository()
        repository.upsert(
            DefaultPersonalities.plainEnglish.copy(
                name = "Mine",
                icon = "bolt",
                prompt = "Edited",
                providerOverride = Provider.ANTHROPIC,
                modelOverride = "anthropic-model-a",
            ),
        )
        repository.reorder(initialIds.drop(1) + PLAIN_ENGLISH_ID)
        repository.resetBuiltIn()
        val list = repository.personalities.first()
        assertEquals(DefaultPersonalities.plainEnglish, list.last())
        assertEquals(initialIds.drop(1), list.dropLast(1).map { it.id })
    }

    @Test
    fun builtInIsRestoredFirstWhenMissingFromTheStore() = runTest {
        val stores = testStores(tmp.newFolder())
        stores.personalities.updateData { DefaultPersonalities.starters + custom }
        val repository = PersonalityRepositoryImpl(stores.personalities)
        assertEquals(listOf(DefaultPersonalities.plainEnglish) + DefaultPersonalities.starters + custom, repository.personalities.first())
    }

    @Test
    fun builtInIsRestoredWhenTheStoredListIsEmpty() = runTest {
        val stores = testStores(tmp.newFolder())
        stores.personalities.updateData { emptyList() }
        val repository = PersonalityRepositoryImpl(stores.personalities)
        assertEquals(listOf(DefaultPersonalities.plainEnglish), repository.personalities.first())
        repository.upsert(custom)
        assertEquals(listOf(DefaultPersonalities.plainEnglish, custom), stores.personalities.data.first())
    }

    @Test
    fun duplicateIdsInTheStoreAreCollapsedFirstWins() = runTest {
        val stores = testStores(tmp.newFolder())
        stores.personalities.updateData { listOf(DefaultPersonalities.plainEnglish, custom, custom.copy(name = "Shadow")) }
        val repository = PersonalityRepositoryImpl(stores.personalities)
        assertEquals(listOf(DefaultPersonalities.plainEnglish, custom), repository.personalities.first())
    }

    @Test
    fun changesSurviveReopening() = runTest {
        val directory = tmp.newFolder()
        val cipher = softwareCipher()
        val first = PersonalityRepositoryImpl(testStores(directory, cipher).personalities)
        first.upsert(custom)
        first.delete(DefaultPersonalities.starters[0].id)
        val copy = tmp.newFolder().also { directory.copyRecursively(it, overwrite = true) }
        val reopened = PersonalityRepositoryImpl(testStores(copy, cipher).personalities)
        assertEquals(first.personalities.first(), reopened.personalities.first())
    }
}
