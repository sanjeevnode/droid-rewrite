package com.sanjeevnode.droid_rewrite.presentation.rewrite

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

/** `ClipDescription.EXTRA_IS_SENSITIVE`, spelled out because the constant exists only on Android 13+. */
internal const val EXTRA_IS_SENSITIVE = "android.content.extra.IS_SENSITIVE"
