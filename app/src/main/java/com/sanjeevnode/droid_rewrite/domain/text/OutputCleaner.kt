package com.sanjeevnode.droid_rewrite.domain.text

/**
 * Removes the wrapping that models sometimes put around a rewrite, so only the rewritten text is left.
 *
 * Rules (the same as the desktop app):
 * 1. Trim.
 * 2. If the whole output is one fenced code block (```` ```lang ```` … ```` ``` ````), keep only its inside.
 * 3. Strip ONE pair of wrapping quotes: `"…"`, `'…'`, `“…”` or `‘…’`. Inner quotes stay.
 * 4. Trim.
 *
 * A pair of quotes counts as wrapping only when the opening quote is not closed before the end. So dialogue
 * such as `"Yes," she said, "it is."` is left as it is, while `"He said "hi" to me"` loses its outer pair.
 */
object OutputCleaner {
    private const val FENCE = "```"

    /** Matches a whole output that is one fenced block. Group 1 is the inside. CRLF tolerant. */
    private val fencedBlock = Regex("""\A```[^`\r\n]*\r?\n(.*?)(?:\r?\n)?[ \t]*```\z""", RegexOption.DOT_MATCHES_ALL)

    /** A fence line inside the block means the output is more than one block. */
    private val innerFenceLine = Regex("""(?m)^[ \t]*```""")

    /** A leading ```` ```lang ```` line, including its line break. */
    private val leadingFenceLine = Regex("""\A```[^`\r\n]*\r?\n""")

    /**
     * The (start of a) closing fence at the end of the text so far, with any whitespace after it: one to three
     * backticks on their own line, or a full ```` ``` ```` right after the text (which [clean] also accepts).
     */
    private val trailingPartialFence = Regex("""(?:\r?\n[ \t]*`{1,3}|```)\s*\z""")

    private val quotePairs = listOf('"' to '"', '\'' to '\'', '“' to '”', '‘' to '’')

    /** Returns the final text to show or insert. */
    fun clean(raw: String): String {
        val trimmed = raw.trim()
        return stripWrappingQuotes(unfence(trimmed).trim()).trim()
    }

    /**
     * A light version of [clean] for text that is still streaming: drops leading whitespace and hides a
     * leading ```` ```lang ```` line (and its closing fence as it arrives) so the user never sees the fence.
     */
    fun streamingPreview(rawSoFar: String): String {
        val text = rawSoFar.trimStart()
        if (FENCE.startsWith(text)) return ""
        if (!text.startsWith(FENCE)) return text
        val fenceLine = leadingFenceLine.find(text) ?: return ""
        return text.substring(fenceLine.range.last + 1).trimStart().replace(trailingPartialFence, "")
    }

    private fun unfence(text: String): String {
        val inside = fencedBlock.matchEntire(text)?.groupValues?.get(1) ?: return text
        return if (innerFenceLine.containsMatchIn(inside)) text else inside
    }

    private fun stripWrappingQuotes(text: String): String {
        if (text.length < 2) return text
        val (open, close) = quotePairs.firstOrNull { (open, close) -> text.first() == open && text.last() == close } ?: return text
        val inside = text.substring(1, text.length - 1)
        return if (closesEarly(inside, open, close)) text else inside
    }

    /**
     * True when [inside] closes the outer opening quote before the end, which means the first and last
     * characters are two separate quotes rather than one wrapping pair. Apostrophes are ignored: a quote
     * character with a letter or digit on both sides (`dog’s`), or a curly closing quote that starts a word (`’90s`).
     */
    private fun closesEarly(inside: String, open: Char, close: Char): Boolean {
        var depth = 0
        inside.forEachIndexed { index, char ->
            if (char != open && char != close) return@forEachIndexed
            val before = inside.getOrNull(index - 1)
            val after = inside.getOrNull(index + 1)
            when (quoteRole(char, open, close, before, after)) {
                QuoteRole.OPENING -> depth++
                QuoteRole.CLOSING -> if (--depth < 0) return true
                QuoteRole.NEITHER -> Unit
            }
        }
        return false
    }

    private fun quoteRole(char: Char, open: Char, close: Char, before: Char?, after: Char?): QuoteRole {
        val spaceBefore = before == null || before.isWhitespace() || before in "([{—–"
        val spaceAfter = after == null || after.isWhitespace()
        val wordBefore = before != null && before.isLetterOrDigit()
        val wordAfter = after != null && after.isLetterOrDigit()
        return when {
            wordBefore && wordAfter -> QuoteRole.NEITHER
            open != close && char == close && spaceBefore && wordAfter -> QuoteRole.NEITHER
            open != close -> if (char == open) QuoteRole.OPENING else QuoteRole.CLOSING
            spaceBefore && !spaceAfter -> QuoteRole.OPENING
            !spaceBefore && !wordAfter -> QuoteRole.CLOSING
            else -> QuoteRole.NEITHER
        }
    }

    private enum class QuoteRole { OPENING, CLOSING, NEITHER }
}
