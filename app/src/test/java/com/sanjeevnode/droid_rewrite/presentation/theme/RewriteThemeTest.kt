package com.sanjeevnode.droid_rewrite.presentation.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.assertIsDisplayed
import com.sanjeevnode.droid_rewrite.domain.model.ThemeMode
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class RewriteThemeTest {
    @get:Rule val compose = createComposeRule()

    @Test
    fun lightThemeUsesShinshuPrimaryAndShironeriPaper() {
        var primary = 0L
        var surface = 0L
        compose.setContent {
            RewriteTheme(themeMode = ThemeMode.LIGHT) {
                primary = MaterialTheme.colorScheme.primary.value.toLong()
                surface = MaterialTheme.colorScheme.surface.value.toLong()
                Text("Rewrite")
            }
        }
        compose.onNodeWithText("Rewrite").assertIsDisplayed()
        assertEquals(NipponColors.shinshu.value.toLong(), primary)
        assertEquals(NipponColors.shironeri.value.toLong(), surface)
    }

    @Test
    fun shapesAreSquareNeverRound() {
        var largest = ""
        compose.setContent {
            RewriteTheme(themeMode = ThemeMode.DARK) { largest = MaterialTheme.shapes.extraExtraLarge.toString() }
        }
        assertEquals(RewriteShapes.lg.toString(), largest)
    }
}
