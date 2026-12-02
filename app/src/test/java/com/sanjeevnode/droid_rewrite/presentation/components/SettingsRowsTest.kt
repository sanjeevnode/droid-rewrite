package com.sanjeevnode.droid_rewrite.presentation.components

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.sanjeevnode.droid_rewrite.presentation.theme.RewriteTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class SettingsRowsTest {
    @get:Rule val compose = createComposeRule()

    @Test
    fun switchRowTogglesAsOneSwitch() {
        compose.setContent {
            RewriteTheme {
                var checked by remember { mutableStateOf(true) }
                SettingsSwitchRow(title = "Keep history", checked = checked, onCheckedChange = { checked = it })
            }
        }
        compose.onNodeWithText("Keep history")
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Switch))
            .assertIsOn()
            .performClick()
        compose.onNodeWithText("Keep history").assertIsOff()
    }

    @Test
    fun linkRowHandsItsUrlToTheCallback() {
        val opened = mutableListOf<String>()
        compose.setContent {
            RewriteTheme { SettingsLinkRow(title = "Source code", url = URL, onOpenUrl = { opened += it }) }
        }
        compose.onNodeWithText("github.com/sanjeevnode/droid-rewrite", useUnmergedTree = true).assertExists()
        compose.onNodeWithText("Source code").performClick()
        assertEquals(listOf(URL), opened)
    }

    private companion object {
        const val URL = "https://github.com/sanjeevnode/droid-rewrite"
    }
}
