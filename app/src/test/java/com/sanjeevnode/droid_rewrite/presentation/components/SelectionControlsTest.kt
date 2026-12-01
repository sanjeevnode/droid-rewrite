package com.sanjeevnode.droid_rewrite.presentation.components

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.sanjeevnode.droid_rewrite.R
import com.sanjeevnode.droid_rewrite.presentation.theme.RewriteTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class SelectionControlsTest {
    @get:Rule val compose = createComposeRule()

    private fun hasRole(role: Role) = SemanticsMatcher.expectValue(SemanticsProperties.Role, role)

    @Test
    fun navigationBarMarksTheSelectedTabAndReportsTaps() {
        val picks = mutableListOf<Int>()
        compose.setContent {
            RewriteTheme {
                var selected by remember { mutableIntStateOf(0) }
                RewriteNavigationBar(
                    items = NAV_ITEMS,
                    selectedIndex = selected,
                    onSelect = {
                        picks += it
                        selected = it
                    },
                )
            }
        }
        compose.onNodeWithText("Home").assert(hasRole(Role.Tab)).assertIsSelected()
        compose.onNodeWithText("Settings").assertIsNotSelected().performClick()
        compose.onNodeWithText("Settings").assertIsSelected()
        compose.onNodeWithText("Home").assertIsNotSelected()
        assertEquals(listOf(2), picks)
    }

    @Test
    fun segmentedToggleActsAsRadioButtons() {
        compose.setContent {
            RewriteTheme {
                var selected by remember { mutableIntStateOf(0) }
                RewriteSegmentedToggle(options = listOf("Result", "Compare"), selectedIndex = selected, onSelect = { selected = it })
            }
        }
        compose.onNodeWithText("Result").assert(hasRole(Role.RadioButton)).assertIsSelected()
        compose.onNodeWithText("Compare").assertIsNotSelected().performClick()
        compose.onNodeWithText("Compare").assertIsSelected()
        compose.onNodeWithText("Result").assertIsNotSelected()
    }

    private companion object {
        val NAV_ITEMS = listOf(
            RewriteNavItem("Home", R.drawable.ic_home, R.drawable.ic_home_filled),
            RewriteNavItem("Personalities", R.drawable.ic_theater_comedy, R.drawable.ic_theater_comedy_filled),
            RewriteNavItem("Settings", R.drawable.ic_settings, R.drawable.ic_settings_filled),
        )
    }
}
