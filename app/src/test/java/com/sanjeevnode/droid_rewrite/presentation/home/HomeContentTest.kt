package com.sanjeevnode.droid_rewrite.presentation.home

import android.content.Context
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import com.sanjeevnode.droid_rewrite.R
import com.sanjeevnode.droid_rewrite.domain.model.DefaultPersonalities
import com.sanjeevnode.droid_rewrite.domain.model.Provider
import com.sanjeevnode.droid_rewrite.domain.model.RewriteError
import com.sanjeevnode.droid_rewrite.domain.usecase.ActiveSetup
import com.sanjeevnode.droid_rewrite.presentation.theme.RewriteTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class HomeContentTest {
    @get:Rule val compose = createComposeRule()

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val opened = mutableListOf<String>()

    private val readyState = HomeUiState(
        loading = false,
        setup = ActiveSetup(Provider.GEMINI, "gemini-3.8-flash", "Gemini 3.8 Flash", DefaultPersonalities.plainEnglish, hasKey = true),
        configuredProviders = setOf(Provider.GEMINI),
        personalities = DefaultPersonalities.initial,
    )

    private val chosenModels = mutableListOf<Pair<Provider, String>>()
    private val refreshed = mutableListOf<Provider>()
    private val usedProviders = mutableListOf<Provider>()
    private val actions = object : HomeActions by HomePreviewData.actions {
        override fun selectProvider(provider: Provider) {
            usedProviders += provider
        }

        override fun selectModel(provider: Provider, model: String) {
            chosenModels += provider to model
        }

        override fun refreshModels(provider: Provider) {
            refreshed += provider
        }
    }

    private fun setHome(state: HomeUiState) {
        compose.setContent {
            RewriteTheme {
                HomeContent(
                    state = state,
                    actions = actions,
                    onOpenPersonalities = { opened += "personalities" },
                    onOpenSettings = { opened += "settings" },
                )
            }
        }
    }

    @Test
    fun emptyHistoryInvitesATry() {
        setHome(readyState)
        compose.onNodeWithText(context.getString(R.string.home_empty_title)).performScrollTo().assertIsDisplayed()
        compose.onNodeWithText(context.getString(R.string.home_empty_action)).performScrollTo().assertIsDisplayed()
        compose.onNodeWithText(context.getString(R.string.home_clear)).assertDoesNotExist()
        compose.onNodeWithText(context.getString(R.string.home_no_key_title)).assertDoesNotExist()
    }

    @Test
    fun showsTheActiveSetup() {
        setHome(readyState)
        compose.onNodeWithText("gemini-3.8-flash", useUnmergedTree = true).assertExists()
        compose.onNodeWithText(DefaultPersonalities.plainEnglish.name, useUnmergedTree = true).assertExists()
    }

    @Test
    fun withoutAKeyLeadsToSettings() {
        setHome(readyState.copy(configuredProviders = emptySet()))
        compose.onNodeWithText(context.getString(R.string.home_no_key_title)).assertIsDisplayed()
        compose.onNodeWithText(context.getString(R.string.home_no_key_action)).performClick()
        assertEquals(listOf("settings"), opened)
    }

    @Test
    fun anActiveProviderWithoutAKeyIsFlaggedWhileAnotherHasOne() {
        val noGeminiKey = readyState.copy(
            setup = ActiveSetup(Provider.GEMINI, null, null, DefaultPersonalities.plainEnglish, hasKey = false),
            configuredProviders = setOf(Provider.OPENAI),
        )
        setHome(noGeminiKey)

        compose.onNodeWithText("Gemini has no key").assertIsDisplayed()
        compose.onNodeWithText("No key", useUnmergedTree = true).assertExists()
        compose.onNodeWithText(context.getString(R.string.components_no_model_chosen), useUnmergedTree = true).assertDoesNotExist()
        compose.onNodeWithText("Use OpenAI").performClick()
        assertEquals(listOf(Provider.OPENAI), usedProviders)
        compose.onNodeWithText(context.getString(R.string.home_no_key_action)).performClick()
        assertEquals(listOf("settings"), opened)
    }

    @Test
    fun aPersonalityOverrideWithoutAKeyOffersOnlyAddingTheKey() {
        val shorter = DefaultPersonalities.initial.first { !it.builtIn }.copy(providerOverride = Provider.ANTHROPIC, modelOverride = "claude-haiku-5-5")
        setHome(
            readyState.copy(
                setup = ActiveSetup(Provider.ANTHROPIC, "claude-haiku-5-5", "Claude Haiku 5.5", shorter, hasKey = false),
                configuredProviders = setOf(Provider.GEMINI),
            ),
        )

        compose.onNodeWithText("Anthropic has no key").assertIsDisplayed()
        compose.onNodeWithText("“${shorter.name}” uses Anthropic, but no key is saved for it. Add one, or change the personality.")
            .assertIsDisplayed()
        compose.onAllNodesWithText("Use Gemini").assertCountEquals(0)
    }

    @Test
    fun aFailedModelListShowsTheProvidersOwnMessage() {
        val detail = "Generative Language API has not been used in project 123 before or it is disabled."
        setHome(
            readyState.copy(
                setup = ActiveSetup(Provider.GEMINI, null, null, DefaultPersonalities.plainEnglish, hasKey = true),
                modelLoadErrors = mapOf(Provider.GEMINI to ModelLoadError(Provider.GEMINI, RewriteError.InvalidKey(Provider.GEMINI, detail, 403))),
            ),
        )

        compose.onNode(hasText(detail, substring = true), useUnmergedTree = true).assertExists()
    }

    @Test
    fun withAKeyButNoModelAsksForOneAndOffersTheSuggestion() {
        setHome(
            readyState.copy(
                setup = ActiveSetup(
                    provider = Provider.GEMINI,
                    model = null,
                    modelDisplayName = null,
                    personality = DefaultPersonalities.plainEnglish,
                    hasKey = true,
                    suggestedModel = "gemini-3.8-flash-lite",
                ),
                modelsByProvider = mapOf(Provider.GEMINI to listOf("gemini-3.8-flash", "gemini-3.8-flash-lite")),
            ),
        )
        compose.onNodeWithText("Choose a Gemini model").assertIsDisplayed()
        compose.onNodeWithText(context.getString(R.string.home_no_key_title)).assertDoesNotExist()
        compose.onNodeWithText(context.getString(R.string.components_choose_model), useUnmergedTree = true).assertIsDisplayed()
        compose.waitForIdle()
        assertEquals(emptyList<Pair<Provider, String>>(), chosenModels)
        assertEquals(emptyList<Provider>(), refreshed)

        compose.onNodeWithText(context.getString(R.string.components_use_suggested, "gemini-3.8-flash-lite")).performClick()

        assertEquals(listOf(Provider.GEMINI to "gemini-3.8-flash-lite"), chosenModels)
    }

    @Test
    fun theChooseModelCardPicksFromTheListOfThePersonalitysProvider() {
        val personality = DefaultPersonalities.plainEnglish.copy(providerOverride = Provider.ANTHROPIC)
        setHome(
            readyState.copy(
                setup = ActiveSetup(Provider.ANTHROPIC, null, null, personality, hasKey = true, suggestedModel = "claude-haiku-5-5"),
                configuredProviders = setOf(Provider.GEMINI, Provider.ANTHROPIC),
                modelsByProvider = mapOf(Provider.ANTHROPIC to listOf("claude-haiku-5-5", "claude-sonnet-5-5")),
            ),
        )
        compose.onNodeWithText("Choose an Anthropic model").assertIsDisplayed()

        compose.onNodeWithText(context.getString(R.string.components_choose_model), useUnmergedTree = true).performClick()
        compose.onNodeWithText("claude-sonnet-5-5").performClick()

        assertEquals(listOf(Provider.ANTHROPIC to "claude-sonnet-5-5"), chosenModels)
    }

    @Test
    fun withoutACachedListTheChooseModelCardLoadsOne() {
        setHome(readyState.copy(setup = ActiveSetup(Provider.GEMINI, null, null, DefaultPersonalities.plainEnglish, hasKey = true)))

        compose.waitForIdle()

        assertEquals(listOf(Provider.GEMINI), refreshed)
        assertEquals(emptyList<Pair<Provider, String>>(), chosenModels)
    }

    @Test
    fun theProviderSheetTagsTheSuggestionAndPicksNothingByItself() {
        setHome(
            readyState.copy(
                setup = ActiveSetup(Provider.GEMINI, null, null, DefaultPersonalities.plainEnglish, hasKey = true),
                modelsByProvider = mapOf(Provider.GEMINI to listOf("gemini-3.8-flash")),
            ),
        )
        compose.onNodeWithText(Provider.GEMINI.displayName, useUnmergedTree = true).performClick()
        compose.onNodeWithText(context.getString(R.string.home_provider_sheet_title)).assertIsDisplayed()

        // The card and the sheet both offer the suggestion; nothing is picked until the user taps one.
        val useSuggested = context.getString(R.string.components_use_suggested, "gemini-3.8-flash")
        compose.waitForIdle()
        assertEquals(emptyList<Pair<Provider, String>>(), chosenModels)
        compose.onAllNodesWithText(useSuggested).onLast().performClick()

        assertEquals(listOf(Provider.GEMINI to "gemini-3.8-flash"), chosenModels)
    }

    @Test
    fun historyOffIsAQuietLineWithALinkToSettings() {
        setHome(readyState.copy(historyEnabled = false))
        compose.onNodeWithText(context.getString(R.string.home_empty_title)).assertDoesNotExist()
        compose.onNodeWithText(context.getString(R.string.home_history_off)).performScrollTo().assertIsDisplayed()
        compose.onNodeWithText(context.getString(R.string.home_history_off_action)).performScrollTo().performClick()
        assertEquals(listOf("settings"), opened)
    }

    @Test
    fun loadingShowsNoEmptyState() {
        setHome(HomeUiState())
        compose.onNodeWithText(context.getString(R.string.home_empty_title)).assertDoesNotExist()
    }

    @Test
    fun thePlaygroundSaysWhereRewriteIsHereAndInOtherApps() {
        lateinit var root: View
        compose.setContent {
            root = LocalView.current.rootView
            RewriteTheme { HomeContent(readyState, actions, onOpenPersonalities = {}, onOpenSettings = {}) }
        }
        compose.waitForIdle()

        val field = editTextsIn(root).single()
        assertEquals("Type or paste some text. Select it, then tap Rewrite. In other apps, look under More\u00A0options\u00A0(⋮).", field.hint.toString())
        // Rewrite comes first in this field's selection menu, so the hint can say "tap Rewrite".
        assertNotNull(field.customSelectionActionModeCallback)
    }

    private fun editTextsIn(view: View): List<EditText> = when (view) {
        is EditText -> listOf(view)
        is ViewGroup -> (0 until view.childCount).flatMap { editTextsIn(view.getChildAt(it)) }
        else -> emptyList()
    }
}
