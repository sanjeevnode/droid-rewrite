package com.sanjeevnode.droid_rewrite.presentation.onboarding

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.sanjeevnode.droid_rewrite.domain.fakes.FakeApiKeyRepository
import com.sanjeevnode.droid_rewrite.domain.fakes.FakeModelRepository
import com.sanjeevnode.droid_rewrite.domain.fakes.FakeSettingsRepository
import com.sanjeevnode.droid_rewrite.domain.model.Provider
import com.sanjeevnode.droid_rewrite.domain.usecase.TestApiKeyUseCase
import com.sanjeevnode.droid_rewrite.presentation.theme.RewriteTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class OnboardingScreenTest {
    @get:Rule val compose = createComposeRule()

    private val settings = FakeSettingsRepository()
    private val keys = FakeApiKeyRepository()
    private val models = FakeModelRepository()
    private var finished = 0

    private fun showOnboarding(): OnboardingViewModel {
        val viewModel = OnboardingViewModel(settings, TestApiKeyUseCase(settings, keys, models), "Hi all, a wordy sample.")
        compose.setContent {
            RewriteTheme { OnboardingScreen(viewModel = viewModel, onFinished = { finished++ }) }
        }
        return viewModel
    }

    @Test
    fun skipCompletesOnboardingAndCallsOnFinished() {
        showOnboarding()
        assertFalse(settings.current.onboardingCompleted)

        compose.onNodeWithText("Skip").performClick()
        compose.waitForIdle()

        assertEquals(1, finished)
        assertTrue(settings.current.onboardingCompleted)
    }

    @Test
    fun welcomeShowsTheStepAndItsIndicator() {
        showOnboarding()

        compose.onNodeWithText("Rewrite text anywhere").assertIsDisplayed()
        compose.onNodeWithContentDescription("Step 1 of 3").assertIsDisplayed()
        compose.onNodeWithText("Next").assertIsDisplayed()
    }

    @Test
    fun nextGoesToTheProviderStepWhereACardCanBePicked() {
        showOnboarding()

        compose.onNodeWithText("Next").performClick()
        compose.waitForIdle()

        compose.onNodeWithText("Choose your AI").assertIsDisplayed()
        compose.onNodeWithContentDescription("Step 2 of 3").assertIsDisplayed()
        compose.onNodeWithText("Anthropic").performClick()
        compose.onNodeWithText("Anthropic").assertIsSelected()
        compose.onNodeWithText("Your key is encrypted on this device and sent only to Anthropic.").assertExists()
        assertEquals(0, finished)
    }

    @Test
    fun successPageStartsTheApp() {
        compose.setContent {
            RewriteTheme {
                OnboardingContent(
                    state = OnboardingUiState(selectedProvider = Provider.GEMINI, tryItText = "The office is closed on Monday.", succeeded = true),
                    actions = object : OnboardingActions {
                        override fun finish() {
                            finished++
                        }
                    },
                )
            }
        }

        compose.onNodeWithText("You're all set.").assertIsDisplayed()
        compose.onNodeWithText("The office is closed on Monday.").assertIsDisplayed()
        compose.onNodeWithText("Start").performClick()

        assertEquals(1, finished)
    }
}
