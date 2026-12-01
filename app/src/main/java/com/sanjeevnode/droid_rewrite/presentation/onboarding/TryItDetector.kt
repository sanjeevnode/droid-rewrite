package com.sanjeevnode.droid_rewrite.presentation.onboarding

/**
 * Tells a rewrite in the "Try it" field from ordinary typing. Rewrite replaces the selection in one edit, so a
 * change counts when it both removes and inserts text and changes at least [MIN_CHANGED_CHARS] characters in total.
 * Typing (insert only), deleting (remove only) and small autocorrections do not count.
 */
internal object TryItDetector {
    const val MIN_CHANGED_CHARS = 6

    /** True when going from [before] to [after] looks like Rewrite replaced a selection. */
    fun isRewrite(before: String, after: String): Boolean {
        if (after == before || after.isBlank()) return false
        val prefix = before.commonPrefixWith(after).length
        val beforeRest = before.substring(prefix)
        val afterRest = after.substring(prefix)
        val suffix = beforeRest.commonSuffixWith(afterRest).length
        val removed = beforeRest.length - suffix
        val inserted = afterRest.length - suffix
        return removed > 0 && inserted > 0 && removed + inserted >= MIN_CHANGED_CHARS
    }
}
