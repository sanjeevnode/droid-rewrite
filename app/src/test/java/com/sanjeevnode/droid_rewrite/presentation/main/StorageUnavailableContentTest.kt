package com.sanjeevnode.droid_rewrite.presentation.main

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.test.core.app.ApplicationProvider
import com.sanjeevnode.droid_rewrite.R
import com.sanjeevnode.droid_rewrite.presentation.theme.RewriteTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** The storage notice says what went wrong: the key store only when it is the key store. */
@RunWith(RobolectricTestRunner::class)
class StorageUnavailableContentTest {
    @get:Rule val compose = createComposeRule()

    private val context: Context = ApplicationProvider.getApplicationContext()

    private fun string(id: Int) = context.getString(id)

    private fun show(problem: StorageProblem) {
        compose.setContent {
            RewriteTheme { StorageUnavailableContent(problem = problem, reset = StorageResetState.Idle, onResetClick = {}) }
        }
    }

    @Test
    fun aKeyStoreThatDoesNotAnswerIsNamed() {
        show(StorageProblem.KeyStore)

        compose.onNodeWithText(string(R.string.main_storage_unavailable_title)).assertIsDisplayed()
        compose.onNodeWithText(string(R.string.main_storage_unavailable_body)).assertIsDisplayed()
        compose.onNodeWithText(string(R.string.main_storage_read_failed_body)).assertDoesNotExist()
    }

    @Test
    fun aReadThatFailedForAnotherReasonDoesNotBlameTheKeyStore() {
        show(StorageProblem.ReadFailed)

        compose.onNodeWithText(string(R.string.main_storage_unavailable_title)).assertIsDisplayed()
        compose.onNodeWithText(string(R.string.main_storage_read_failed_body)).assertIsDisplayed()
        compose.onNodeWithText(string(R.string.main_storage_unavailable_body)).assertDoesNotExist()
    }
}
