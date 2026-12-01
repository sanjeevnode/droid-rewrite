package com.sanjeevnode.droid_rewrite.presentation.components

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.text.style.TextDecoration
import com.sanjeevnode.droid_rewrite.domain.text.WordDiff
import com.sanjeevnode.droid_rewrite.presentation.theme.RewriteColors
import com.sanjeevnode.droid_rewrite.presentation.theme.RewriteTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class CompareTextTest {
    @get:Rule val compose = createComposeRule()

    private val colors = RewriteColors(
        seal = Color.Red,
        onSeal = Color.White,
        success = Color.Green,
        onSuccess = Color.White,
        successContainer = Color.Green,
        onSuccessContainer = Color.Black,
        diffAdd = Color.Yellow,
        onDiffAdd = Color.Black,
        diffRemove = Color.Gray,
    )

    @Test
    fun changedWordsAreStyledButTheirTrailingSpaceIsNot() {
        val diff = WordDiff.diff("a quick fox", "a slow fox")

        val original = diff.original.toAnnotatedString(colors)
        assertEquals("a quick fox", original.text)
        val removed = original.spanStyles.single()
        assertEquals("quick", original.text.substring(removed.start, removed.end))
        assertEquals(TextDecoration.LineThrough, removed.item.textDecoration)
        assertEquals(Color.Gray, removed.item.color)

        val result = diff.result.toAnnotatedString(colors)
        val added = result.spanStyles.single()
        assertEquals("slow", result.text.substring(added.start, added.end))
        assertEquals(Color.Yellow, added.item.background)
        assertEquals(Color.Black, added.item.color)
    }

    @Test
    fun showsBothSides() {
        compose.setContent { RewriteTheme { CompareText(original = "teh cat", result = "the cat") } }
        compose.onNodeWithText("teh cat").assertExists()
        compose.onNodeWithText("the cat").assertExists()
    }

    @Test
    fun showsAPrecomputedDiffAsItIs() {
        val diff = WordDiff.diff("one two", "one three")

        compose.setContent { RewriteTheme { CompareText(diff = diff) } }

        compose.onNodeWithText("one two").assertExists()
        compose.onNodeWithText("one three").assertExists()
    }
}
