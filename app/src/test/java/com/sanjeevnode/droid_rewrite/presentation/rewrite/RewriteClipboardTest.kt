package com.sanjeevnode.droid_rewrite.presentation.rewrite

import android.content.ClipData
import android.content.ClipDescription
import android.content.ClipboardManager
import android.content.Context
import android.net.Uri
import android.os.PersistableBundle
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** What "Rewrite clipboard" takes from the clipboard: only text, and nothing from a clip marked private. */
@RunWith(RobolectricTestRunner::class)
class RewriteClipboardTest {
    private val context: Context = ApplicationProvider.getApplicationContext()
    private val clipboard = context.getSystemService(ClipboardManager::class.java)

    private fun copy(text: String, sensitive: Boolean? = null) {
        val clip = ClipData.newPlainText("label", text)
        if (sensitive != null) {
            clip.description.extras = PersistableBundle().apply { putBoolean(EXTRA_IS_SENSITIVE, sensitive) }
        }
        clipboard.setPrimaryClip(clip)
    }

    private fun copyLink(mimeType: String, uri: String) =
        clipboard.setPrimaryClip(ClipData("label", arrayOf(mimeType), ClipData.Item(Uri.parse(uri))))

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
    fun ordinaryClipsAndAnEmptyClipboardAreNotPrivate() {
        assertFalse(context.clipboardIsPrivate())

        copy("hey can u send me the report")
        assertFalse(context.clipboardIsPrivate())

        copy("hey can u send me the report", sensitive = false)
        assertFalse(context.clipboardIsPrivate())
    }

    @Test
    fun copiedTextIsRewritten() {
        copy("hey can u send me the report")
        assertEquals("hey can u send me the report", context.clipboardTextToRewrite())

        clipboard.setPrimaryClip(ClipData.newHtmlText("label", "hey there", "<b>hey</b> there"))
        assertEquals("hey there", context.clipboardTextToRewrite())
    }

    @Test
    fun copiedImagesAndFilesAreNotSentAsTheirLinks() {
        // coerceToText would return these addresses as the clip's text.
        copyLink("image/png", "https://photos.example.com/42.png")
        assertNull(context.clipboardTextToRewrite())

        copyLink(ClipDescription.MIMETYPE_TEXT_URILIST, "https://files.example.com/medical-report.pdf")
        assertNull(context.clipboardTextToRewrite())

        copyLink("image/png", "content://media/external/images/media/42")
        assertNull(context.clipboardTextToRewrite())
    }

    @Test
    fun anEmptyOrBlankClipboardHasNothingToRewrite() {
        assertNull(context.clipboardTextToRewrite())

        copy("  \n ")
        assertNull(context.clipboardTextToRewrite())
    }
}
