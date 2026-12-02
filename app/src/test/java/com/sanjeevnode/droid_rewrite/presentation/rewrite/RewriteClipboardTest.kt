package com.sanjeevnode.droid_rewrite.presentation.rewrite

import android.content.ClipData
import android.content.ClipDescription
import android.content.ClipboardManager
import android.content.ContentProvider
import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.os.PersistableBundle
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import java.io.File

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
        assertEquals(ClipboardText.Inline("hey can u send me the report"), context.clipboardText())

        clipboard.setPrimaryClip(ClipData.newHtmlText("label", "hey there", "<b>hey</b> there"))
        assertEquals(ClipboardText.Inline("hey there"), context.clipboardText())
    }

    @Test
    fun copiedImagesAndFilesAreNotSentAsTheirLinks() {
        // coerceToText would return these addresses as the clip's text.
        copyLink("image/png", "https://photos.example.com/42.png")
        assertNull(context.clipboardText())

        copyLink(ClipDescription.MIMETYPE_TEXT_URILIST, "https://files.example.com/medical-report.pdf")
        assertNull(context.clipboardText())

        copyLink("image/png", "content://media/external/images/media/42")
        assertNull(context.clipboardText())
    }

    @Test
    fun aCopiedTextDocumentIsALinkToReadLaterNotReadOnTheSpot() {
        Robolectric.setupContentProvider(TextFileProvider::class.java, AUTHORITY)
        TextFileProvider.content = "hey can u send me the report"
        TextFileProvider.opened = 0
        copyLink("text/plain", "content://$AUTHORITY/notes.txt")

        assertEquals(ClipboardText.Linked(Uri.parse("content://$AUTHORITY/notes.txt")), context.clipboardText())
        assertEquals(0, TextFileProvider.opened)
    }

    @Test
    fun theTextBehindALinkIsReadUpToJustPastTheLimit() = runTest {
        Robolectric.setupContentProvider(TextFileProvider::class.java, AUTHORITY)
        TextFileProvider.content = "hey can u send me the report"
        val uri = Uri.parse("content://$AUTHORITY/notes.txt")
        val io = StandardTestDispatcher(testScheduler)

        assertEquals("hey can u send me the report", context.readLinkedText(uri, maxChars = 100, io = io))

        TextFileProvider.content = "x".repeat(50_000)
        assertEquals(101, context.readLinkedText(uri, maxChars = 100, io = io)?.length)
    }

    @Test
    fun aLinkThatCannotBeReadHasNoTextRatherThanAnErrorMessage() = runTest {
        val io = StandardTestDispatcher(testScheduler)
        assertNull(context.readLinkedText(Uri.parse("content://$AUTHORITY.missing/notes.txt"), maxChars = 100, io = io))

        Robolectric.setupContentProvider(TextFileProvider::class.java, AUTHORITY)
        TextFileProvider.content = "  \n "
        assertNull(context.readLinkedText(Uri.parse("content://$AUTHORITY/blank.txt"), maxChars = 100, io = io))
    }

    @Test
    fun anEmptyOrBlankClipboardHasNothingToRewrite() {
        assertNull(context.clipboardText())

        copy("  \n ")
        assertNull(context.clipboardText())
    }

    /** Serves [content] as a text file, counting how often it is opened. */
    class TextFileProvider : ContentProvider() {
        override fun onCreate() = true

        override fun getType(uri: Uri) = "text/plain"

        override fun openFile(uri: Uri, mode: String): ParcelFileDescriptor {
            opened++
            val file = File.createTempFile("clip", ".txt").apply { writeText(content); deleteOnExit() }
            return ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
        }

        override fun query(uri: Uri, projection: Array<out String>?, selection: String?, args: Array<out String>?, sort: String?): Cursor? = null

        override fun insert(uri: Uri, values: ContentValues?): Uri? = null

        override fun delete(uri: Uri, selection: String?, args: Array<out String>?) = 0

        override fun update(uri: Uri, values: ContentValues?, selection: String?, args: Array<out String>?) = 0

        companion object {
            var content = ""
            var opened = 0
        }
    }

    private companion object {
        const val AUTHORITY = "com.sanjeevnode.droid_rewrite.test.clips"
    }
}
