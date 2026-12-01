package com.sanjeevnode.droid_rewrite.presentation.rewrite

import android.content.ClipboardManager
import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import com.sanjeevnode.droid_rewrite.domain.fakes.FakeApiKeyRepository
import com.sanjeevnode.droid_rewrite.domain.fakes.FakeHistoryRepository
import com.sanjeevnode.droid_rewrite.domain.fakes.FakeModelRepository
import com.sanjeevnode.droid_rewrite.domain.fakes.FakePersonalityRepository
import com.sanjeevnode.droid_rewrite.domain.fakes.FakeRewriteRepository
import com.sanjeevnode.droid_rewrite.domain.fakes.FakeSettingsRepository
import com.sanjeevnode.droid_rewrite.domain.model.AppSettings
import com.sanjeevnode.droid_rewrite.domain.model.Provider
import com.sanjeevnode.droid_rewrite.domain.usecase.RewriteTextUseCase
import com.sanjeevnode.droid_rewrite.presentation.theme.RewriteTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** The sheet wired to a real ViewModel: it opens with the result, and its actions reach the clipboard and the activity. */
@RunWith(RobolectricTestRunner::class)
class RewriteSheetTest {
    @get:Rule val compose = createComposeRule()

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val settings = FakeSettingsRepository(AppSettings(selectedModels = mapOf(Provider.GEMINI to "gemini-3.5-flash")))
    private val personalities = FakePersonalityRepository()
    private val viewModel = RewriteViewModel(
        rewriteText = RewriteTextUseCase(
            settings = settings,
            personalities = personalities,
            apiKeys = FakeApiKeyRepository(mapOf(Provider.GEMINI to "gemini-key")),
            models = FakeModelRepository(),
            rewrite = FakeRewriteRepository(listOf("Hi, can you send", " the report?")),
            history = FakeHistoryRepository(),
        ),
        settings = settings,
        personalityRepository = personalities,
    )

    private var finished: List<String?> = emptyList()
    private var settingsOpened = 0

    private fun showSheet(request: RewriteRequest) {
        viewModel.start(request)
        compose.setContent {
            RewriteTheme {
                RewriteSheet(viewModel, onFinish = { finished = finished + it }, onOpenSettings = { settingsOpened++ })
            }
        }
        compose.waitUntil(TIMEOUT_MILLIS) { viewModel.state.value is RewriteUiState.Result }
    }

    @Test
    fun replaceClosesTheSheetWithTheResult() {
        showSheet(RewriteRequest(RewriteSource.Selection, "can u send the report", readOnly = false))

        compose.onNodeWithText(RESULT).assertIsDisplayed()
        compose.onNodeWithTag(RewriteSheetTags.PRIMARY_ACTION).performClick()

        compose.waitUntil(TIMEOUT_MILLIS) { finished.isNotEmpty() }
        assertEquals(listOf(RESULT), finished)
        assertEquals(0, settingsOpened)
    }

    @Test
    fun copyPutsTheResultOnTheClipboardAndKeepsTheSheetOpen() {
        showSheet(RewriteRequest(RewriteSource.Share, "can u send the report", readOnly = true))

        compose.onNodeWithTag(RewriteSheetTags.PRIMARY_ACTION).performClick()
        compose.waitForIdle()

        val clipboard = context.getSystemService(ClipboardManager::class.java)
        assertEquals(RESULT, clipboard.primaryClip?.getItemAt(0)?.text?.toString())
        assertFalse(finished.isNotEmpty())
    }

    private companion object {
        const val RESULT = "Hi, can you send the report?"
        const val TIMEOUT_MILLIS = 5_000L
    }
}
