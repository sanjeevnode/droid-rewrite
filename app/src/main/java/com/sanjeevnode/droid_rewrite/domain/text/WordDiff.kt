package com.sanjeevnode.droid_rewrite.domain.text

/** How a stretch of text changed between the original and the rewrite. */
enum class DiffKind {
    /** Present on both sides. */
    Same,

    /** Only in the original. */
    Removed,

    /** Only in the rewrite. */
    Added,
}

/** A run of text on one side of a word diff. Joining a side's segments gives that side's text back exactly. */
data class DiffSegment(val text: String, val kind: DiffKind)

/**
 * Both sides of a word diff. [original] holds only [DiffKind.Same] and [DiffKind.Removed] segments,
 * [result] only [DiffKind.Same] and [DiffKind.Added]. Neighbouring segments never share a kind.
 */
data class WordDiffResult(val original: List<DiffSegment>, val result: List<DiffSegment>)

/**
 * Word-level diff for the Compare view.
 *
 * Text is split into word tokens: a run of non-whitespace (punctuation stays attached to its word) plus
 * the whitespace that follows it. Tokens are matched on their non-whitespace part, so a change in spacing
 * alone is not a change, and each side keeps its own spacing. Matching uses the longest common subsequence
 * of tokens after the common prefix and suffix are set aside.
 */
object WordDiff {
    /**
     * Upper bound on the LCS table (tokens left in the original times tokens left in the rewrite, after the
     * common prefix and suffix). Above it the differing middle is reported as one removal and one addition,
     * which keeps memory bounded for very long texts.
     */
    const val MAX_TABLE_CELLS: Long = 4_000_000L

    /** Compares [original] with [result] word by word. */
    fun diff(original: String, result: String): WordDiffResult {
        val before = tokenize(original)
        val after = tokenize(result)
        val beforeKeys = before.map(::matchKey)
        val afterKeys = after.map(::matchKey)

        var prefix = 0
        while (prefix < before.size && prefix < after.size && beforeKeys[prefix] == afterKeys[prefix]) prefix++
        var suffix = 0
        while (
            suffix < before.size - prefix &&
            suffix < after.size - prefix &&
            beforeKeys[before.size - 1 - suffix] == afterKeys[after.size - 1 - suffix]
        ) {
            suffix++
        }

        val beforeChanged = BooleanArray(before.size)
        val afterChanged = BooleanArray(after.size)
        markChanges(
            beforeKeys.subList(prefix, before.size - suffix),
            afterKeys.subList(prefix, after.size - suffix),
            beforeChanged,
            afterChanged,
            offset = prefix,
        )
        return WordDiffResult(
            original = segments(before, beforeChanged, DiffKind.Removed),
            result = segments(after, afterChanged, DiffKind.Added),
        )
    }

    /**
     * Splits [text] into tokens of one word plus its trailing whitespace. Whitespace at the very start is a
     * token of its own. Joining the tokens gives [text] back.
     */
    fun tokenize(text: String): List<String> {
        if (text.isEmpty()) return emptyList()
        val tokens = mutableListOf<String>()
        var index = 0
        while (index < text.length && text[index].isWhitespace()) index++
        if (index > 0) tokens += text.substring(0, index)
        var start = index
        while (index < text.length) {
            while (index < text.length && !text[index].isWhitespace()) index++
            while (index < text.length && text[index].isWhitespace()) index++
            tokens += text.substring(start, index)
            start = index
        }
        return tokens
    }

    private fun matchKey(token: String): String = token.trimEnd()

    /** Marks the tokens of [before] and [after] that are not part of their longest common subsequence. */
    private fun markChanges(
        before: List<String>,
        after: List<String>,
        beforeChanged: BooleanArray,
        afterChanged: BooleanArray,
        offset: Int,
    ) {
        val rows = before.size
        val columns = after.size
        if (rows == 0 || columns == 0 || (rows + 1).toLong() * (columns + 1) > MAX_TABLE_CELLS) {
            for (i in 0 until rows) beforeChanged[offset + i] = true
            for (j in 0 until columns) afterChanged[offset + j] = true
            return
        }
        // lcs[i * width + j] is the LCS length of before[i..] and after[j..].
        val width = columns + 1
        val lcs = IntArray((rows + 1) * width)
        for (i in rows - 1 downTo 0) {
            for (j in columns - 1 downTo 0) {
                lcs[i * width + j] = if (before[i] == after[j]) {
                    lcs[(i + 1) * width + j + 1] + 1
                } else {
                    maxOf(lcs[(i + 1) * width + j], lcs[i * width + j + 1])
                }
            }
        }
        var i = 0
        var j = 0
        while (i < rows && j < columns) {
            when {
                before[i] == after[j] -> {
                    i++
                    j++
                }
                lcs[(i + 1) * width + j] >= lcs[i * width + j + 1] -> beforeChanged[offset + i++] = true
                else -> afterChanged[offset + j++] = true
            }
        }
        while (i < rows) beforeChanged[offset + i++] = true
        while (j < columns) afterChanged[offset + j++] = true
    }

    private fun segments(tokens: List<String>, changed: BooleanArray, changedKind: DiffKind): List<DiffSegment> {
        val segments = mutableListOf<DiffSegment>()
        val run = StringBuilder()
        var runKind: DiffKind? = null
        for (index in tokens.indices) {
            val kind = if (changed[index]) changedKind else DiffKind.Same
            val previous = runKind
            if (previous != null && kind != previous) {
                segments += DiffSegment(run.toString(), previous)
                run.clear()
            }
            runKind = kind
            run.append(tokens[index])
        }
        runKind?.let { segments += DiffSegment(run.toString(), it) }
        return segments
    }
}
