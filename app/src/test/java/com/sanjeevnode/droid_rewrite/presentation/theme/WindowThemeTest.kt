package com.sanjeevnode.droid_rewrite.presentation.theme

import android.content.Context
import android.view.ContextThemeWrapper
import androidx.test.core.app.ApplicationProvider
import com.sanjeevnode.droid_rewrite.R
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** The window themes Android draws before Compose: the splash and the platform text fields follow the brand. */
@RunWith(RobolectricTestRunner::class)
class WindowThemeTest {
    private fun color(theme: Int, attr: Int): Int {
        val context = ContextThemeWrapper(ApplicationProvider.getApplicationContext<Context>(), theme)
        val values = context.obtainStyledAttributes(intArrayOf(attr))
        return try {
            values.getColor(0, 0)
        } finally {
            values.recycle()
        }
    }

    @Test
    @Config(qualifiers = "notnight")
    fun theSplashIsPaperInLightMode() {
        assertEquals(WINDOW_LIGHT, color(R.style.Theme_Rewrite_Launch, android.R.attr.windowSplashScreenBackground))
    }

    @Test
    @Config(qualifiers = "night")
    fun theSplashIsInkInDarkMode() {
        assertEquals(WINDOW_DARK, color(R.style.Theme_Rewrite_Launch, android.R.attr.windowSplashScreenBackground))
    }

    @Test
    @Config(qualifiers = "notnight")
    fun platformTextFieldsUseTheBrandAccentNotTeal() {
        assertEquals(SHINSHU, color(R.style.Theme_Rewrite, android.R.attr.colorControlActivated))
        assertEquals(SHINSHU, color(R.style.Theme_Rewrite, android.R.attr.colorAccent))
    }

    @Test
    @Config(qualifiers = "night")
    fun platformTextFieldsUseTheDarkAccentInDarkMode() {
        assertEquals(SHINSHU_DARK, color(R.style.Theme_Rewrite, android.R.attr.colorControlActivated))
    }

    private companion object {
        const val WINDOW_LIGHT = 0xFFFCFAF2.toInt()
        const val WINDOW_DARK = 0xFF131410.toInt()
        const val SHINSHU = 0xFFAB3B3A.toInt()
        const val SHINSHU_DARK = 0xFFFFB3AD.toInt()
    }
}
