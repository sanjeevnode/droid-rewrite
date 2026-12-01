package com.sanjeevnode.droid_rewrite.presentation.onboarding

/**
 * Tells a rewrite in the "Try it" field from ordinary editing. Rewrite replaces the selected sentence in one edit,
 * so a change counts only when, in that single edit:
 * - text is both removed and inserted, at least [MIN_CHANGED_CHARS] characters in total;
 * - the changed part spans more than one word on at least one side.
 *
 * Typing (insert only), deleting (remove only) and the keyboard's autocorrect or suggestions (which swap one word,
 * such as "becuase" for "because ") do not count. A rewrite that mostly deletes words still counts: it usually
 * changes a letter too ("I just wanted to say that the office…" becomes "The office…").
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
        val removed = beforeRest.substring(0, beforeRest.length - suffix)
        val inserted = afterRest.substring(0, afterRest.length - suffix)
        if (removed.isEmpty() || inserted.isEmpty()) return false
        if (removed.length + inserted.length < MIN_CHANGED_CHARS) return false
        return spansWords(removed) || spansWords(inserted)
    }

    /** True when [text] holds more than one word: there is a space or line break between visible characters. */
    private fun spansWords(text: String): Boolean = text.trim().any { it.isWhitespace() }
}
