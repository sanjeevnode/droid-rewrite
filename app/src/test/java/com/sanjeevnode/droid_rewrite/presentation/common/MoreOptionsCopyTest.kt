package com.sanjeevnode.droid_rewrite.presentation.common

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.sanjeevnode.droid_rewrite.R
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/**
 * Copy that shows the selection menu's overflow glyph, ⋮, must also name that button in words. TalkBack reads
 * the glyph as "vertical ellipsis" or skips it, and announces the button by Android's own description of it.
 * The copy joins the name and the glyph with no-break spaces so they wrap as one; those read as spaces.
 */
@RunWith(RobolectricTestRunner::class)
class MoreOptionsCopyTest {
    private val context: Context = ApplicationProvider.getApplicationContext()

    @Test
    fun copyWithTheOverflowGlyphNamesTheButtonAsTalkBackDoes() {
        val buttonName = context.getString(
            context.resources.getIdentifier("floating_toolbar_open_overflow_description", "string", "android"),
        )
        assertEquals("More options", buttonName)

        val strings = R.string::class.java.fields.associate { it.name to context.getString(it.getInt(null)) }
        assertTrue("No app strings found", strings.isNotEmpty())

        val glyphOnly = strings.filterValues { OVERFLOW_GLYPH in it && buttonName !in it.replace(NO_BREAK_SPACE, ' ') }
        assertEquals(emptyMap<String, String>(), glyphOnly)
    }

    private companion object {
        const val OVERFLOW_GLYPH = "\u22EE"
        const val NO_BREAK_SPACE = '\u00A0'
    }
}
