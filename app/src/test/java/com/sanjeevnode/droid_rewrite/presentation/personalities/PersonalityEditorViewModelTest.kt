package com.sanjeevnode.droid_rewrite.presentation.personalities

import androidx.lifecycle.SavedStateHandle
import com.sanjeevnode.droid_rewrite.domain.fakes.FakeApiKeyRepository
import com.sanjeevnode.droid_rewrite.domain.fakes.FakeHistoryRepository
import com.sanjeevnode.droid_rewrite.domain.fakes.FakeModelRepository
import com.sanjeevnode.droid_rewrite.domain.fakes.FakeRewriteRepository
import com.sanjeevnode.droid_rewrite.domain.fakes.FakeSettingsRepository
import com.sanjeevnode.droid_rewrite.domain.model.AppSettings
import com.sanjeevnode.droid_rewrite.domain.model.DefaultPersonalities
import com.sanjeevnode.droid_rewrite.domain.model.Personality
import com.sanjeevnode.droid_rewrite.domain.model.Provider
import com.sanjeevnode.droid_rewrite.domain.model.RewriteError
import com.sanjeevnode.droid_rewrite.domain.repository.ModelRepository
import com.sanjeevnode.droid_rewrite.domain.usecase.RefreshModelsUseCase
import com.sanjeevnode.droid_rewrite.domain.usecase.RewriteTextUseCase
import com.sanjeevnode.droid_rewrite.presentation.main.MainDispatcherRule
import com.sanjeevnode.droid_rewrite.presentation.settings.PerCallGatedModelRepository
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class PersonalityEditorViewModelTest {
    @get:Rule val mainDispatcher = MainDispatcherRule()

    private val settings = FakeSettingsRepository(AppSettings(selectedModels = mapOf(Provider.GEMINI to "gemini-3.8-flash")))
    private val personalities = FailingPersonalityRepository()
    private val keys = FakeApiKeyRepository()
    private val models = FakeModelRepository()
    private val rewrite = FakeRewriteRepository()
    private val history = FakeHistoryRepository()

    private fun editor(
        id: String?,
        savedState: SavedStateHandle = SavedStateHandle(),
        modelRepository: ModelRepository = models,
    ) = PersonalityEditorViewModel(
        personalityId = id,
        personalities = personalities,
        models = modelRepository,
        refreshModelsUseCase = RefreshModelsUseCase(keys, modelRepository),
        rewriteText = RewriteTextUseCase(settings, personalities, keys, rewrite, history),
        savedState = savedState,
        newId = { "new-id" },
    )

    @Test
    fun aNewPersonalityCanBeSavedOnceItHasANameAndPrompt() = runTest {
        val vm = editor(null)
        assertTrue(vm.uiState.value.isNew)
        assertFalse(vm.uiState.value.canSave)

        vm.setName("Shout")
        assertFalse(vm.uiState.value.canSave)
        vm.setPrompt("Rewrite in capitals.")
        vm.setIcon("campaign")
        assertTrue(vm.uiState.value.canSave)

        vm.save()

        assertEquals(EditorEffect.Close, vm.effects.first())
        assertEquals(Personality("new-id", "Shout", "campaign", "Rewrite in capitals."), personalities.get("new-id"))
        assertEquals("new-id", personalities.personalities.value.last().id)
    }

    @Test
    fun editingReplacesThePersonalityInPlace() = runTest {
        val vm = editor("starter-shorter")
        val state = vm.uiState.value
        assertFalse(state.isNew)
        assertFalse(state.builtIn)
        assertEquals("Shorter", state.draft.name)
        assertFalse(state.hasChanges)

        vm.setName("Much shorter")
        vm.save()

        assertEquals(EditorEffect.Close, vm.effects.first())
        val ids = personalities.personalities.value.map { it.id }
        assertEquals(DefaultPersonalities.initial.map { it.id }, ids)
        assertEquals("Much shorter", personalities.get("starter-shorter")?.name)
    }

    @Test
    fun aFailedSaveKeepsTheEditorOpenWithTheDraft() = runTest {
        val vm = editor("starter-shorter")
        vm.setName("Much shorter")
        personalities.failWrites = true

        vm.save()

        val state = vm.uiState.value
        assertTrue(state.writeFailed)
        assertFalse(state.saving)
        assertTrue(state.canSave)
        assertTrue(state.hasChanges)
        assertEquals("Much shorter", state.draft.name)
        assertEquals(EditorEffect.WriteFailed, vm.effects.first())
        assertEquals("Shorter", personalities.get("starter-shorter")?.name)

        vm.setName("Much shorter!")
        assertFalse(vm.uiState.value.writeFailed)

        personalities.failWrites = false
        vm.save()
        assertEquals(EditorEffect.Close, vm.effects.first())
        assertEquals("Much shorter!", personalities.get("starter-shorter")?.name)
    }

    @Test
    fun aFailedResetKeepsTheDraft() = runTest {
        val vm = editor(DefaultPersonalities.PLAIN_ENGLISH_ID)
        vm.setName("Mine")
        personalities.failWrites = true

        vm.resetToDefault()

        assertTrue(vm.uiState.value.writeFailed)
        assertEquals("Mine", vm.uiState.value.draft.name)
        assertEquals(EditorEffect.WriteFailed, vm.effects.first())
    }

    @Test
    fun theDraftSurvivesTheProcessBeingStopped() = runTest {
        val savedState = SavedStateHandle()
        val before = editor("starter-shorter", savedState)
        before.setName("Tiny")
        before.setPrompt("One line only.")
        before.setProvider(Provider.ANTHROPIC)
        before.setModel("claude-haiku-5-5")

        // A new ViewModel over the same saved state is what Android builds after it restores the process.
        val after = editor("starter-shorter", savedState)

        val state = after.uiState.value
        assertEquals(EditorDraft("Tiny", before.uiState.value.draft.icon, "One line only.", Provider.ANTHROPIC, "claude-haiku-5-5"), state.draft)
        assertEquals(EditorDraft.from(DefaultPersonalities.starters[2]), state.baseline)
        assertTrue(state.hasChanges)
    }

    @Test
    fun aFreshEditorStartsFromTheSavedPersonality() = runTest {
        val state = editor("starter-shorter", SavedStateHandle()).uiState.value
        assertEquals(EditorDraft.from(DefaultPersonalities.starters[2]), state.draft)
        assertFalse(state.hasChanges)
    }

    @Test
    fun theBuiltInStaysBuiltInWhenSaved() = runTest {
        val vm = editor(DefaultPersonalities.PLAIN_ENGLISH_ID)
        assertTrue(vm.uiState.value.builtIn)
        vm.setPrompt("Plain words only.")
        vm.save()
        val saved = personalities.get(DefaultPersonalities.PLAIN_ENGLISH_ID)
        assertEquals(true, saved?.builtIn)
        assertEquals("Plain words only.", saved?.prompt)
    }

    @Test
    fun anUnknownIdOpensANewPersonality() = runTest {
        val vm = editor("deleted-meanwhile")
        assertTrue(vm.uiState.value.isNew)
    }

    @Test
    fun nameIsCappedAtFortyCharacters() = runTest {
        val vm = editor(null)
        vm.setName("x".repeat(60))
        assertEquals(EditorDraft.MAX_NAME_LENGTH, vm.uiState.value.draft.name.length)
    }

    @Test
    fun invalidDraftsAreNotSaved() = runTest {
        val vm = editor("starter-shorter")
        vm.setPrompt("   ")
        assertFalse(vm.uiState.value.canSave)
        vm.save()
        assertEquals(DefaultPersonalities.starters[2], personalities.get("starter-shorter"))
    }

    @Test
    fun choosingAProviderSuggestsAModelWithoutPickingItAndUseGlobalClearsBoth() = runTest {
        models.setCached(Provider.OPENAI, listOf("gpt-6.2-astra", "gpt-6.2-luna"))
        val vm = editor("starter-friendly")

        vm.setProvider(Provider.OPENAI)
        assertEquals(Provider.OPENAI, vm.uiState.value.draft.providerOverride)
        assertNull(vm.uiState.value.draft.modelOverride)
        assertEquals("gpt-6.2-luna", vm.uiState.value.suggestedModel)
        assertEquals(listOf("gpt-6.2-astra", "gpt-6.2-luna"), vm.uiState.value.models)
        assertFalse(vm.uiState.value.canSave)
        assertTrue(models.refreshes.isEmpty())

        vm.setModel("gpt-6.2-luna")
        assertTrue(vm.uiState.value.canSave)

        vm.setProvider(Provider.ANTHROPIC)
        assertNull(vm.uiState.value.draft.modelOverride)
        assertNull(vm.uiState.value.suggestedModel)

        vm.setProvider(null)
        assertNull(vm.uiState.value.draft.providerOverride)
        assertNull(vm.uiState.value.draft.modelOverride)
        assertFalse(vm.uiState.value.hasChanges)
    }

    @Test
    fun aProviderWithoutAModelBlocksSaving() = runTest {
        val vm = editor("starter-friendly")
        vm.setProvider(Provider.ANTHROPIC)
        assertNull(vm.uiState.value.draft.modelOverride)
        assertFalse(vm.uiState.value.canSave)

        vm.setModel("claude-opus-5-5")
        assertTrue(vm.uiState.value.canSave)
        vm.save()
        val saved = personalities.get("starter-friendly")
        assertEquals(Provider.ANTHROPIC, saved?.providerOverride)
        assertEquals("claude-opus-5-5", saved?.modelOverride)
    }

    @Test
    fun aModelNeedsAProvider() = runTest {
        val vm = editor("starter-friendly")
        vm.setModel("gpt-6.2-astra")
        assertNull(vm.uiState.value.draft.modelOverride)
    }

    @Test
    fun refreshingLoadsModelsForTheOverrideProvider() = runTest {
        keys.setKey(Provider.ANTHROPIC, "key")
        models.remote = mapOf(Provider.ANTHROPIC to listOf("claude-opus-5-5"))
        val vm = editor("starter-friendly")
        vm.setProvider(Provider.ANTHROPIC)

        vm.refreshModels()

        assertEquals(listOf("claude-opus-5-5"), vm.uiState.value.models)
        assertNull(vm.uiState.value.draft.modelOverride)
        assertEquals("claude-opus-5-5", vm.uiState.value.suggestedModel)
        assertFalse(vm.uiState.value.modelsLoading)
    }

    @Test
    fun aProviderWithoutACachedListLoadsItsModels() = runTest {
        keys.setKey(Provider.GEMINI, "key")
        models.remote = mapOf(Provider.GEMINI to listOf("gemini-3.8-flash"))
        val vm = editor("starter-friendly")

        vm.setProvider(Provider.GEMINI)

        assertEquals(listOf(Provider.GEMINI to "key"), models.refreshes)
        assertEquals(listOf("gemini-3.8-flash"), vm.uiState.value.models)
        assertNull(vm.uiState.value.draft.modelOverride)
    }

    @Test
    fun switchingProviderWhileAListLoadsLoadsTheNewOneAndKeepsEachFailureWithItsProvider() = runTest {
        keys.setKey(Provider.OPENAI, "sk-key")
        keys.setKey(Provider.ANTHROPIC, "sk-ant-key")
        models.remote = mapOf(Provider.ANTHROPIC to listOf("claude-haiku-5-5"))
        val gated = PerCallGatedModelRepository(models)
        val vm = editor("starter-friendly", modelRepository = gated)

        vm.setProvider(Provider.OPENAI)
        vm.setProvider(Provider.ANTHROPIC)
        assertTrue(vm.uiState.value.modelsLoading)

        gated.open(1)
        gated.fail(0, RewriteError.Network(Provider.OPENAI, "reset"))

        val state = vm.uiState.value
        assertEquals(listOf("claude-haiku-5-5"), state.models)
        assertFalse(state.modelsLoading)
        // OpenAI's failure belongs to OpenAI: it is not shown under Anthropic's list.
        assertNull(state.modelLoadError)
        assertEquals(ModelLoadFailure(RewriteError.Network(Provider.OPENAI, "reset")), state.modelLoadErrors[Provider.OPENAI])
    }

    @Test
    fun aFailedRefreshIsReported() = runTest {
        val vm = editor("starter-friendly")
        vm.setProvider(Provider.OPENAI)
        vm.refreshModels()
        assertEquals(ModelLoadFailure(RewriteError.MissingKey(Provider.OPENAI)), vm.uiState.value.modelLoadError)
    }

    @Test
    fun testOnSampleRunsTheUnsavedDraft() = runTest {
        keys.setKey(Provider.GEMINI, "key")
        rewrite.deltas = listOf("Short ", "and clear.")
        val vm = editor("starter-shorter")
        vm.setPrompt("Be very brief.")

        vm.testOnSample("A long sample.")

        val test = vm.uiState.value.test as SampleTest.Done
        assertEquals("Short and clear.", test.text)
        assertNotNull(test.modelName)
        assertEquals(EditorEffect.TestFinished(success = true), vm.effects.first())
        val request = rewrite.requests.single()
        assertEquals("Be very brief.", request.systemPrompt)
        assertEquals("A long sample.", request.text)
        assertEquals("gemini-3.8-flash", request.model)
        assertTrue(history.entries.value.isEmpty())
        assertEquals(DefaultPersonalities.starters[2], personalities.get("starter-shorter"))
    }

    @Test
    fun testOnSampleUsesTheDraftOverride() = runTest {
        keys.setKey(Provider.ANTHROPIC, "key")
        val vm = editor(null)
        vm.setPrompt("Be brief.")
        vm.setProvider(Provider.ANTHROPIC)
        vm.setModel("claude-opus-5-5")

        vm.testOnSample("Sample.")

        assertEquals(Provider.ANTHROPIC, rewrite.requests.single().provider)
        assertEquals("claude-opus-5-5", rewrite.requests.single().model)
    }

    @Test
    fun testOnSampleShowsTheError() = runTest {
        val vm = editor("starter-shorter")
        vm.testOnSample("Sample.")
        assertEquals(SampleTest.Failed(RewriteError.MissingKey(Provider.GEMINI)), vm.uiState.value.test)
        assertEquals(EditorEffect.TestFinished(success = false), vm.effects.first())

        keys.setKey(Provider.GEMINI, "key")
        rewrite.failure = RewriteError.Overloaded(Provider.GEMINI, "gemini-3.8-flash", "busy", 503)
        vm.testOnSample("Sample.")
        assertEquals(SampleTest.Failed(RewriteError.Overloaded(Provider.GEMINI, "gemini-3.8-flash", "busy", 503)), vm.uiState.value.test)
    }

    @Test
    fun testNeedsAPrompt() = runTest {
        val vm = editor(null)
        assertFalse(vm.uiState.value.canTest)
        vm.testOnSample("Sample.")
        assertEquals(SampleTest.Idle, vm.uiState.value.test)
        assertTrue(rewrite.requests.isEmpty())
    }

    @Test
    fun detectsUnsavedChanges() = runTest {
        val vm = editor("starter-professional")
        assertFalse(vm.uiState.value.hasChanges)
        vm.setIcon("mail")
        assertTrue(vm.uiState.value.hasChanges)
        vm.setIcon("work")
        assertFalse(vm.uiState.value.hasChanges)

        val fresh = editor(null)
        assertFalse(fresh.uiState.value.hasChanges)
        fresh.setName("A")
        assertTrue(fresh.uiState.value.hasChanges)
    }

    @Test
    fun resetToDefaultRestoresTheBuiltIn() = runTest {
        personalities.upsert(DefaultPersonalities.plainEnglish.copy(name = "Mine", prompt = "Be terse."))
        val vm = editor(DefaultPersonalities.PLAIN_ENGLISH_ID)
        assertEquals("Mine", vm.uiState.value.draft.name)
        vm.setName("Mine again")

        vm.resetToDefault()

        assertEquals(EditorDraft.from(DefaultPersonalities.plainEnglish), vm.uiState.value.draft)
        assertFalse(vm.uiState.value.hasChanges)
        assertEquals(DefaultPersonalities.plainEnglish, personalities.get(DefaultPersonalities.PLAIN_ENGLISH_ID))
    }

    @Test
    fun onlyTheBuiltInCanBeReset() = runTest {
        val vm = editor("starter-shorter")
        vm.setName("Changed")
        vm.resetToDefault()
        assertEquals("Changed", vm.uiState.value.draft.name)
    }
}
