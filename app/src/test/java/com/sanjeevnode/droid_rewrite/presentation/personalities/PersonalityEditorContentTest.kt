package com.sanjeevnode.droid_rewrite.presentation.personalities

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.test.core.app.ApplicationProvider
import com.sanjeevnode.droid_rewrite.R
import com.sanjeevnode.droid_rewrite.domain.fakes.FakeApiKeyRepository
import com.sanjeevnode.droid_rewrite.domain.fakes.FakeHistoryRepository
import com.sanjeevnode.droid_rewrite.domain.fakes.FakeModelRepository
import com.sanjeevnode.droid_rewrite.domain.fakes.FakePersonalityRepository
import com.sanjeevnode.droid_rewrite.domain.fakes.FakeRewriteRepository
import com.sanjeevnode.droid_rewrite.domain.fakes.FakeSettingsRepository
import com.sanjeevnode.droid_rewrite.domain.model.DefaultPersonalities
import com.sanjeevnode.droid_rewrite.domain.model.Provider
import com.sanjeevnode.droid_rewrite.domain.usecase.RefreshModelsUseCase
import com.sanjeevnode.droid_rewrite.domain.usecase.RewriteTextUseCase
import com.sanjeevnode.droid_rewrite.presentation.settings.GatedModelRepository
import com.sanjeevnode.droid_rewrite.presentation.theme.RewriteTheme
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class PersonalityEditorContentTest {
    @get:Rule val compose = createComposeRule()

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val settings = FakeSettingsRepository()
    private val personalities = FakePersonalityRepository()
    private val keys = FakeApiKeyRepository()
    private val models = FakeModelRepository(cached = mapOf(Provider.ANTHROPIC to listOf("claude-haiku-5-5", "claude-sonnet-5-5")))
    private var closed = 0

    private fun setEditor(id: String?) {
        val viewModel = PersonalityEditorViewModel(
            personalityId = id,
            personalities = personalities,
            models = models,
            refreshModelsUseCase = RefreshModelsUseCase(keys, models),
            rewriteText = RewriteTextUseCase(settings, personalities, keys, FakeRewriteRepository(), FakeHistoryRepository()),
            savedState = SavedStateHandle(),
            newId = { "new-id" },
        )
        compose.setContent {
            RewriteTheme {
                val state by viewModel.uiState.collectAsStateWithLifecycle()
                PersonalityEditorContent(state = state, actions = viewModel, onClose = { closed++ })
            }
        }
    }

    private fun string(id: Int) = context.getString(id)

    @Test
    fun saveIsDisabledUntilTheDraftIsValid() {
        setEditor(null)
        compose.onNodeWithText(string(R.string.personalities_editor_title_new)).assertIsDisplayed()
        val save = compose.onNodeWithText(string(R.string.personalities_editor_save))
        save.assertIsNotEnabled()

        compose.onNodeWithText(string(R.string.personalities_editor_name)).performTextInput("Shout")
        save.assertIsNotEnabled()

        compose.onNodeWithText(string(R.string.components_prompt_label)).performTextInput("Rewrite in capitals.")
        save.assertIsEnabled()
    }

    @Test
    fun editingShowsTheSavedFields() {
        setEditor("starter-shorter")
        compose.onNodeWithText(string(R.string.personalities_editor_title_edit)).assertIsDisplayed()
        compose.onNodeWithText("Shorter").assertExists()
        compose.onNodeWithText(string(R.string.personalities_editor_save)).assertIsEnabled()
        compose.onNodeWithText(string(R.string.personalities_editor_reset)).assertDoesNotExist()
    }

    @Test
    fun theBuiltInOffersResetToDefault() {
        setEditor(DefaultPersonalities.PLAIN_ENGLISH_ID)
        compose.onNodeWithText(string(R.string.personalities_editor_reset)).assertExists()
    }

    @Test
    fun theModelOverrideSuggestsAModelButTheUserPicksIt() {
        setEditor("starter-shorter")
        compose.onNodeWithText(string(R.string.personalities_editor_use_global)).performScrollTo().performClick()
        compose.onNodeWithText(Provider.ANTHROPIC.displayName).performClick()

        val useSuggested = context.getString(R.string.components_use_suggested, "claude-haiku-5-5")
        compose.onNodeWithText(useSuggested).performScrollTo().assertIsDisplayed()
        compose.onNodeWithText(string(R.string.personalities_editor_model_required), useUnmergedTree = true).assertExists()
        // A model still to choose is a neutral note, not an error the user has not made yet.
        compose.onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsProperties.Error), useUnmergedTree = true).assertCountEquals(0)

        compose.onNodeWithText(useSuggested).performClick()

        compose.onNodeWithText(useSuggested).assertDoesNotExist()
        compose.onNodeWithText(string(R.string.personalities_editor_model_required), useUnmergedTree = true).assertDoesNotExist()
        compose.onNodeWithText("claude-haiku-5-5", useUnmergedTree = true).assertExists()
    }

    @Test
    fun noModelNoteShowsWhileTheListIsStillLoading() {
        val gated = GatedModelRepository(FakeModelRepository(remote = mapOf(Provider.OPENAI to listOf("gpt-6.2"))))
        runBlocking { keys.setKey(Provider.OPENAI, "sk-key") }
        val viewModel = PersonalityEditorViewModel(
            personalityId = "starter-shorter",
            personalities = personalities,
            models = gated,
            refreshModelsUseCase = RefreshModelsUseCase(keys, gated),
            rewriteText = RewriteTextUseCase(settings, personalities, keys, FakeRewriteRepository(), FakeHistoryRepository()),
            savedState = SavedStateHandle(),
            newId = { "new-id" },
        )
        compose.setContent {
            RewriteTheme {
                val state by viewModel.uiState.collectAsStateWithLifecycle()
                PersonalityEditorContent(state = state, actions = viewModel, onClose = { closed++ })
            }
        }
        compose.runOnIdle { viewModel.setProvider(Provider.OPENAI) }

        compose.onNodeWithText(string(R.string.personalities_editor_model_required), useUnmergedTree = true).assertDoesNotExist()
        compose.onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsProperties.Error), useUnmergedTree = true).assertCountEquals(0)

        gated.open()
        compose.waitForIdle()
        compose.onNodeWithText(string(R.string.personalities_editor_model_required), useUnmergedTree = true).assertExists()
    }

    @Test
    fun backWithoutChangesClosesAtOnce() {
        setEditor("starter-shorter")
        compose.onNodeWithContentDescription(string(R.string.personalities_editor_back)).performClick()
        assertEquals(1, closed)
    }

    @Test
    fun backWithChangesAsksFirst() {
        setEditor("starter-shorter")
        compose.onNodeWithText(string(R.string.personalities_editor_name)).performTextInput(" again")
        compose.onNodeWithContentDescription(string(R.string.personalities_editor_back)).performClick()
        compose.onNodeWithText(string(R.string.personalities_editor_discard_title)).assertIsDisplayed()
        assertEquals(0, closed)

        compose.onNodeWithText(string(R.string.personalities_editor_discard_confirm)).performClick()
        assertEquals(1, closed)
    }
}
