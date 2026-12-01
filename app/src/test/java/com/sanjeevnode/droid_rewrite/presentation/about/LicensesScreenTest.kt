package com.sanjeevnode.droid_rewrite.presentation.about

import android.content.Context
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.test.core.app.ApplicationProvider
import com.sanjeevnode.droid_rewrite.presentation.theme.RewriteTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class LicensesScreenTest {
    @get:Rule val compose = createComposeRule()

    private val opened = mutableListOf<String>()

    private fun showLicences() = compose.setContent {
        RewriteTheme { LicensesContent(onBack = {}, onOpenUrl = { opened += it }) }
    }

    private fun scrollTo(text: String) = compose.onNode(hasScrollAction()).performScrollToNode(hasText(text))

    /** Licence texts load off the main thread, so keep trying until [text] can be scrolled to. */
    private fun waitToScrollTo(text: String) = compose.waitUntil(timeoutMillis = 5_000) {
        try {
            compose.onNode(hasScrollAction()).performScrollToNode(hasText(text, substring = true))
            true
        } catch (_: AssertionError) {
            false
        }
    }

    @Test
    fun everyDependencyAndAssetIsListedWithItsLicence() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        showLicences()

        OpenSourceProjects.all.forEach { project ->
            val name = context.getString(project.nameRes)
            scrollTo(name)
            compose.onNodeWithText(name).assertExists()
        }
        val names = OpenSourceProjects.all.map { context.getString(it.nameRes) }
        listOf(
            "AndroidX Core", "AndroidX Activity", "AndroidX Lifecycle", "AndroidX Navigation", "AndroidX DataStore",
            "AndroidX Compose", "Kotlin standard library", "kotlinx.coroutines", "Reorderable", "Manrope font", "Material Symbols",
        ).forEach { assertTrue("$it is listed", it in names) }
        assertEquals(LicenseText.OFL_1_1, OpenSourceProjects.all.single { it.artifact.endsWith("manrope.ttf") }.license)
        assertTrue(OpenSourceProjects.all.all { it.url.startsWith("https://") })
    }

    @Test
    fun tappingAProjectOpensItsPage() {
        showLicences()

        scrollTo("Reorderable")
        compose.onNodeWithText("Reorderable").performClick()

        assertEquals(listOf("https://github.com/Calvin-LL/Reorderable"), opened)
    }

    @Test
    fun licenceTextsExpand() {
        showLicences()

        scrollTo("SIL Open Font License 1.1")
        compose.onNodeWithText("SIL Open Font License 1.1").performClick()
        waitToScrollTo("SIL OPEN FONT LICENSE Version 1.1")

        scrollTo("Apache License 2.0")
        compose.onNodeWithText("Apache License 2.0").performClick()
        waitToScrollTo("TERMS AND CONDITIONS FOR USE")
    }

    @Test
    fun licenceTextsSplitIntoParagraphs() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        LicenseText.entries.forEach { license ->
            val text = context.resources.openRawResource(license.textRes).bufferedReader().use { it.readText() }
            assertTrue(paragraphsOf(text).size > 10)
        }
        assertEquals(listOf("One", "Two\nlines", "Three"), paragraphsOf("One\n\nTwo\nlines\r\n \r\nThree\n"))
    }
}
