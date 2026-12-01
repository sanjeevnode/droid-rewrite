package com.sanjeevnode.droid_rewrite.presentation.main

import android.content.Context
import android.content.Intent
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import com.sanjeevnode.droid_rewrite.R
import com.sanjeevnode.droid_rewrite.presentation.navigation.MainIntentExtras
import com.sanjeevnode.droid_rewrite.testing.TestRewriteApplication
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Smoke tests of the real MainActivity on the in-memory fakes: where the app opens. */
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

    private companion object {
        const val TIMEOUT_MILLIS = 5_000L
    }
}
