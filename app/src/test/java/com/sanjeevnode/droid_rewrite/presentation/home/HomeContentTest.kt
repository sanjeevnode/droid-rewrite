package com.sanjeevnode.droid_rewrite.presentation.home

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import com.sanjeevnode.droid_rewrite.R
import com.sanjeevnode.droid_rewrite.domain.model.DefaultPersonalities
import com.sanjeevnode.droid_rewrite.domain.model.Provider
import com.sanjeevnode.droid_rewrite.domain.usecase.ActiveSetup
import com.sanjeevnode.droid_rewrite.presentation.theme.RewriteTheme
import org.junit.Assert.assertEquals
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

    private fun setHome(state: HomeUiState) {
        compose.setContent {
            RewriteTheme {
                HomeContent(
                    state = state,
                    actions = HomePreviewData.actions,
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
}
