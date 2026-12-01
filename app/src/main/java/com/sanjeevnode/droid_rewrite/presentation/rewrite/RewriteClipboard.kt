package com.sanjeevnode.droid_rewrite.presentation.rewrite

import android.content.ClipDescription
import android.content.ClipboardManager
import android.content.Context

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

/**
 * The clipboard's text to rewrite, or null when it is empty or holds no text. A copied image or file is a link
 * to it. `ClipData.Item.coerceToText` turns such a link into its address (older Android versions do this even
 * for `content://…/report.pdf`). That address is not the user's writing and can name their files, so it is
 * never sent. Text behind a link is read when the clip says it is text. Needs window focus on Android 10+.
 */
internal fun Context.clipboardTextToRewrite(): String? {
    val clip = getSystemService(ClipboardManager::class.java)?.primaryClip ?: return null
    if (clip.itemCount == 0) return null
    val item = clip.getItemAt(0)
    val isText = item.text != null || item.htmlText != null || (item.uri != null && clip.description.describesText())
    if (!isText) return null
    return item.coerceToText(this)?.toString()?.takeIf { it.isNotBlank() }
}

/** True when the clip names a text type other than a list of links. */
private fun ClipDescription.describesText(): Boolean =
    filterMimeTypes("text/*")?.any { it != ClipDescription.MIMETYPE_TEXT_URILIST } == true

/** `ClipDescription.EXTRA_IS_SENSITIVE`, spelled out because the constant exists only on Android 13+. */
internal const val EXTRA_IS_SENSITIVE = "android.content.extra.IS_SENSITIVE"
