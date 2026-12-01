package com.sanjeevnode.droid_rewrite.presentation.components

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import com.sanjeevnode.droid_rewrite.R
import com.sanjeevnode.droid_rewrite.presentation.theme.RewriteTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class ErrorPanelTest {
    @get:Rule val compose = createComposeRule()

    private val context: Context = ApplicationProvider.getApplicationContext()

    @Test
    fun detailsAreCollapsedUntilTapped() {
        compose.setContent {
            RewriteTheme { ErrorPanel(title = TITLE, message = MESSAGE, details = DETAILS) }
        }
        compose.onNodeWithText(TITLE, useUnmergedTree = true).assertIsDisplayed()
        compose.onNodeWithText(DETAILS).assertDoesNotExist()

        compose.onNodeWithText(context.getString(R.string.components_details)).performClick()
        compose.onNodeWithText(DETAILS).assertIsDisplayed()

        compose.onNodeWithText(context.getString(R.string.components_details)).performClick()
        compose.onNodeWithText(DETAILS).assertDoesNotExist()
    }

    @Test
    fun actionsCallBackAndHideWhenNotGiven() {
        var retries = 0
        var settings = 0
        compose.setContent {
            RewriteTheme {
                ErrorPanel(title = TITLE, message = MESSAGE, onRetry = { retries++ }, onOpenSettings = { settings++ })
            }
        }
        compose.onNodeWithText(context.getString(R.string.components_details)).assertDoesNotExist()
        compose.onNodeWithText(context.getString(R.string.components_retry)).performClick()
        compose.onNodeWithText(context.getString(R.string.components_settings)).performClick()
        assertEquals(1, retries)
        assertEquals(1, settings)
    }

    @Test
    fun withoutRetrySettingsIsTheOnlyActionAndCanBeRelabelled() {
        var settings = 0
        compose.setContent {
            RewriteTheme {
                ErrorPanel(title = TITLE, message = MESSAGE, onOpenSettings = { settings++ }, settingsLabel = "Open settings")
            }
        }
        compose.onNodeWithText(context.getString(R.string.components_retry)).assertDoesNotExist()
        compose.onNodeWithText(context.getString(R.string.components_settings)).assertDoesNotExist()
        compose.onNodeWithText("Open settings").performClick()
        assertEquals(1, settings)
    }

    private companion object {
        const val TITLE = "Gemini is busy right now."
        const val MESSAGE = "Try again in a moment."
        const val DETAILS = "HTTP 503\nThe model is overloaded."
    }
}
