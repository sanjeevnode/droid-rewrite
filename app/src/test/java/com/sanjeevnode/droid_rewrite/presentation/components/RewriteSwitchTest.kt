package com.sanjeevnode.droid_rewrite.presentation.components

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import com.sanjeevnode.droid_rewrite.domain.model.ThemeMode
import com.sanjeevnode.droid_rewrite.presentation.theme.RewriteTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class RewriteSwitchTest {
    @get:Rule val compose = createComposeRule()

    private val isSwitch = SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Switch)

    @Test
    fun clickTogglesAndExposesSwitchRoleAndState() {
        compose.setContent {
            RewriteTheme(themeMode = ThemeMode.LIGHT) {
                var checked by remember { mutableStateOf(false) }
                RewriteSwitch(checked = checked, onCheckedChange = { checked = it }, modifier = Modifier.testTag(TAG))
            }
        }
        compose.onNodeWithTag(TAG).assert(isSwitch).assertIsOff()
        compose.onNodeWithTag(TAG).performClick()
        compose.onNodeWithTag(TAG).assertIsOn()
        compose.onNodeWithTag(TAG).performClick()
        compose.onNodeWithTag(TAG).assertIsOff()
    }

    @Test
    fun disabledSwitchDoesNotToggle() {
        var changes = 0
        compose.setContent {
            RewriteTheme {
                RewriteSwitch(checked = true, onCheckedChange = { changes++ }, modifier = Modifier.testTag(TAG), enabled = false)
            }
        }
        compose.onNodeWithTag(TAG).assertIsNotEnabled().assertIsOn().performClick()
        assertEquals(0, changes)
    }

    private companion object {
        const val TAG = "switch"
    }
}
