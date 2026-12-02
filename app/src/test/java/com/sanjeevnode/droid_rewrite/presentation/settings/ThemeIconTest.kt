package com.sanjeevnode.droid_rewrite.presentation.settings

import com.sanjeevnode.droid_rewrite.R
import com.sanjeevnode.droid_rewrite.domain.model.ThemeMode
import org.junit.Assert.assertEquals
import org.junit.Test

class ThemeIconTest {
    @Test
    fun eachThemeChoiceHasItsOwnIcon() {
        assertEquals(R.drawable.ic_brightness_auto, themeIcon(ThemeMode.SYSTEM))
        assertEquals(R.drawable.ic_light_mode, themeIcon(ThemeMode.LIGHT))
        assertEquals(R.drawable.ic_dark_mode, themeIcon(ThemeMode.DARK))
    }
}
