package com.sanjeevnode.droid_rewrite.presentation.home

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Surface
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.sanjeevnode.droid_rewrite.domain.model.Provider
import com.sanjeevnode.droid_rewrite.presentation.theme.RewriteTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * A provider without a key in the provider sheet, at 200% font on a 360dp phone (312dp of sheet content), with
 * real text measurement: "Add key in Settings" moves under the name instead of squeezing it to nothing.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w480dp-h1000dp-mdpi")
class ProviderRowLargeFontTest {
    @get:Rule val compose = createComposeRule()

    private fun show(fontScale: Float) {
        compose.setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density, fontScale)) {
                RewriteTheme {
                    Surface {
                        Box(Modifier.width(SHEET_CONTENT_WIDTH.dp)) {
                            ProviderRow(Provider.ANTHROPIC, selected = false, hasKey = false, modelId = null, onSelect = {}, onAddKey = {})
                        }
                    }
                }
            }
        }
    }

    private fun lineCountOf(text: String): Int {
        val layouts = mutableListOf<TextLayoutResult>()
        compose.onNodeWithText(text, useUnmergedTree = true).fetchSemanticsNode().config[SemanticsActions.GetTextLayoutResult].action?.invoke(layouts)
        return layouts.single().lineCount
    }

    @Test
    fun atTwiceTheFontSizeTheNameStaysOnOneLineAndTheButtonMovesBelow() {
        show(fontScale = 2f)

        assertEquals(1, lineCountOf("Anthropic"))
        assertEquals(1, lineCountOf("No key"))
        val name = compose.onNodeWithText("Anthropic", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
        val button = compose.onNodeWithText("Add key in Settings", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
        assertTrue("the button is under the name", button.top >= name.bottom)
    }

    @Test
    fun atTheDefaultFontSizeEverythingFitsOnOneLine() {
        show(fontScale = 1f)

        val name = compose.onNodeWithText("Anthropic", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
        val button = compose.onNodeWithText("Add key in Settings", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
        assertTrue("the button is beside the name", button.left >= name.right)
    }

    private companion object {
        /** A 360dp phone less the sheet's 24dp side padding. */
        const val SHEET_CONTENT_WIDTH = 312
    }
}
