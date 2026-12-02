package com.sanjeevnode.droid_rewrite.presentation.rewrite

import android.app.Application
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.core.content.IntentCompat
import androidx.test.core.app.ApplicationProvider
import com.sanjeevnode.droid_rewrite.R
import com.sanjeevnode.droid_rewrite.domain.fakes.FakeApiKeyRepository
import com.sanjeevnode.droid_rewrite.domain.fakes.FakeHistoryRepository
import com.sanjeevnode.droid_rewrite.domain.fakes.FakeModelRepository
import com.sanjeevnode.droid_rewrite.domain.fakes.FakePersonalityRepository
import com.sanjeevnode.droid_rewrite.domain.fakes.FakeRewriteRepository
import com.sanjeevnode.droid_rewrite.domain.fakes.FakeSettingsRepository
import com.sanjeevnode.droid_rewrite.domain.model.AppSettings
import com.sanjeevnode.droid_rewrite.domain.model.Provider
import com.sanjeevnode.droid_rewrite.domain.model.RewriteError
import com.sanjeevnode.droid_rewrite.domain.model.StorageStatus
import com.sanjeevnode.droid_rewrite.domain.usecase.RewriteTextUseCase
import com.sanjeevnode.droid_rewrite.presentation.theme.RewriteTheme
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf

/** The sheet wired to a real ViewModel: it opens with the result, and its actions reach the clipboard and the activity. */
@RunWith(RobolectricTestRunner::class)
class RewriteSheetTest {
    @get:Rule val compose = createComposeRule()

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val settings = FakeSettingsRepository(AppSettings(selectedModels = mapOf(Provider.GEMINI to "gemini-3.5-flash")))
    private val personalities = FakePersonalityRepository()
    private val rewrite = FakeRewriteRepository(listOf("Hi, can you send", " the report?"))
    private val viewModel = RewriteViewModel(
        rewriteText = RewriteTextUseCase(
            settings = settings,
            personalities = personalities,
            apiKeys = FakeApiKeyRepository(mapOf(Provider.GEMINI to "gemini-key")),
            rewrite = rewrite,
            history = FakeHistoryRepository(),
        ),
        settings = settings,
        personalityRepository = personalities,
        storageStatus = MutableStateFlow(StorageStatus.AVAILABLE),
    )

    private var closed: List<RewriteEffect.Close> = emptyList()

    private var sheetShown by mutableStateOf(true)

    private fun showSheet(request: RewriteRequest, until: (RewriteUiState) -> Boolean = { it is RewriteUiState.Result }) {
        viewModel.start(request)
        compose.setContent {
            RewriteTheme {
                if (sheetShown) RewriteSheet(viewModel, onClose = { closed = closed + it })
            }
        }
        compose.waitUntil(TIMEOUT_MILLIS) { until(viewModel.state.value) }
    }

    @Test
    fun replaceClosesTheSheetWithTheResult() {
        showSheet(RewriteRequest(RewriteSource.Selection, "can u send the report", readOnly = false))

        compose.onNodeWithText(RESULT).assertIsDisplayed()
        compose.onNodeWithTag(RewriteSheetTags.PRIMARY_ACTION).performClick()

        compose.waitUntil(TIMEOUT_MILLIS) { closed.isNotEmpty() }
        assertEquals(listOf(RewriteEffect.Finish(RESULT)), closed)
        assertEquals(RewriteEffect.Finish(RESULT), viewModel.closing)
    }

    @Test
    fun copyPutsTheResultOnTheClipboardAndKeepsTheSheetOpen() {
        showSheet(RewriteRequest(RewriteSource.Share, "can u send the report", readOnly = true))

        compose.onNodeWithTag(RewriteSheetTags.PRIMARY_ACTION).performClick()
        compose.waitForIdle()

        val clipboard = context.getSystemService(ClipboardManager::class.java)
        assertEquals(RESULT, clipboard.primaryClip?.getItemAt(0)?.text?.toString())
        assertTrue(closed.isEmpty())
        assertNull(viewModel.closing)
    }

    @Test
    fun aDoubleTapOnShareOpensOneShareSheet() {
        showSheet(RewriteRequest(RewriteSource.Share, "can u send the report", readOnly = true))
        val app = shadowOf(ApplicationProvider.getApplicationContext<Application>())

        compose.onNodeWithText(context.getString(R.string.rewrite_share)).performClick()
        compose.onNodeWithText(context.getString(R.string.rewrite_share)).performClick()
        compose.waitForIdle()

        val chooser = app.nextStartedActivity
        assertEquals(Intent.ACTION_CHOOSER, chooser?.action)
        val shared = IntentCompat.getParcelableExtra(chooser, Intent.EXTRA_INTENT, Intent::class.java)
        assertEquals(RESULT, shared?.getStringExtra(Intent.EXTRA_TEXT))
        assertNull(app.nextStartedActivity)
    }

    @Test
    fun settingsInAnErrorClosesTheSheetAndOpensTheSettings() {
        rewrite.deltas = emptyList()
        rewrite.failure = RewriteError.InvalidKey(Provider.GEMINI, "API key not valid.", 400)
        showSheet(RewriteRequest(RewriteSource.Selection, "can u send the report", readOnly = false)) { it is RewriteUiState.Error }

        compose.onNodeWithText(context.getString(R.string.components_settings)).performClick()

        compose.waitUntil(TIMEOUT_MILLIS) { closed.isNotEmpty() }
        assertEquals(listOf(RewriteEffect.OpenSettings), closed)
    }

    @Test
    fun aSheetRecreatedWhileHidingLeavesTheCloseInTheViewModel() {
        showSheet(RewriteRequest(RewriteSource.Selection, "can u send the report", readOnly = false))
        compose.mainClock.autoAdvance = false

        compose.onNodeWithTag(RewriteSheetTags.PRIMARY_ACTION).performClick()
        compose.mainClock.advanceTimeByFrame()
        sheetShown = false
        compose.mainClock.advanceTimeByFrame()
        compose.mainClock.autoAdvance = true
        compose.waitForIdle()

        // The activity that replaces this one reads it and closes at once.
        assertTrue(closed.isEmpty())
        assertEquals(RewriteEffect.Finish(RESULT), viewModel.closing)
    }

    private companion object {
        const val RESULT = "Hi, can you send the report?"
        const val TIMEOUT_MILLIS = 5_000L
    }
}
