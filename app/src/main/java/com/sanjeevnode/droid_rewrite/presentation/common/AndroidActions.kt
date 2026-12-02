package com.sanjeevnode.droid_rewrite.presentation.common

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipDescription
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.PersistableBundle
import androidx.core.net.toUri

/** Opens [url] in the user's browser. Returns false when no app can open it. */
fun Context.openUrl(url: String): Boolean = try {
    startActivity(Intent(Intent.ACTION_VIEW, url.toUri()).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    true
} catch (_: ActivityNotFoundException) {
    false
}

/**
 * Copies [text] to the clipboard. [sensitive] hides the content from the Android 13+ clipboard preview
 * (use it for API keys). Returns true when the system shows its own "Copied" confirmation (Android 13+),
 * so callers show their own only on older versions.
 */
fun Context.copyText(text: String, label: String = "Rewrite", sensitive: Boolean = false): Boolean {
    val clipboard = getSystemService(ClipboardManager::class.java) ?: return false
    val clip = ClipData.newPlainText(label, text)
    if (sensitive) {
        clip.description.extras = PersistableBundle().apply {
            val key = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                ClipDescription.EXTRA_IS_SENSITIVE
            } else {
                "android.content.extra.IS_SENSITIVE"
            }
            putBoolean(key, true)
        }
    }
    clipboard.setPrimaryClip(clip)
    return Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
}

/** The clipboard's text, or null. On Android 10+ this works only while one of the app's windows has focus. */
fun Context.readClipboardText(): String? {
    val clipboard = getSystemService(ClipboardManager::class.java) ?: return null
    val clip = clipboard.primaryClip ?: return null
    if (clip.itemCount == 0) return null
    return clip.getItemAt(0).coerceToText(this)?.toString()?.takeIf { it.isNotBlank() }
}

/** Opens the share sheet for [text]. */
fun Context.shareText(text: String, chooserTitle: String? = null) {
    val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text)
    startActivity(Intent.createChooser(send, chooserTitle).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
}
