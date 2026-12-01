package com.sanjeevnode.droid_rewrite.presentation.about

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.sanjeevnode.droid_rewrite.presentation.theme.RewriteTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class AboutScreenTest {
    @get:Rule val compose = createComposeRule()

    private val opened = mutableListOf<String>()
    private var licensesOpened = 0
    private var backs = 0

    private fun showAbout() = compose.setContent {
        RewriteTheme {
            AboutContent(
                versionName = "1.0.42",
                onBack = { backs++ },
                onOpenLicenses = { licensesOpened++ },
                onOpenUrl = { opened += it },
            )
        }
    }

    private fun tap(text: String) = compose.onNodeWithText(text).performScrollTo().performClick()

    @Test
    fun showsTheVersionAndTagline() {
        showAbout()

        compose.onNodeWithText("Version 1.0.42").assertIsDisplayed()
        compose.onNodeWithText("Rewrite selected text in any app with the AI model you choose.").assertIsDisplayed()
    }

    @Test
    fun developerAndProjectLinksOpenTheRightAddresses() {
        showAbout()

        tap("Website")
        tap("GitHub")
        tap("LinkedIn")
        tap("Source code")
        tap("Report a problem")

        assertEquals(
            listOf(
                "https://sanjeevnode.in",
                "https://github.com/sanjeevnode",
                "https://www.linkedin.com/in/sanjeevnode/",
                "https://github.com/sanjeevnode/droid-rewrite",
                "https://github.com/sanjeevnode/droid-rewrite/issues",
            ),
            opened,
        )
    }

    @Test
    fun licencesAndBackNavigate() {
        showAbout()

        tap("Open-source licences")
        compose.onNodeWithContentDescription("Back").performClick()

        assertEquals(1, licensesOpened)
        assertEquals(1, backs)
        assertEquals(emptyList<String>(), opened)
    }

    @Test
    fun footerPromisesPrivacy() {
        showAbout()

        compose.onNodeWithText("Your text goes only to the provider you pick. No ads, no analytics.").performScrollTo().assertIsDisplayed()
    }
}
