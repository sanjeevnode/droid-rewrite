package com.sanjeevnode.droid_rewrite.presentation.components

import androidx.compose.material3.Text
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.text.buildAnnotatedString
import com.sanjeevnode.droid_rewrite.presentation.theme.RewriteTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class StreamingCaretTest {
    @get:Rule val compose = createComposeRule()

    @Test
    fun caretIsAppendedAsOneInlinePlaceholderAfterTheText() {
        val text = buildAnnotatedString {
            append(STREAMED)
            appendStreamingCaret()
        }
        assertTrue(text.text.startsWith(STREAMED))
        val caret = text.getStringAnnotations(0, text.length).single()
        assertEquals(STREAMING_CARET_ID, caret.item)
        assertEquals(STREAMED.length, caret.start)
        assertEquals(text.length, caret.end)
    }

    @Test
    fun streamedTextRendersWithTheCaret() {
        compose.setContent {
            RewriteTheme {
                Text(
                    text = buildAnnotatedString {
                        append(STREAMED)
                        appendStreamingCaret()
                    },
                    inlineContent = streamingCaretInlineContent(),
                )
            }
        }
        compose.onNodeWithText(STREAMED, substring = true).assertExists()
    }

    private companion object {
        const val STREAMED = "Hi team, I want to follow up on"
    }
}
