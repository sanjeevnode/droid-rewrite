package com.sanjeevnode.droid_rewrite.presentation.components

import android.content.Context
import android.view.WindowManager
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isPopup
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import com.sanjeevnode.droid_rewrite.R
import com.sanjeevnode.droid_rewrite.presentation.theme.RewriteTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class ModelDropdownTest {
    @get:Rule val compose = createComposeRule()

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val picked = mutableListOf<String>()
    private var refreshes = 0

    private fun setDropdown(
        models: List<String> = MODELS,
        loading: Boolean = false,
        error: String? = null,
        selected: String? = SELECTED,
        suggested: String? = null,
    ) {
        compose.setContent {
            RewriteTheme {
                ModelDropdown(
                    models = models,
                    selected = selected,
                    onSelect = { picked += it },
                    loading = loading,
                    onRefresh = { refreshes++ },
                    error = error,
                    suggested = suggested,
                )
            }
        }
    }

    private val suggestedTag get() = context.getString(R.string.components_model_suggested)

    private fun useSuggested(id: String) = context.getString(R.string.components_use_suggested, id)

    private val searchBox = hasSetTextAction() and hasAnyAncestor(isPopup())

    private fun openMenu() {
        compose.onNode(hasText(SELECTED) and !hasAnyAncestor(isPopup())).performClick()
        compose.onNode(searchBox).assertExists()
    }

    @Test
    fun searchNarrowsTheListAndPickingAModelSelectsIt() {
        setDropdown()
        openMenu()
        compose.onNode(searchBox).performTextInput("pro")
        compose.onNodeWithText("gemini-3.5-pro").assertExists()
        compose.onNodeWithText("gemma-4-27b-it").assertDoesNotExist()

        compose.onNodeWithText("gemini-3.5-pro").performClick()
        assertEquals(listOf("gemini-3.5-pro"), picked)
        compose.onNode(searchBox).assertDoesNotExist()
    }

    @Test
    fun searchWithNoMatchSaysSo() {
        setDropdown()
        openMenu()
        compose.onNode(searchBox).performTextInput("claude")
        compose.onNodeWithText(context.getString(R.string.components_no_models_match)).assertExists()
    }

    /**
     * The search box needs the soft keyboard, so the menu window must be focusable and allowed to talk to the
     * input method. Material's ExposedDropdownMenu sets FLAG_ALT_FOCUSABLE_IM for a non-editable anchor, which
     * keeps the keyboard away; this guards against going back to it.
     */
    @Test
    fun menuWindowCanShowTheKeyboard() {
        setDropdown()
        openMenu()
        val popups = windowParams().filter {
            it.type in WindowManager.LayoutParams.FIRST_SUB_WINDOW..WindowManager.LayoutParams.LAST_SUB_WINDOW
        }
        assertTrue("The menu should open in its own window", popups.isNotEmpty())
        popups.forEach { params ->
            assertEquals("menu window must be focusable", 0, params.flags and WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE)
            assertEquals("menu window must reach the IME", 0, params.flags and WindowManager.LayoutParams.FLAG_ALT_FOCUSABLE_IM)
        }
    }

    @Test
    fun loadingWithoutModelsShowsASkeletonAndBlocksRefresh() {
        setDropdown(models = emptyList(), loading = true)
        compose.onNodeWithContentDescription(context.getString(R.string.components_loading_models)).assertExists()
        compose.onNode(hasSetTextAction()).assertDoesNotExist()
        compose.onNodeWithContentDescription(context.getString(R.string.components_refresh_models))
            .assertIsNotEnabled()
            .performClick()
        assertEquals(0, refreshes)
    }

    @Test
    fun errorIsShownAndRefreshRetries() {
        setDropdown(models = emptyList(), error = ERROR)
        compose.onNodeWithText(ERROR).assert(SemanticsMatcher.keyIsDefined(SemanticsProperties.LiveRegion))
        compose.onNodeWithContentDescription(context.getString(R.string.components_refresh_models)).performClick()
        assertEquals(1, refreshes)
    }

    @Test
    fun theSuggestedModelIsTaggedInTheMenuButNeverPickedByItself() {
        setDropdown(suggested = SUGGESTED)
        compose.onNodeWithText(suggestedTag).assertDoesNotExist()

        openMenu()

        compose.onNode(hasText(suggestedTag) and hasAnyAncestor(isPopup()), useUnmergedTree = true).assertExists()
        compose.onNode(hasText(SUGGESTED) and hasAnyAncestor(isPopup()) and hasClickAction()).assertTextContains(suggestedTag)
        compose.onNode(hasText(SELECTED) and hasAnyAncestor(isPopup()) and hasClickAction()).assert(!hasText(suggestedTag))
        assertEquals(emptyList<String>(), picked)
    }

    @Test
    fun withNothingSelectedTheFieldAsksForAModelAndOffersTheSuggestion() {
        setDropdown(selected = null, suggested = SUGGESTED)

        compose.onNodeWithText(context.getString(R.string.components_choose_model), useUnmergedTree = true).assertIsDisplayed()
        compose.waitForIdle()
        assertEquals(emptyList<String>(), picked)

        compose.onNodeWithText(useSuggested(SUGGESTED)).performClick()

        assertEquals(listOf(SUGGESTED), picked)
    }

    @Test
    fun withAModelSelectedThereIsNoUseSuggestedAction() {
        setDropdown(selected = SELECTED, suggested = SUGGESTED)

        compose.onNodeWithText(useSuggested(SUGGESTED)).assertDoesNotExist()
        compose.onNodeWithText(context.getString(R.string.components_choose_model), useUnmergedTree = true).assertDoesNotExist()
    }

    @Test
    fun withoutASuggestionThereIsNoUseSuggestedAction() {
        setDropdown(selected = null, suggested = null)

        compose.onNodeWithText(context.getString(R.string.components_choose_model), useUnmergedTree = true).assertExists()
        compose.onAllNodes(hasText(context.getString(R.string.components_use_suggested, ""), substring = true)).assertCountEquals(0)
    }

    /** The layout params of every window the app has open (Robolectric runs the real WindowManagerGlobal). */
    @Suppress("UNCHECKED_CAST")
    private fun windowParams(): List<WindowManager.LayoutParams> {
        val global = Class.forName("android.view.WindowManagerGlobal")
        val instance = global.getMethod("getInstance").invoke(null)
        val params = global.getDeclaredField("mParams").apply { isAccessible = true }
        return (params.get(instance) as List<WindowManager.LayoutParams>).toList()
    }

    private companion object {
        const val SELECTED = "gemini-3.5-flash"
        const val SUGGESTED = "gemini-3.5-flash-lite"
        const val ERROR = "Could not load models. Check your connection and try again."
        val MODELS = listOf("gemini-3.5-flash", "gemini-3.5-flash-lite", "gemini-3.5-pro", "gemma-4-27b-it")
    }
}
