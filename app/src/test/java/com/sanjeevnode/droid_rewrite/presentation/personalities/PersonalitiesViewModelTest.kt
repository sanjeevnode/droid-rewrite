package com.sanjeevnode.droid_rewrite.presentation.personalities

import com.sanjeevnode.droid_rewrite.domain.fakes.FakeSettingsRepository
import com.sanjeevnode.droid_rewrite.domain.model.AppSettings
import com.sanjeevnode.droid_rewrite.domain.model.DefaultPersonalities
import com.sanjeevnode.droid_rewrite.domain.usecase.DeletePersonalityUseCase
import com.sanjeevnode.droid_rewrite.presentation.main.MainDispatcherRule
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class PersonalitiesViewModelTest {
    @get:Rule val mainDispatcher = MainDispatcherRule()

    private val settings = FakeSettingsRepository()
    private val personalities = FailingPersonalityRepository()
    private val viewModel by lazy { PersonalitiesViewModel(personalities, settings, DeletePersonalityUseCase(personalities, settings)) }
    private val state: PersonalitiesUiState get() = viewModel.uiState.value
    private val ids: List<String> get() = personalities.personalities.value.map { it.id }

    private fun TestScope.subscribe() {
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.uiState.collect {} }
    }

    @Test
    fun listsPersonalitiesWithTheActiveOne() = runTest {
        settings.update { it.copy(activePersonalityId = "starter-friendly") }
        subscribe()
        assertFalse(state.loading)
        assertEquals(DefaultPersonalities.initial, state.personalities)
        assertEquals("starter-friendly", state.activeId)
    }

    @Test
    fun anUnknownActiveIdShowsTheBuiltInAsActive() = runTest {
        settings.update { it.copy(activePersonalityId = "gone") }
        subscribe()
        assertEquals(DefaultPersonalities.PLAIN_ENGLISH_ID, state.activeId)
    }

    @Test
    fun activatingWritesSettings() = runTest {
        subscribe()
        viewModel.activate("starter-shorter")
        assertEquals("starter-shorter", settings.current.activePersonalityId)
        assertEquals("starter-shorter", state.activeId)
    }

    @Test
    fun reorderPersistsTheNewOrder() = runTest {
        subscribe()
        val reversed = ids.reversed()
        viewModel.reorder(reversed)
        assertEquals(reversed, ids)
        assertEquals(reversed, state.personalities.map { it.id })
    }

    @Test
    fun aFailedWriteIsReportedAndChangesNothing() = runTest {
        subscribe()
        val start = ids
        personalities.failWrites = true

        viewModel.reorder(start.reversed())
        assertEquals(PersonalitiesEffect.WriteFailed, viewModel.effects.first())
        viewModel.duplicate(start.first())
        assertEquals(PersonalitiesEffect.WriteFailed, viewModel.effects.first())
        viewModel.requestDelete("starter-shorter")
        viewModel.confirm()
        assertEquals(PersonalitiesEffect.WriteFailed, viewModel.effects.first())

        assertEquals(start, ids)
        assertEquals(start, state.personalities.map { it.id })
        assertNull(state.confirmation)
    }

    @Test
    fun moveUpAndDownPersistAndStopAtTheEnds() = runTest {
        subscribe()
        val start = ids
        viewModel.moveDown(start[0])
        assertEquals(listOf(start[1], start[0]) + start.drop(2), ids)
        viewModel.moveUp(start[0])
        assertEquals(start, ids)

        viewModel.moveUp(start.first())
        viewModel.moveDown(start.last())
        assertEquals(start, ids)
    }

    @Test
    fun duplicateAddsACopyAfterTheOriginal() = runTest {
        subscribe()
        viewModel.duplicate("starter-professional")
        val list = state.personalities
        val index = list.indexOfFirst { it.id == "starter-professional" }
        assertEquals("Professional copy", list[index + 1].name)
    }

    @Test
    fun deletingAsksFirst() = runTest {
        subscribe()
        viewModel.requestDelete("starter-shorter")
        val pending = state.confirmation as PersonalityConfirmation.Delete
        assertEquals("starter-shorter", pending.personality.id)
        assertTrue("starter-shorter" in ids)

        viewModel.dismissConfirmation()
        assertNull(state.confirmation)
        assertTrue("starter-shorter" in ids)

        viewModel.requestDelete("starter-shorter")
        viewModel.confirm()
        assertFalse("starter-shorter" in ids)
        assertNull(state.confirmation)
    }

    @Test
    fun deletingTheActivePersonalityMakesTheBuiltInActive() = runTest {
        settings.update { AppSettings(activePersonalityId = "starter-fix-grammar") }
        subscribe()
        viewModel.requestDelete("starter-fix-grammar")
        viewModel.confirm()
        assertEquals(DefaultPersonalities.PLAIN_ENGLISH_ID, settings.current.activePersonalityId)
        assertEquals(DefaultPersonalities.PLAIN_ENGLISH_ID, state.activeId)
    }

    @Test
    fun theBuiltInCannotBeDeleted() = runTest {
        subscribe()
        viewModel.requestDelete(DefaultPersonalities.PLAIN_ENGLISH_ID)
        assertNull(state.confirmation)
    }

    @Test
    fun resetRestoresTheBuiltInAfterConfirming() = runTest {
        personalities.upsert(DefaultPersonalities.plainEnglish.copy(name = "Mine", prompt = "Be terse."))
        subscribe()

        viewModel.requestReset("starter-shorter")
        assertNull(state.confirmation)

        viewModel.requestReset(DefaultPersonalities.PLAIN_ENGLISH_ID)
        assertTrue(state.confirmation is PersonalityConfirmation.Reset)
        viewModel.confirm()

        assertEquals(DefaultPersonalities.plainEnglish, personalities.get(DefaultPersonalities.PLAIN_ENGLISH_ID))
    }
}
