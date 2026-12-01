package com.sanjeevnode.droid_rewrite.presentation.rewrite

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Surface
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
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
 * The result sheet on phone widths and at large font sizes, with real text measurement (native graphics):
 * the personality chip and the model id move to their own line instead of being squeezed, and nothing is cut.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w480dp-h1000dp-mdpi")
class RewriteSheetLargeFontTest {
    @get:Rule val compose = createComposeRule()

    private fun show(widthDp: Int, fontScale: Float, personalityName: String = PERSONALITY, modelId: String = MODEL) {
        compose.setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density, fontScale)) {
                RewriteTheme {
                    Surface {
                        Column(Modifier.width(widthDp.dp)) {
                            RewriteSheetContent(
                                state = RewriteUiState.Result(
                                    original = "hey can u send me the report",
                                    text = "Hi, can you send me the report?",
                                    streaming = false,
                                    personality = DefaultPersonalities.plainEnglish.copy(name = personalityName),
                                    modelId = modelId,
                                    personalities = DefaultPersonalities.initial,
                                    editable = true,
                                    showReadOnlyNote = false,
                                ),
                                events = NoEvents,
                            )
                        }
                    }
                }
            }
        }
    }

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

    private object NoEvents : RewriteSheetEvents {
        override fun pick(personalityId: String) = Unit
        override fun retry() = Unit
        override fun switchPersonality(personalityId: String) = Unit
        override fun toggleCompare() = Unit
        override fun replace() = Unit
        override fun copy() = Unit
        override fun share() = Unit
        override fun openSettings() = Unit
        override fun dismiss() = Unit
    }

    private companion object {
        const val PERSONALITY = "Plain English (STE)"
        const val MODEL = "gemini-3.5-flash"
        const val LONG_MODEL = "gemini-3.8-flash-preview"
    }
}
