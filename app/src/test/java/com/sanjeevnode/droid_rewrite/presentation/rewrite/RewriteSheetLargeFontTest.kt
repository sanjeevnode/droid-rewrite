package com.sanjeevnode.droid_rewrite.presentation.rewrite

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Surface
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.sanjeevnode.droid_rewrite.R
import com.sanjeevnode.droid_rewrite.domain.model.DefaultPersonalities
import com.sanjeevnode.droid_rewrite.presentation.theme.RewriteTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * The sheet on phone sizes and at large font sizes, with real text measurement (native graphics): the
 * personality chip and the model id move to their own line instead of being squeezed, and on a short sheet the
 * text keeps room to be read while every button stays reachable by scrolling.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w480dp-h1000dp-mdpi")
class RewriteSheetLargeFontTest {
    @get:Rule val compose = createComposeRule()

    private val events = RecordingEvents()

    private fun show(widthDp: Int, fontScale: Float, personalityName: String = PERSONALITY, modelId: String = MODEL) = show(
        state = result(text = "Hi, can you send me the report?", modelId = modelId, personalityName = personalityName),
        widthDp = widthDp,
        fontScale = fontScale,
    )

    /** [state] in a sheet [widthDp] wide and, when given, [heightDp] tall (the room a sheet has on a small phone). */
    private fun show(state: RewriteUiState, widthDp: Int, fontScale: Float, heightDp: Int? = null) {
        compose.setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density, fontScale)) {
                RewriteTheme {
                    Surface {
                        val size = Modifier.width(widthDp.dp).then(if (heightDp != null) Modifier.height(heightDp.dp) else Modifier)
                        Column(size) {
                            RewriteSheetContent(state = state, events = events)
                        }
                    }
                }
            }
        }
    }

    private fun result(
        text: String,
        modelId: String = MODEL,
        personalityName: String = PERSONALITY,
        editable: Boolean = true,
        note: Boolean = false,
    ) = RewriteUiState.Result(
        original = "hey can u send me the report",
        text = text,
        streaming = false,
        personality = DefaultPersonalities.plainEnglish.copy(name = personalityName),
        modelId = modelId,
        personalities = DefaultPersonalities.initial,
        editable = editable,
        showReadOnlyNote = note,
    )

    private fun SemanticsNode.textLayout(): TextLayoutResult {
        val results = mutableListOf<TextLayoutResult>()
        config[SemanticsActions.GetTextLayoutResult].action?.invoke(results)
        return results.single()
    }

    private fun chipLabel() = compose.onNodeWithText(PERSONALITY, useUnmergedTree = true).fetchSemanticsNode()

    private fun modelId() = compose.onNodeWithTag(RewriteSheetTags.MODEL_ID).fetchSemanticsNode()

    private fun bounds(text: String): Rect = compose.onNodeWithText(text, useUnmergedTree = true).fetchSemanticsNode().boundsInRoot

    @Test
    fun onAWidePhoneTheHeaderAndTheModelRowStayOnOneLine() {
        show(widthDp = 412, fontScale = 1f)

        val title = bounds("Rewritten")
        val chip = chipLabel().boundsInRoot
        assertTrue("chip beside the title", chip.top < title.bottom && chip.left > title.right)
        assertEquals(1, chipLabel().textLayout().lineCount)
        assertFalse(modelId().textLayout().isLineEllipsized(0))
        assertTrue("model id beside the toggle", modelId().boundsInRoot.left > bounds("Compare").right)
    }

    @Test
    fun onANarrowPhoneTheChipAndModelIdMoveDownInsteadOfShrinking() {
        show(widthDp = 360, fontScale = 1f, modelId = LONG_MODEL)

        assertEquals(1, chipLabel().textLayout().lineCount)
        assertTrue("chip below the title", chipLabel().boundsInRoot.top >= bounds("Rewritten").bottom)
        assertFalse(modelId().textLayout().isLineEllipsized(0))
    }

    @Test
    fun atTwiceTheFontSizeNothingIsSqueezedOrCut() {
        show(widthDp = 412, fontScale = 2f)

        assertEquals(1, chipLabel().textLayout().lineCount)
        assertFalse(modelId().textLayout().isLineEllipsized(0))
        assertEquals(1, compose.onNodeWithText("Replace", useUnmergedTree = true).fetchSemanticsNode().textLayout().lineCount)
        assertEquals(1, compose.onNodeWithText("Copy", useUnmergedTree = true).fetchSemanticsNode().textLayout().lineCount)
    }

    @Test
    fun aModelIdWiderThanTheSheetIsEllipsizedOnOneLine() {
        show(widthDp = 360, fontScale = 2f, modelId = "gemini-3.8-flash-lite-preview-09-2026-experimental")

        val layout = modelId().textLayout()
        assertEquals(1, layout.lineCount)
        assertTrue(layout.isLineEllipsized(0))
    }

    @Test
    fun onAShortSheetTheResultKeepsRoomToReadAndTheActionsScrollIntoView() {
        val text = "Hi, can you send me the report by tomorrow? I need it for the meeting with the whole team on Friday."
        show(result(text, editable = false, note = true), widthDp = 360, fontScale = 2f, heightDp = SHORT_SHEET)

        val card = compose.onNodeWithText(text, substring = true, useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
        assertTrue("the text card keeps at least 2 lines (${card.height}dp)", card.height >= 2 * LINE_HEIGHT_AT_200)
        compose.onNodeWithTag(RewriteSheetTags.PRIMARY_ACTION).performScrollTo().assertIsDisplayed().performClick()
        assertEquals(listOf("copy"), events.calls)
    }

    @Test
    fun onAShortSheetTheErrorDetailsNeverHideRetry() {
        val error = RewriteUiState.Error(
            ErrorCopy(
                title = UiText.Res(R.string.rewrite_error_overloaded_title, listOf("Gemini")),
                message = UiText.Res(R.string.rewrite_error_overloaded_message),
                details = "HTTP 503 · gemini-3.5-flash\nThe model is overloaded. Please try again later.",
            ),
        )
        show(error, widthDp = 360, fontScale = 2f, heightDp = SHORT_SHEET)

        compose.onNodeWithText("Details").performClick()
        compose.onNodeWithText("Retry").performScrollTo().assertIsDisplayed().performClick()
        assertEquals(listOf("retry"), events.calls)
    }

    @Test
    fun onAShortSheetThePickerStillOffersThePersonalities() {
        val picking = RewriteUiState.Picking(
            original = "hey can u send me the report by tmrw, need it for the meeting thx a lot, see you there",
            personalities = DefaultPersonalities.initial,
            activeId = DefaultPersonalities.PLAIN_ENGLISH_ID,
        )
        show(picking, widthDp = 360, fontScale = 2f, heightDp = SHORT_SHEET)

        compose.onNodeWithText(PERSONALITY).performScrollTo().assertIsDisplayed().performClick()
        assertEquals(listOf("pick:${DefaultPersonalities.PLAIN_ENGLISH_ID}"), events.calls)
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
        const val PERSONALITY = "Plain English (STE)"
        const val MODEL = "gemini-3.5-flash"
        const val LONG_MODEL = "gemini-3.8-flash-preview"

        /** The height a sheet has on a 640dp phone, below the status bar and above the navigation bar (dp = px here). */
        const val SHORT_SHEET = 560

        /** RewriteTextStyles.rewriteText's 28sp line height at 200%. */
        const val LINE_HEIGHT_AT_200 = 56f
    }
}
