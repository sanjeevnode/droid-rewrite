package com.sanjeevnode.droid_rewrite.presentation.main

import android.app.Application
import android.content.Context
import android.content.Intent
import android.os.Process
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotFocused
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import com.sanjeevnode.droid_rewrite.R
import com.sanjeevnode.droid_rewrite.domain.model.StorageStatus
import com.sanjeevnode.droid_rewrite.presentation.navigation.MainIntentExtras
import com.sanjeevnode.droid_rewrite.testing.TestRewriteApplication
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowProcess
import java.security.KeyStoreException

/** Smoke tests of the real MainActivity on the in-memory fakes: where the app opens, and the storage notice. */
@RunWith(RobolectricTestRunner::class)
@Config(application = TestRewriteApplication::class)
class MainActivityTest {
    @get:Rule val compose = createEmptyComposeRule()

    private val context: Context = ApplicationProvider.getApplicationContext()
    private var scenario: ActivityScenario<MainActivity>? = null

    @After
    fun tearDown() {
        scenario?.close()
    }

    private fun launch(onboardingCompleted: Boolean, intent: Intent = Intent(context, MainActivity::class.java)) {
        runBlocking { TestRewriteApplication.fakes.settings.update { it.copy(onboardingCompleted = onboardingCompleted) } }
        scenario = ActivityScenario.launch(intent)
    }

    private fun awaitText(text: String) {
        compose.waitUntil(TIMEOUT_MILLIS) { compose.onAllNodes(hasText(text)).fetchSemanticsNodes().isNotEmpty() }
    }

    private fun string(id: Int) = context.getString(id)

    private fun tab(label: String) = hasText(label) and SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Tab)

    @Test
    fun aFirstRunOpensOnboarding() {
        launch(onboardingCompleted = false)

        awaitText(string(R.string.onboarding_welcome_title))
        compose.onNodeWithText(string(R.string.onboarding_skip)).assertIsDisplayed()
        compose.onNodeWithText(string(R.string.main_tab_personalities)).assertDoesNotExist()
    }

    @Test
    fun afterOnboardingTheAppOpensOnHome() {
        launch(onboardingCompleted = true)

        awaitText(string(R.string.home_try_it))
        compose.onNode(tab(string(R.string.main_tab_home))).assertIsSelected()
        compose.onNodeWithText(string(R.string.home_no_key_title)).assertIsDisplayed()
    }

    @Test
    fun theOpenSettingsExtraLandsOnSettings() {
        val intent = Intent(context, MainActivity::class.java).putExtra(MainIntentExtras.OPEN, MainIntentExtras.OPEN_SETTINGS)
        launch(onboardingCompleted = true, intent = intent)

        awaitText(string(R.string.settings_theme))
        compose.onNode(tab(string(R.string.main_tab_settings))).assertIsSelected()
        compose.onNodeWithText(string(R.string.home_try_it)).assertDoesNotExist()
    }

    @Test
    fun whileStorageIsUnavailableTheAppShowsTheNoticeInsteadOfOnboardingOrHome() {
        TestRewriteApplication.fakes.storageStatusState.value = StorageStatus.UNAVAILABLE
        launch(onboardingCompleted = true)

        awaitText(string(R.string.main_storage_unavailable_title))
        compose.onNodeWithText(string(R.string.main_storage_unavailable_body)).assertIsDisplayed()
        compose.onNodeWithText(string(R.string.main_storage_reset_action)).assertIsDisplayed()
        compose.onNodeWithText(string(R.string.home_try_it)).assertDoesNotExist()
        compose.onNodeWithText(string(R.string.onboarding_skip)).assertDoesNotExist()
    }

    @Test
    fun theNoticeGoesAwayOnItsOwnWhenStorageRecovers() {
        val fakes = TestRewriteApplication.fakes
        fakes.storageStatusState.value = StorageStatus.UNAVAILABLE
        launch(onboardingCompleted = true)
        awaitText(string(R.string.main_storage_unavailable_title))

        fakes.storageStatusState.value = StorageStatus.AVAILABLE

        awaitText(string(R.string.home_try_it))
        compose.onNodeWithText(string(R.string.main_storage_unavailable_title)).assertDoesNotExist()
    }

    @Test
    fun theNoticeCoversTheAppWithoutLosingWhereTheUserWasOrWhatTheyTyped() {
        val fakes = TestRewriteApplication.fakes
        launch(onboardingCompleted = true)
        awaitText(string(R.string.home_try_it))
        compose.onNode(tab(string(R.string.main_tab_personalities))).performClick()
        awaitText(string(R.string.personalities_new))
        compose.onNodeWithText(string(R.string.personalities_new)).performClick()
        awaitText(string(R.string.personalities_editor_name))
        compose.onNodeWithText(string(R.string.personalities_editor_name)).performTextInput(DRAFT_NAME)
        compose.onNodeWithText(DRAFT_NAME).assertIsFocused()

        fakes.storageStatusState.value = StorageStatus.UNAVAILABLE
        awaitText(string(R.string.main_storage_unavailable_title))
        // Covered: TalkBack does not reach the editor under the notice.
        compose.onNodeWithText(DRAFT_NAME).assertDoesNotExist()

        fakes.storageStatusState.value = StorageStatus.AVAILABLE
        awaitText(DRAFT_NAME)
        compose.onNodeWithText(string(R.string.personalities_editor_title_new)).assertIsDisplayed()
        compose.onNodeWithText(string(R.string.main_storage_unavailable_title)).assertDoesNotExist()
        // The notice took the focus, and with it the keyboard, so nothing was typed into the hidden field.
        compose.onNodeWithText(DRAFT_NAME).assertIsNotFocused()
    }

    @Test
    fun touchesAndBackDoNotReachTheAppUnderTheNotice() {
        val fakes = TestRewriteApplication.fakes
        launch(onboardingCompleted = true)
        awaitText(string(R.string.home_try_it))
        compose.onNode(tab(string(R.string.main_tab_settings))).performClick()
        awaitText(string(R.string.settings_theme))
        val personalitiesTab = compose.onNode(tab(string(R.string.main_tab_personalities))).fetchSemanticsNode().boundsInRoot.center

        fakes.storageStatusState.value = StorageStatus.UNAVAILABLE
        awaitText(string(R.string.main_storage_unavailable_title))
        // A tap where the Personalities tab is, under the notice, and Back, which would return to Home.
        compose.onRoot().performTouchInput { click(personalitiesTab) }
        scenario?.onActivity { it.onBackPressedDispatcher.onBackPressed() }
        compose.waitForIdle()
        scenario?.onActivity { assertFalse("Back leaves the app without closing it", it.isFinishing) }

        fakes.storageStatusState.value = StorageStatus.AVAILABLE
        awaitText(string(R.string.settings_theme))
        compose.onNode(tab(string(R.string.main_tab_settings))).assertIsSelected()
    }

    @Test
    fun resetAsksFirstThenDeletesEverythingAndRestartsTheApp() {
        val fakes = TestRewriteApplication.fakes
        fakes.storageStatusState.value = StorageStatus.UNAVAILABLE
        launch(onboardingCompleted = true)
        awaitText(string(R.string.main_storage_reset_action))

        compose.onNodeWithTag(StorageUnavailableTags.RESET).performClick()
        compose.onNodeWithText(string(R.string.main_storage_reset_confirm_body)).assertIsDisplayed()
        assertEquals(0, fakes.resetter.resets)
        compose.onNodeWithText(string(R.string.main_storage_reset_confirm)).performClick()
        // The reset runs on the main looper, which only idling moves on under Robolectric.
        compose.waitForIdle()

        assertEquals(1, fakes.resetter.resets)
        assertTrue(ShadowProcess.wasKilled(Process.myPid()))
        val restart = shadowOf(ApplicationProvider.getApplicationContext<Application>()).nextStartedActivity
        assertEquals(MainActivity::class.java.name, restart.component?.className)
        assertTrue(restart.flags and Intent.FLAG_ACTIVITY_NEW_TASK != 0)
        assertTrue(restart.flags and Intent.FLAG_ACTIVITY_CLEAR_TASK != 0)
    }

    @Test
    fun cancellingTheConfirmationDeletesNothing() {
        val fakes = TestRewriteApplication.fakes
        fakes.storageStatusState.value = StorageStatus.UNAVAILABLE
        launch(onboardingCompleted = true)
        awaitText(string(R.string.main_storage_reset_action))

        compose.onNodeWithTag(StorageUnavailableTags.RESET).performClick()
        compose.onNodeWithText(string(R.string.settings_cancel)).performClick()
        compose.waitForIdle()

        compose.onNodeWithText(string(R.string.main_storage_reset_confirm_body)).assertDoesNotExist()
        assertEquals(0, fakes.resetter.resets)
        assertFalse(ShadowProcess.wasKilled(Process.myPid()))
    }

    @Test
    fun aFailedResetSaysSoAndKeepsTheData() {
        val fakes = TestRewriteApplication.fakes
        fakes.storageStatusState.value = StorageStatus.UNAVAILABLE
        fakes.resetter.failure = KeyStoreException("Keystore is not answering")
        launch(onboardingCompleted = true)
        awaitText(string(R.string.main_storage_reset_action))

        compose.onNodeWithTag(StorageUnavailableTags.RESET).performClick()
        compose.onNodeWithText(string(R.string.main_storage_reset_confirm)).performClick()

        awaitText(string(R.string.main_storage_reset_failed))
        assertFalse(ShadowProcess.wasKilled(Process.myPid()))
    }

    private companion object {
        const val TIMEOUT_MILLIS = 5_000L
        const val DRAFT_NAME = "Pirate voice"
    }
}
