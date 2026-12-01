package com.sanjeevnode.droid_rewrite.presentation.rewrite

import android.content.Intent

/**
 * Reads what the sheet should rewrite from the intent that started it:
 * - `PROCESS_TEXT`: `EXTRA_PROCESS_TEXT` (a CharSequence), editable unless `EXTRA_PROCESS_TEXT_READONLY` is true.
 * - `SEND`: `EXTRA_TEXT`, always read-only (the result is copied or shared, never sent back).
 * - [RewriteRequest.ACTION_REWRITE_CLIPBOARD]: read-only, text read later from the clipboard.
 * Anything else is a read-only selection with no text, which the sheet shows as "nothing to rewrite".
 */
fun Intent?.toRewriteRequest(): RewriteRequest = when (this?.action) {
    Intent.ACTION_PROCESS_TEXT -> RewriteRequest(
        source = RewriteSource.Selection,
        text = getCharSequenceExtra(Intent.EXTRA_PROCESS_TEXT)?.toString().orEmpty(),
        readOnly = getBooleanExtra(Intent.EXTRA_PROCESS_TEXT_READONLY, false),
    )
    Intent.ACTION_SEND -> RewriteRequest(
        source = RewriteSource.Share,
        text = getCharSequenceExtra(Intent.EXTRA_TEXT)?.toString().orEmpty(),
        readOnly = true,
    )
    RewriteRequest.ACTION_REWRITE_CLIPBOARD -> RewriteRequest(source = RewriteSource.Clipboard, text = null, readOnly = true)
    else -> RewriteRequest(source = RewriteSource.Selection, text = "", readOnly = true)
}
