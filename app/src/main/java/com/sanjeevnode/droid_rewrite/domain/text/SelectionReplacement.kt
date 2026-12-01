package com.sanjeevnode.droid_rewrite.domain.text

/**
 * The text that goes back into the source app in place of a selection. Android swaps exactly the selected
 * range for it, while the rewrite itself is trimmed ([OutputCleaner]). A selection that took in the space or
 * line break around a sentence (dragged past its end, "Select all") would then lose it, and the rewrite would
 * run into the next word or paragraph. So the selection's own leading and trailing whitespace is put back.
 */
object SelectionReplacement {
    /** [rewrite] (trimmed) with the leading and trailing whitespace of [selection]. */
    fun of(selection: String, rewrite: String): String {
        val leading = selection.takeWhile(Char::isWhitespace)
        val trailing = if (leading.length == selection.length) "" else selection.takeLastWhile(Char::isWhitespace)
        return leading + rewrite.trim() + trailing
    }
}
