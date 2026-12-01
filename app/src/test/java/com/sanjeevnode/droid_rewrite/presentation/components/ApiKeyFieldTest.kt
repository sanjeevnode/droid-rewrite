package com.sanjeevnode.droid_rewrite.presentation.components

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import com.sanjeevnode.droid_rewrite.R
import com.sanjeevnode.droid_rewrite.presentation.theme.RewriteTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class ApiKeyFieldTest {
    @get:Rule val compose = createComposeRule()

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val showKey = context.getString(R.string.components_show_key)
    private val hideKey = context.getString(R.string.components_hide_key)

    private var value by mutableStateOf(KEY)
    private var revealed by mutableStateOf(false)
    private var status: ApiKeyStatus by mutableStateOf(ApiKeyStatus.Idle)
    private var pastes = 0

    private fun setField() {
        compose.setContent {
            RewriteTheme {
                ApiKeyField(
                    value = value,
                    onValueChange = { value = it },
                    label = LABEL,
                    revealed = revealed,
                    onToggleReveal = { revealed = !revealed },
                    status = status,
                    onPaste = { pastes++ },
                    helperText = HELPER,
                )
            }
        }
    }

    private fun shownText(): String =
        compose.onNode(hasSetTextAction()).fetchSemanticsNode().config[SemanticsProperties.EditableText].text

    @Test
    fun keyIsMaskedUntilRevealed() {
        setField()
        compose.onNode(hasSetTextAction()).assert(SemanticsMatcher.keyIsDefined(SemanticsProperties.Password))
        assertEquals(MASK.toString().repeat(KEY.length), shownText())

        compose.onNodeWithContentDescription(showKey).performClick()
        assertTrue(revealed)
        assertEquals(KEY, shownText())

        compose.onNodeWithContentDescription(hideKey).performClick()
        assertFalse(revealed)
        assertEquals(MASK.toString().repeat(KEY.length), shownText())
    }

    @Test
    fun labelAndHelperTextAreExposed() {
        setField()
        compose.onNodeWithText(LABEL, useUnmergedTree = true).assertExists()
        compose.onNodeWithText(HELPER, useUnmergedTree = true).assertExists()
    }

    @Test
    fun emptyFieldOffersPasteInsteadOfReveal() {
        value = ""
        setField()
        compose.onNodeWithContentDescription(showKey).assertDoesNotExist()
        compose.onNodeWithText(context.getString(R.string.components_paste)).performClick()
        assertEquals(1, pastes)
    }

    @Test
    fun statusLineFollowsTheTestResult() {
        status = ApiKeyStatus.Valid(modelCount = 12)
        setField()
        val valid = context.resources.getQuantityString(R.plurals.components_key_valid, 12, 12)
        compose.onNodeWithText(valid, useUnmergedTree = true).assertExists()

        status = ApiKeyStatus.Invalid("Gemini did not accept this key.")
        compose.onNodeWithText("Gemini did not accept this key.", useUnmergedTree = true).assertExists()
        compose.onNodeWithText(valid, useUnmergedTree = true).assertDoesNotExist()
    }

    private companion object {
        const val KEY = "AIzaSyTestKey123"
        const val LABEL = "Gemini API key"
        const val HELPER = "Sent only to Google."
        const val MASK = '\u2022'
    }
}
