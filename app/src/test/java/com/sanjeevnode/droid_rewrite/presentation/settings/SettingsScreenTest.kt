package com.sanjeevnode.droid_rewrite.presentation.settings

import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import com.sanjeevnode.droid_rewrite.domain.fakes.FakeApiKeyRepository
import com.sanjeevnode.droid_rewrite.domain.fakes.FakeHistoryRepository
import com.sanjeevnode.droid_rewrite.domain.fakes.FakeModelRepository
import com.sanjeevnode.droid_rewrite.domain.fakes.FakeSettingsRepository
import com.sanjeevnode.droid_rewrite.domain.model.HistoryEntry
import com.sanjeevnode.droid_rewrite.domain.model.Provider
import com.sanjeevnode.droid_rewrite.domain.model.RewriteError
import com.sanjeevnode.droid_rewrite.domain.usecase.RefreshModelsUseCase
import com.sanjeevnode.droid_rewrite.domain.usecase.TestApiKeyUseCase
import com.sanjeevnode.droid_rewrite.presentation.theme.RewriteTheme
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class SettingsScreenTest {
    @get:Rule val compose = createComposeRule()

    private val settings = FakeSettingsRepository()
    private val keys = FakeApiKeyRepository()
    private val models = FakeModelRepository(remote = mapOf(Provider.OPENAI to listOf("gpt-6.2", "gpt-6.2-astra")))
    private val history = FakeHistoryRepository()
    private var aboutOpened = 0

    private fun showSettings(showWallpaperColors: Boolean = true) {
        val viewModel = SettingsViewModel(
            settings = settings,
            apiKeys = keys,
            models = models,
            history = history,
            testApiKey = TestApiKeyUseCase(keys, models),
            loadModels = RefreshModelsUseCase(keys, models),
        )
        compose.setContent {
            RewriteTheme {
                SettingsScreen(
                    viewModel = viewModel,
                    onOpenAbout = { aboutOpened++ },
                    versionName = "1.0.42",
                    showWallpaperColors = showWallpaperColors,
                )
            }
        }
    }

    @Test
    fun whileTheStoresLoadItShowsPlaceholdersNamedForTalkBack() {
        compose.setContent {
            RewriteTheme {
                SettingsContent(SettingsUiState(), SettingsActions.None, versionName = "1.0.42", showWallpaperColors = true)
            }
        }

        compose.onNodeWithText("Settings").assertIsDisplayed()
        compose.onNodeWithContentDescription("Loading settings").assertExists()
        compose.onAllNodesWithText("Gemini").assertCountEquals(0)
    }

    @Test
    fun providerCardExpandsAndShowsTheKeyFieldAndHelper() {
        showSettings()
        compose.onAllNodesWithText(OPENAI_HELPER, useUnmergedTree = true).assertCountEquals(0)
        compose.onAllNodesWithText("API key", useUnmergedTree = true).assertCountEquals(1)

        compose.onNodeWithText("OpenAI").performScrollTo().performClick()

        compose.onNodeWithText(OPENAI_HELPER, useUnmergedTree = true).performScrollTo().assertIsDisplayed()
        compose.onAllNodesWithText("API key", useUnmergedTree = true).assertCountEquals(2)
        compose.onNodeWithText("Get an OpenAI key").assertExists()
        // A provider without a key cannot be used yet: its first passing key makes it active instead.
        compose.onAllNodesWithText("Use OpenAI").assertCountEquals(0)
    }

    @Test
    fun workingKeyIsTestedAndSaved() {
        runBlocking { settings.update { it.copy(activeProvider = Provider.OPENAI) } }
        showSettings()

        compose.onNode(hasSetTextAction()).performTextInput("sk-test")
        compose.onNodeWithText("Test key").performClick()

        compose.waitUntil(timeoutMillis = 5_000) {
            compose.onAllNodes(hasText("Key works. 2 models available."), useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()
        }
        assertEquals("sk-test", keys.savedKey(Provider.OPENAI))
        compose.onNodeWithText("Remove key").assertExists()
    }

    @Test
    fun theModelListSuggestsAModelButTheUserPicksIt() {
        runBlocking { settings.update { it.copy(activeProvider = Provider.OPENAI) } }
        showSettings()
        compose.onNode(hasSetTextAction()).performTextInput("sk-test")
        compose.onNodeWithText("Test key").performClick()
        compose.waitUntil(timeoutMillis = 5_000) {
            compose.onAllNodes(hasText("Use suggested · gpt-6.2")).fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithText("Choose a model", useUnmergedTree = true).assertExists()
        assertTrue(settings.current.selectedModels.isEmpty())

        compose.onNodeWithText("Use suggested · gpt-6.2").performScrollTo().performClick()
        compose.waitForIdle()

        assertEquals(mapOf(Provider.OPENAI to "gpt-6.2"), settings.current.selectedModels)
        compose.onAllNodesWithText("Use suggested · gpt-6.2").assertCountEquals(0)
    }

    @Test
    fun removeKeyAsksFirstThenDeletesIt() {
        runBlocking {
            keys.setKey(Provider.GEMINI, "AIza-saved")
            settings.update { it.copy(activeProvider = Provider.GEMINI) }
        }
        showSettings()

        compose.onNodeWithText("Remove key").performScrollTo().performClick()
        compose.onNodeWithText("Remove the Gemini key?").assertIsDisplayed()
        compose.onNodeWithText("Cancel").performClick()
        compose.waitForIdle()
        assertEquals("AIza-saved", keys.savedKey(Provider.GEMINI))

        compose.onNodeWithText("Remove key").performScrollTo().performClick()
        compose.onNodeWithText("Remove").performClick()
        compose.waitForIdle()

        assertNull(keys.savedKey(Provider.GEMINI))
        compose.onAllNodesWithText("Remove key").assertCountEquals(0)
    }

    @Test
    fun aFailedKeyTestShowsTheProvidersOwnMessageUnderThePlainLine() {
        models.failure = RewriteError.InvalidKey(Provider.OPENAI, "Your organization must enable this project.", 403)
        runBlocking { settings.update { it.copy(activeProvider = Provider.OPENAI) } }
        showSettings()

        compose.onNode(hasSetTextAction()).performTextInput("sk-new")
        compose.onNodeWithText("Test key").performClick()

        compose.waitUntil(5_000) {
            compose.onAllNodes(hasText("OpenAI said: Your organization must enable this project.", substring = true), useUnmergedTree = true)
                .fetchSemanticsNodes().isNotEmpty()
        }
        compose.onAllNodes(hasText("OpenAI did not accept this key.", substring = true), useUnmergedTree = true).assertCountEquals(1)
    }

    @Test
    fun useProviderMakesItActive() {
        runBlocking {
            keys.setKey(Provider.GEMINI, "AIza-saved")
            keys.setKey(Provider.OPENAI, "sk-saved")
        }
        showSettings()

        compose.onNodeWithText("OpenAI").performScrollTo().performClick()
        compose.onNodeWithText("Use OpenAI").performScrollTo().performClick()
        compose.waitForIdle()

        assertEquals(Provider.OPENAI, settings.current.activeProvider)
        compose.onAllNodesWithText("Use OpenAI").assertCountEquals(0)
        compose.onNodeWithText("Use Gemini").assertExists()
    }

    @Test
    fun timeoutMenuSavesTheChoice() {
        showSettings()

        compose.onNodeWithText("Timeout").performScrollTo().performClick()
        compose.onNodeWithText("60 seconds").performClick()
        compose.waitForIdle()

        assertEquals(60, settings.current.timeoutSeconds)
        compose.onNodeWithText("60 seconds").assertExists()
    }

    @Test
    fun clearHistoryAsksFirst() {
        runBlocking { history.add(HistoryEntry("1", "Original", "Result", "Plain English (STE)", "article", Provider.GEMINI, "gemini-3.8-pro", 1L)) }
        showSettings()

        compose.onNodeWithText("Clear history").performScrollTo().performClick()
        compose.onNodeWithText("Clear history?").assertIsDisplayed()
        compose.onNodeWithText("Clear").performClick()

        compose.waitForIdle()
        assertTrue(history.entries.value.isEmpty())
        compose.onNodeWithText("Clear history").performScrollTo().assertIsNotEnabled()
    }

    @Test
    fun aboutRowOpensAbout() {
        showSettings()

        compose.onNodeWithText("About Rewrite").performScrollTo().performClick()

        assertEquals(1, aboutOpened)
        compose.onNodeWithText("Version 1.0.42", useUnmergedTree = true).assertExists()
    }

    @Test
    fun wallpaperColoursShowOnlyWhenSupported() {
        showSettings(showWallpaperColors = false)

        compose.onAllNodesWithText("Match wallpaper colours").assertCountEquals(0)
        compose.onNodeWithText("Theme").performScrollTo().assertIsDisplayed()
    }

    private companion object {
        const val OPENAI_HELPER = "Encrypted on this device. Sent only to OpenAI."
    }
}
