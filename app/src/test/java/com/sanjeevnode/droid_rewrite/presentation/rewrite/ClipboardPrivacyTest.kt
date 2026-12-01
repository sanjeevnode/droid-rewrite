package com.sanjeevnode.droid_rewrite.presentation.rewrite

import android.content.ClipData
import android.content.ClipDescription
import android.content.ClipboardManager
import android.content.Context
import android.os.PersistableBundle
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** A clip marked private (a copied password) is recognised from its description alone. */
@RunWith(RobolectricTestRunner::class)
class ClipboardPrivacyTest {
    private val context: Context = ApplicationProvider.getApplicationContext()
    private val clipboard = context.getSystemService(ClipboardManager::class.java)

    private fun copy(text: String, sensitive: Boolean? = null) {
        val clip = ClipData.newPlainText("label", text)
        if (sensitive != null) {
            clip.description.extras = PersistableBundle().apply { putBoolean(EXTRA_IS_SENSITIVE, sensitive) }
        }
        clipboard.setPrimaryClip(clip)
    }

    @Test
    fun theKeyIsThePlatformsOwn() {
        assertEquals(ClipDescription.EXTRA_IS_SENSITIVE, EXTRA_IS_SENSITIVE)
    }

    @Test
    fun aClipMarkedSensitiveIsPrivate() {
        copy("hunter2-correct-horse", sensitive = true)

        assertTrue(context.clipboardIsPrivate())
    }

    @Test
    fun ordinaryClipsAndAnEmptyClipboardAreNot() {
        assertFalse(context.clipboardIsPrivate())

        copy("hey can u send me the report")
        assertFalse(context.clipboardIsPrivate())

        copy("hey can u send me the report", sensitive = false)
        assertFalse(context.clipboardIsPrivate())
    }
}
