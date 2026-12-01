package com.sanjeevnode.droid_rewrite.presentation.rewrite

import android.content.ClipDescription
import android.content.ClipboardManager
import android.content.Context
import android.net.Uri
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.IOException
import java.io.Reader

/**
 * True when the clipboard's current clip is marked private: password managers and the system's own password
 * fields set `ClipDescription.EXTRA_IS_SENSITIVE` (Android 13+; apps set the same key on older versions).
 * Only the clip's description is read, so the private text itself is never touched. Like reading the clipboard,
 * this needs one of the app's windows to have focus on Android 10+.
 */
internal fun Context.clipboardIsPrivate(): Boolean {
    val description = getSystemService(ClipboardManager::class.java)?.primaryClipDescription ?: return false
    return description.extras?.getBoolean(EXTRA_IS_SENSITIVE, false) == true
}

/** The text "Rewrite clipboard" found on the clipboard. */
internal sealed interface ClipboardText {
    /** Text held in the clip itself, ready to use. */
    data class Inline(val text: String) : ClipboardText

    /** A link to text, such as a copied text document: read it with [readLinkedText], off the main thread. */
    data class Linked(val uri: Uri) : ClipboardText
}

/**
 * The clipboard's text to rewrite, or null when it is empty or holds no text. Reads only the clip itself, never
 * a file, so it is quick on the main thread. A copied image or file is a link to it. `ClipData.Item.coerceToText`
 * turns such a link into its address (older Android versions do this even for `content://…/report.pdf`). That
 * address is not the user's writing and can name their files, so it is never sent. A link the clip says is text
 * comes back as [ClipboardText.Linked], to be read with [readLinkedText]. Needs window focus on Android 10+.
 */
internal fun Context.clipboardText(): ClipboardText? {
    val clip = getSystemService(ClipboardManager::class.java)?.primaryClip ?: return null
    if (clip.itemCount == 0) return null
    val item = clip.getItemAt(0)
    val uri = item.uri
    return when {
        item.text != null || item.htmlText != null -> item.coerceToText(this)?.toString()?.takeIf { it.isNotBlank() }?.let(ClipboardText::Inline)
        uri != null && clip.description.describesText() -> ClipboardText.Linked(uri)
        else -> null
    }
}

/**
 * Reads the text behind [uri] (UTF-8, as the platform reads clips), at most [maxChars] characters plus one, so a
 * caller can tell that the text is longer than it takes. Returns null when it cannot be read within [timeoutMillis]
 * or holds no text; unlike `coerceToText`, an error's message never stands in for the text. Runs on [io]: a
 * provider can be slow, or stream without end.
 */
internal suspend fun Context.readLinkedText(
    uri: Uri,
    maxChars: Int,
    timeoutMillis: Long = LINKED_TEXT_TIMEOUT_MILLIS,
    io: CoroutineDispatcher = Dispatchers.IO,
): String? = withContext(io) {
    val file = try {
        contentResolver.openTypedAssetFileDescriptor(uri, "text/*", null)
    } catch (_: IOException) {
        null
    } catch (_: SecurityException) {
        null
    } catch (_: IllegalArgumentException) {
        null
    } ?: return@withContext null
    // Closing the file ends a read that waits on a provider that never answers.
    val deadline = launch {
        delay(timeoutMillis)
        file.close()
    }
    try {
        file.createInputStream().bufferedReader(Charsets.UTF_8).use { it.readAtMost(maxChars + 1) }.takeIf { it.isNotBlank() }
    } catch (_: IOException) {
        null
    } finally {
        deadline.cancel()
        file.close()
    }
}

/** Reads until the end or until [limit] characters, whichever comes first. */
private fun Reader.readAtMost(limit: Int): String {
    val text = StringBuilder()
    val buffer = CharArray(READ_BUFFER_CHARS)
    while (text.length < limit) {
        val read = read(buffer, 0, minOf(buffer.size, limit - text.length))
        if (read < 0) break
        text.appendRange(buffer, 0, read)
    }
    return text.toString()
}

/** True when the clip names a text type other than a list of links. */
private fun ClipDescription.describesText(): Boolean =
    filterMimeTypes("text/*")?.any { it != ClipDescription.MIMETYPE_TEXT_URILIST } == true

/** `ClipDescription.EXTRA_IS_SENSITIVE`, spelled out because the constant exists only on Android 13+. */
internal const val EXTRA_IS_SENSITIVE = "android.content.extra.IS_SENSITIVE"

/** How long the text behind a copied link may take to read. */
internal const val LINKED_TEXT_TIMEOUT_MILLIS = 5_000L

private const val READ_BUFFER_CHARS = 8_192
