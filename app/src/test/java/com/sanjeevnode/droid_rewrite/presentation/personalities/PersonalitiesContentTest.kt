package com.sanjeevnode.droid_rewrite.presentation.personalities

import android.content.Context
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performCustomAccessibilityActionWithLabel
import androidx.test.core.app.ApplicationProvider
import com.sanjeevnode.droid_rewrite.R
import com.sanjeevnode.droid_rewrite.domain.model.DefaultPersonalities
import com.sanjeevnode.droid_rewrite.presentation.theme.RewriteTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class PersonalitiesContentTest {
    @get:Rule val compose = createComposeRule()

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val calls = mutableListOf<String>()
    private val actions = object : PersonalitiesActions {
        override fun activate(id: String) { calls += "activate:$id" }
        override fun reorder(orderedIds: List<String>) { calls += "reorder" }
        override fun moveUp(id: String) { calls += "up:$id" }
        override fun moveDown(id: String) { calls += "down:$id" }
        override fun duplicate(id: String) { calls += "duplicate:$id" }
        override fun requestDelete(id: String) { calls += "delete:$id" }
        override fun requestReset(id: String) { calls += "reset:$id" }
        override fun confirm() { calls += "confirm" }
        override fun dismissConfirmation() { calls += "dismiss" }
    }
    private val editorRequests = mutableListOf<String?>()

    private fun setList(state: PersonalitiesUiState) {
        compose.setContent {
            RewriteTheme { PersonalitiesContent(state = state, actions = actions, onOpenEditor = { editorRequests += it }) }
        }
    }

    private val loaded = PersonalitiesUiState(loading = false, personalities = DefaultPersonalities.initial)

    @Test
    fun showsActiveAndBuiltInTags() {
        setList(loaded)
        compose.onNodeWithText(context.getString(R.string.personalities_title)).assertIsDisplayed()
        compose.onNodeWithText(context.getString(R.string.personalities_hint)).assertIsDisplayed()
        compose.onNodeWithText(context.getString(R.string.components_tag_active), useUnmergedTree = true).assertExists()
        compose.onNodeWithText(context.getString(R.string.components_tag_built_in), useUnmergedTree = true).assertExists()
    }

    @Test
    fun theBuiltInMenuHasNoDelete() {
        setList(loaded)
        val builtIn = DefaultPersonalities.plainEnglish
        compose.onNodeWithContentDescription(context.getString(R.string.components_more_options, builtIn.name)).performClick()
        compose.onNodeWithText(context.getString(R.string.components_delete)).assertDoesNotExist()
        compose.onNodeWithText(context.getString(R.string.components_reset)).performClick()
        assertEquals(listOf("reset:${builtIn.id}"), calls)
    }

    @Test
    fun aStarterCanBeDeletedAndEdited() {
        setList(loaded)
        val starter = DefaultPersonalities.starters.first()
        val menu = context.getString(R.string.components_more_options, starter.name)
        compose.onNodeWithContentDescription(menu).performClick()
        compose.onNodeWithText(context.getString(R.string.components_delete)).performClick()
        compose.onNodeWithContentDescription(menu).performClick()
        compose.onNodeWithText(context.getString(R.string.components_edit)).performClick()
        assertEquals(listOf("delete:${starter.id}"), calls)
        assertEquals(listOf<String?>(starter.id), editorRequests)
    }

    @Test
    fun tappingACardMakesItActive() {
        setList(loaded)
        compose.onNodeWithText(DefaultPersonalities.starters.first().name).performClick()
        assertEquals(listOf("activate:${DefaultPersonalities.starters.first().id}"), calls)
    }

    @Test
    fun newPersonalityOpensAnEmptyEditor() {
        setList(loaded)
        compose.onNodeWithText(context.getString(R.string.personalities_new)).performClick()
        assertEquals(listOf<String?>(null), editorRequests)
    }

    @OptIn(ExperimentalTestApi::class) // performCustomAccessibilityActionWithLabel
    @Test
    fun talkBackCanMoveCardsWithinTheList() {
        setList(loaded)
        val moveUp = context.getString(R.string.personalities_move_up)
        val moveDown = context.getString(R.string.personalities_move_down)
        val first = compose.onNodeWithText(DefaultPersonalities.plainEnglish.name)
        first.assert(hasCustomAction(moveDown))
        first.assert(!hasCustomAction(moveUp))

        first.performCustomAccessibilityActionWithLabel(moveDown)
        compose.onNodeWithText(DefaultPersonalities.starters.first().name).performCustomAccessibilityActionWithLabel(moveUp)

        assertEquals(listOf("down:${DefaultPersonalities.PLAIN_ENGLISH_ID}", "up:${DefaultPersonalities.starters.first().id}"), calls)
    }

    private fun hasCustomAction(label: String) = SemanticsMatcher("has custom action $label") { node ->
        node.config.getOrNull(SemanticsActions.CustomActions).orEmpty().any { it.label == label }
    }

    @Test
    fun deleteConfirmationNamesThePersonality() {
        val starter = DefaultPersonalities.starters.first()
        setList(loaded.copy(confirmation = PersonalityConfirmation.Delete(starter)))
        compose.onNodeWithText(context.getString(R.string.personalities_delete_title, starter.name)).assertIsDisplayed()
        compose.onNodeWithText(context.getString(R.string.personalities_delete_confirm)).performClick()
        assertEquals(listOf("confirm"), calls)
    }
}
