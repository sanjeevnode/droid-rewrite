package com.sanjeevnode.droid_rewrite.presentation.rewrite

import android.content.Intent
import android.text.SpannableString
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class RewriteIntentsTest {

    @Test
    fun processTextIsAnEditableSelection() {
        val intent = Intent(Intent.ACTION_PROCESS_TEXT)
            .setType("text/plain")
            .putExtra(Intent.EXTRA_PROCESS_TEXT, SpannableString("hey there"))

        val request = intent.toRewriteRequest()

        assertEquals(RewriteRequest(RewriteSource.Selection, "hey there", readOnly = false), request)
        assertTrue(request.canReplace)
        assertFalse(request.showsReadOnlyNote)
        assertFalse(request.needsClipboard)
    }

    @Test
    fun readOnlyProcessTextCannotReplaceAndExplainsWhy() {
        val intent = Intent(Intent.ACTION_PROCESS_TEXT)
            .putExtra(Intent.EXTRA_PROCESS_TEXT, "hey there")
            .putExtra(Intent.EXTRA_PROCESS_TEXT_READONLY, true)

        val request = intent.toRewriteRequest()

        assertEquals(RewriteRequest(RewriteSource.Selection, "hey there", readOnly = true), request)
        assertFalse(request.canReplace)
        assertTrue(request.showsReadOnlyNote)
    }

    @Test
    fun processTextWithoutTextIsEmpty() {
        assertEquals("", Intent(Intent.ACTION_PROCESS_TEXT).toRewriteRequest().text)
    }

    @Test
    fun sendIsAlwaysReadOnlyWithoutTheNote() {
        val intent = Intent(Intent.ACTION_SEND)
            .setType("text/plain")
            .putExtra(Intent.EXTRA_TEXT, "shared words")
            .putExtra(Intent.EXTRA_PROCESS_TEXT_READONLY, false)

        val request = intent.toRewriteRequest()

        assertEquals(RewriteRequest(RewriteSource.Share, "shared words", readOnly = true), request)
        assertFalse(request.canReplace)
        assertFalse(request.showsReadOnlyNote)
    }

    @Test
    fun clipboardActionWaitsForTheClipboard() {
        val request = Intent(RewriteRequest.ACTION_REWRITE_CLIPBOARD).toRewriteRequest()

        assertEquals(RewriteRequest(RewriteSource.Clipboard, null, readOnly = true), request)
        assertTrue(request.needsClipboard)
        assertFalse(request.canReplace)
        assertFalse(request.showsReadOnlyNote)

        val read = request.withText("copied words")
        assertEquals("copied words", read.text)
        assertFalse(read.needsClipboard)
        assertEquals("", request.withText(null).text)

        val private = request.withPrivateClip()
        assertTrue(private.privateClip)
        assertEquals("", private.text)
        assertFalse(private.needsClipboard)
        assertFalse(read.privateClip)
    }

    @Test
    fun clipboardActionMatchesTheManifestAndShortcut() {
        assertEquals("com.sanjeevnode.droid_rewrite.action.REWRITE_CLIPBOARD", RewriteRequest.ACTION_REWRITE_CLIPBOARD)
    }

    @Test
    fun unknownLaunchesHaveNothingToRewrite() {
        for (intent in listOf(null, Intent(), Intent(Intent.ACTION_MAIN))) {
            val request = intent.toRewriteRequest()
            assertEquals("", request.text)
            assertFalse(request.canReplace)
            assertFalse(request.needsClipboard)
        }
    }

    @Test
    fun aSelectionWhoseCallerExpectsNoResultIsReadOnly() {
        val editable = RewriteRequest(RewriteSource.Selection, "text", readOnly = false)

        val fromNotes = editable.forCaller("com.example.notes")
        assertTrue(fromNotes.canReplace)
        assertEquals("com.example.notes", fromNotes.callerPackage)
        val noResult = editable.forCaller(null)
        assertFalse(noResult.canReplace)
        assertTrue(noResult.showsReadOnlyNote)

        val shared = RewriteRequest(RewriteSource.Share, "text", readOnly = true)
        assertEquals(shared, shared.forCaller(null))
    }
}
