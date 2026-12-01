package com.sanjeevnode.droid_rewrite.presentation.rewrite

import android.content.Context
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.filterToOne
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isSelected
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import com.sanjeevnode.droid_rewrite.R
import com.sanjeevnode.droid_rewrite.domain.model.DefaultPersonalities
import com.sanjeevnode.droid_rewrite.domain.model.Provider
import com.sanjeevnode.droid_rewrite.domain.model.RewriteError
import com.sanjeevnode.droid_rewrite.presentation.theme.RewriteTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** The sheet's states, rendered from the stateless content: loading, editable and read-only results, and an error. */
@RunWith(RobolectricTestRunner::class)
class RewriteSheetContentTest {
    @get:Rule val compose = createComposeRule()

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val events = RecordingEvents()

    private fun string(id: Int, vararg args: Any): String = context.getString(id, *args)

    private fun show(state: RewriteUiState) {
        compose.setContent {
            RewriteTheme {
                Surface {
                    Column(Modifier.fillMaxSize()) {
                        RewriteSheetContent(state = state, events = events)
                    }
                }
            }
        }
    }

    @Test
    fun loadingShowsTheOriginalAndAPoliteStatusLine() {
        show(
            RewriteUiState.Loading(
                original = ORIGINAL,
                personality = DefaultPersonalities.plainEnglish,
                modelDisplayName = "Gemini 3.5 Flash",
                personalities = DefaultPersonalities.initial,
                editable = true,
                showReadOnlyNote = false,
            ),
        )

        compose.onNodeWithText(ORIGINAL).assertIsDisplayed()
        compose.onNodeWithTag(RewriteSheetTags.STATUS)
            .assert(hasText("Rewriting with Gemini 3.5 Flash · Plain English (STE)"))
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.LiveRegion, LiveRegionMode.Polite))
        compose.onNodeWithTag(RewriteSheetTags.PRIMARY_ACTION).assertIsNotEnabled()
        compose.onNodeWithContentDescription(string(R.string.rewrite_retry)).assertIsEnabled()
    }

    @Test
    fun editableResultOffersReplaceAsTheMainAction() {
        show(result(editable = true))

        compose.onNodeWithText(RESULT).assertIsDisplayed()
        compose.onNodeWithText(string(R.string.rewrite_title_done)).assertIsDisplayed()
        compose.onNodeWithTag(RewriteSheetTags.MODEL_ID).assert(hasText(MODEL))
        compose.onNodeWithTag(RewriteSheetTags.PRIMARY_ACTION)
            .assert(hasText(string(R.string.rewrite_replace)))
            .assertIsEnabled()
            .performClick()
        compose.onNodeWithText(string(R.string.rewrite_copy)).performClick()
        compose.onNodeWithText(string(R.string.rewrite_share)).assertDoesNotExist()
        compose.onNodeWithText(string(R.string.rewrite_read_only_note)).assertDoesNotExist()

        assertEquals(listOf("replace", "copy"), events.calls)
    }

    @Test
    fun readOnlyResultMakesCopyTheMainActionWithShareAndNoReplace() {
        show(result(editable = false, note = true))

        compose.onNodeWithTag(RewriteSheetTags.PRIMARY_ACTION).assert(hasText(string(R.string.rewrite_copy))).performClick()
        compose.onNodeWithText(string(R.string.rewrite_share)).performClick()
        compose.onNodeWithText(string(R.string.rewrite_replace)).assertDoesNotExist()
        compose.onNodeWithText(string(R.string.rewrite_read_only_note)).assertIsDisplayed()

        assertEquals(listOf("copy", "share"), events.calls)
    }

    @Test
    fun sharedTextHasNoReadOnlyNote() {
        show(result(editable = false, note = false))

        compose.onNodeWithTag(RewriteSheetTags.PRIMARY_ACTION).assert(hasText(string(R.string.rewrite_copy)))
        compose.onNodeWithText(string(R.string.rewrite_read_only_note)).assertDoesNotExist()
    }

    @Test
    fun streamingResultWaitsBeforeItCanBeUsed() {
        show(result(editable = true, streaming = true))

        compose.onNodeWithText(RESULT, substring = true).assertIsDisplayed()
        compose.onNodeWithTag(RewriteSheetTags.PRIMARY_ACTION).assertIsNotEnabled()
        compose.onNodeWithText(string(R.string.rewrite_view_compare)).assertDoesNotExist()
        compose.onNodeWithContentDescription(string(R.string.rewrite_retry)).performClick()
        assertEquals(listOf("retry"), events.calls)
    }

    @Test
    fun copiedShowsTheConfirmation() {
        show(result(editable = false).copy(copied = true))

        compose.onNodeWithTag(RewriteSheetTags.PRIMARY_ACTION).assert(hasText(string(R.string.rewrite_copied)))
    }

    @Test
    fun compareToggleAndPersonalitySwitcherCallBack() {
        show(result(editable = true))

        compose.onNodeWithText(string(R.string.rewrite_view_compare)).performClick()
        compose.onNodeWithText("Shorter").assertDoesNotExist()
        compose.onNodeWithTag(RewriteSheetTags.SWITCHER).performClick()
        compose.onNodeWithText("Shorter").performClick()

        assertEquals(listOf("toggleCompare", "switch:starter-shorter"), events.calls)
    }

    @Test
    fun pickingTheCurrentPersonalityClosesTheSwitcherWithoutRerunning() {
        show(result(editable = true))

        compose.onNodeWithTag(RewriteSheetTags.SWITCHER).performClick()
        compose.onNodeWithText("Shorter").assertIsDisplayed()
        compose.onAllNodesWithText(DefaultPersonalities.plainEnglish.name).filterToOne(isSelected()).performClick()

        compose.onNodeWithText("Shorter").assertDoesNotExist()
        assertEquals(emptyList<String>(), events.calls)
    }

    @Test
    fun errorShowsTheHeadlineDetailsAndRetry() {
        val details = "HTTP 503 · $MODEL\nThe model is overloaded."
        show(
            RewriteUiState.Error(
                copy = ErrorCopy(
                    title = UiText.Res(R.string.rewrite_error_overloaded_title, listOf("Gemini")),
                    message = UiText.Res(R.string.rewrite_error_overloaded_message),
                    details = details,
                ),
            ),
        )

        compose.onNodeWithText("Gemini is busy right now", useUnmergedTree = true).assertIsDisplayed()
        compose.onNodeWithText(string(R.string.rewrite_error_overloaded_message), useUnmergedTree = true).assertIsDisplayed()
        compose.onNodeWithText(details).assertDoesNotExist()
        compose.onNodeWithText(string(R.string.components_details)).performClick()
        compose.onNodeWithText(details).assertIsDisplayed()

        compose.onNodeWithText(string(R.string.components_retry)).performClick()
        compose.onNodeWithText(string(R.string.components_settings)).performClick()
        assertEquals(listOf("retry", "openSettings"), events.calls)
    }

    @Test
    fun noModelOffersOpenSettingsAloneBecauseRetryWouldFailAgain() {
        show(RewriteUiState.Error(RewriteErrorCopy.of(RewriteError.NoModel(Provider.OPENAI))))

        compose.onNodeWithText("Choose an OpenAI model", useUnmergedTree = true).assertIsDisplayed()
        compose.onNodeWithText(string(R.string.components_retry)).assertDoesNotExist()
        compose.onNodeWithText(string(R.string.rewrite_open_settings)).performClick()
        assertEquals(listOf("openSettings"), events.calls)
    }

    @Test
    fun pickingRewritesWithTheChosenPersonality() {
        show(RewriteUiState.Picking(ORIGINAL, DefaultPersonalities.initial, DefaultPersonalities.PLAIN_ENGLISH_ID))

        compose.onNodeWithText(string(R.string.rewrite_title_pick)).assertIsDisplayed()
        compose.onNodeWithText("Professional").performClick()

        assertEquals(listOf("pick:starter-professional"), events.calls)
    }

    @Test
    fun emptyExplainsAndCloses() {
        show(RewriteUiState.Empty(RewriteSource.Clipboard))

        compose.onNodeWithText(string(R.string.rewrite_empty_clipboard)).assertIsDisplayed()
        compose.onNodeWithText(string(R.string.rewrite_close)).performClick()

        assertEquals(listOf("dismiss"), events.calls)
    }

    @Test
    fun textThatIsTooLongSaysHowLongItMayBeAndCloses() {
        show(RewriteUiState.TooLong(length = 48_210, limit = 20_000))

        compose.onNodeWithText(string(R.string.rewrite_too_long_title)).assertIsDisplayed()
        compose.onNodeWithText("Rewrite takes up to 20,000 characters at a time, and this text has 48,210. Try a shorter part.")
            .assertIsDisplayed()
        compose.onNodeWithText(string(R.string.rewrite_close)).performClick()

        assertEquals(listOf("dismiss"), events.calls)
    }

    @Test
    fun aPrivateClipboardSaysNothingWasSent() {
        show(RewriteUiState.Empty(RewriteSource.Clipboard, privateClip = true))

        compose.onNodeWithText(string(R.string.rewrite_private_clip_title)).assertIsDisplayed()
        compose.onNodeWithText(string(R.string.rewrite_private_clip_body)).assertIsDisplayed()
        compose.onNodeWithText(string(R.string.rewrite_empty_clipboard)).assertDoesNotExist()
        compose.onNodeWithText(string(R.string.rewrite_close)).performClick()

        assertEquals(listOf("dismiss"), events.calls)
    }

    private fun result(editable: Boolean, note: Boolean = false, streaming: Boolean = false) = RewriteUiState.Result(
        original = ORIGINAL,
        text = RESULT,
        streaming = streaming,
        personality = DefaultPersonalities.plainEnglish,
        modelId = MODEL,
        personalities = DefaultPersonalities.initial,
        editable = editable,
        showReadOnlyNote = note,
    )

    @Test
    fun storageUnavailableExplainsAndOffersOnlyOpenRewrite() {
        show(RewriteUiState.StorageUnavailable)

        compose.onNodeWithText(string(R.string.rewrite_storage_unavailable_title)).assertIsDisplayed()
        compose.onNodeWithText(string(R.string.rewrite_storage_unavailable_message)).assertIsDisplayed()
        compose.onNodeWithText(string(R.string.components_retry)).assertDoesNotExist()
        compose.onNodeWithText(string(R.string.rewrite_open_app)).performClick()

        assertEquals(listOf("openApp"), events.calls)
    }

    /** Records each event by name, in order. */
    private class RecordingEvents : RewriteSheetEvents {
        val calls = mutableListOf<String>()

        override fun pick(personalityId: String) {
            calls += "pick:$personalityId"
        }

        override fun retry() {
            calls += "retry"
        }

        override fun switchPersonality(personalityId: String) {
            calls += "switch:$personalityId"
        }

        override fun toggleCompare() {
            calls += "toggleCompare"
        }

        override fun replace() {
            calls += "replace"
        }

        override fun copy() {
            calls += "copy"
        }

        override fun share() {
            calls += "share"
        }

        override fun openSettings() {
            calls += "openSettings"
        }

        override fun openApp() {
            calls += "openApp"
        }

        override fun dismiss() {
            calls += "dismiss"
        }
    }

    private companion object {
        const val MODEL = "gemini-3.5-flash"
        const val ORIGINAL = "hey can u send me the report by tmrw"
        const val RESULT = "Hi, can you send me the report by tomorrow?"
    }
}
