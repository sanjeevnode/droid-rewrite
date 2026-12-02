package com.sanjeevnode.droid_rewrite.presentation.navigation

import android.content.Context
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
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
class StorageResetNoticeTest {
    @get:Rule val compose = createComposeRule()

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val message = context.getString(R.string.main_storage_reset)
    private var acknowledged = 0

    private fun setNotice(initiallyReset: Boolean): (Boolean) -> Unit {
        var setReset: (Boolean) -> Unit = {}
        compose.setContent {
            RewriteTheme {
                var reset by remember { mutableStateOf(initiallyReset) }
                setReset = { reset = it }
                val hostState = remember { SnackbarHostState() }
                StorageResetNotice(
                    storageReset = reset,
                    hostState = hostState,
                    onShown = {
                        acknowledged++
                        reset = false
                    },
                )
                SnackbarHost(hostState)
            }
        }
        return { value -> compose.runOnIdle { setReset(value) } }
    }

    @Test
    fun explainsTheResetAndAcknowledgesItOnceDismissed() {
        setNotice(initiallyReset = true)
        compose.onNodeWithText(message).assertIsDisplayed()
        assertEquals(0, acknowledged)

        dismiss()

        compose.onNodeWithText(message).assertDoesNotExist()
        assertEquals(1, acknowledged)
    }

    @Test
    fun saysNothingWhenNothingWasReset() {
        val setReset = setNotice(initiallyReset = false)
        compose.onNodeWithText(message).assertDoesNotExist()
        assertEquals(0, acknowledged)

        setReset(true)
        compose.onNodeWithText(message).assertIsDisplayed()
    }

    /** Taps the snackbar's dismiss (close) action. */
    private fun dismiss() {
        compose.onNodeWithContentDescription("Dismiss", ignoreCase = true).performClick()
        compose.waitForIdle()
    }
}
