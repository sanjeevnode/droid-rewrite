package com.sanjeevnode.droid_rewrite.domain.text

import com.sanjeevnode.droid_rewrite.domain.text.DiffKind.Added
import com.sanjeevnode.droid_rewrite.domain.text.DiffKind.Removed
import com.sanjeevnode.droid_rewrite.domain.text.DiffKind.Same
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class WordDiffTest {

    private fun seg(text: String, kind: DiffKind) = DiffSegment(text, kind)

    private fun assertLossless(original: String, result: String) {
        val diff = WordDiff.diff(original, result)
        assertEquals(original, diff.original.joinToString("") { it.text })
        assertEquals(result, diff.result.joinToString("") { it.text })
    }

    @Test
    fun identicalTextIsOneSameSegmentOnEachSide() {
        val diff = WordDiff.diff("Keep it simple.", "Keep it simple.")
        assertEquals(listOf(seg("Keep it simple.", Same)), diff.original)
        assertEquals(listOf(seg("Keep it simple.", Same)), diff.result)
    }

    @Test
    fun insertedWordIsAddedOnTheResultSideOnly() {
        val diff = WordDiff.diff("the cat sat", "the black cat sat")
        assertEquals(listOf(seg("the cat sat", Same)), diff.original)
        assertEquals(listOf(seg("the ", Same), seg("black ", Added), seg("cat sat", Same)), diff.result)
    }

    @Test
    fun deletedWordsAreRemovedOnTheOriginalSideOnly() {
        val diff = WordDiff.diff("we will very soon go", "we will go")
        assertEquals(listOf(seg("we will ", Same), seg("very soon ", Removed), seg("go", Same)), diff.original)
        assertEquals(listOf(seg("we will go", Same)), diff.result)
    }

    @Test
    fun replacedWordIsRemovedAndAdded() {
        val diff = WordDiff.diff("a quick fox jumps", "a slow fox jumps")
        assertEquals(listOf(seg("a ", Same), seg("quick ", Removed), seg("fox jumps", Same)), diff.original)
        assertEquals(listOf(seg("a ", Same), seg("slow ", Added), seg("fox jumps", Same)), diff.result)
    }

    @Test
    fun punctuationStaysAttachedToItsWord() {
        val diff = WordDiff.diff("It works. Thanks", "It works! Thanks")
        assertEquals(listOf(seg("It ", Same), seg("works. ", Removed), seg("Thanks", Same)), diff.original)
        assertEquals(listOf(seg("It ", Same), seg("works! ", Added), seg("Thanks", Same)), diff.result)
    }

    @Test
    fun addedCommaChangesOnlyThatWord() {
        val diff = WordDiff.diff("Hello world", "Hello, world")
        assertEquals(listOf(seg("Hello ", Removed), seg("world", Same)), diff.original)
        assertEquals(listOf(seg("Hello, ", Added), seg("world", Same)), diff.result)
    }

    @Test
    fun spacingAloneIsNotAChangeAndEachSideKeepsItsOwnSpacing() {
        val diff = WordDiff.diff("one two three", "one  two\nthree")
        assertEquals(listOf(seg("one two three", Same)), diff.original)
        assertEquals(listOf(seg("one  two\nthree", Same)), diff.result)
    }

    @Test
    fun emptyOriginalMeansEverythingIsAdded() {
        val diff = WordDiff.diff("", "brand new text")
        assertEquals(emptyList<DiffSegment>(), diff.original)
        assertEquals(listOf(seg("brand new text", Added)), diff.result)
    }

    @Test
    fun emptyResultMeansEverythingIsRemoved() {
        val diff = WordDiff.diff("old text", "")
        assertEquals(listOf(seg("old text", Removed)), diff.original)
        assertEquals(emptyList<DiffSegment>(), diff.result)
    }

    @Test
    fun bothEmptyGivesNoSegments() {
        val diff = WordDiff.diff("", "")
        assertTrue(diff.original.isEmpty())
        assertTrue(diff.result.isEmpty())
    }

    @Test
    fun leadingAndTrailingWhitespaceIsKept() {
        assertLossless("  padded text \n", "padded words\n\n")
        assertEquals(listOf("  ", "padded ", "text \n"), WordDiff.tokenize("  padded text \n"))
    }

    @Test
    fun segmentsAlwaysRebuildBothTexts() {
        assertLossless(
            "Please find attached the report that you asked for, it has all the numbers.",
            "Attached is the report you asked for. It has all the numbers.",
        )
        assertLossless("a b c d e f", "f e d c b a")
        assertLossless("line one\nline two\n\nline three", "line 1\nline two\nline three")
    }

    @Test
    fun neighbouringSegmentsNeverShareAKind() {
        val diff = WordDiff.diff("one two three four five", "uno two tres four cinco")
        for (side in listOf(diff.original, diff.result)) {
            side.zipWithNext().forEach { (a, b) -> assertTrue("$a then $b", a.kind != b.kind) }
        }
    }

    @Test
    fun hugeTextsFallBackToOneReplacementWithoutLosingText() {
        val original = (0..2100).joinToString(" ") { "a$it" }
        val result = (0..2100).joinToString(" ") { "b$it" }
        val diff = WordDiff.diff(original, result)
        assertEquals(listOf(seg(original, Removed)), diff.original)
        assertEquals(listOf(seg(result, Added)), diff.result)
    }

    @Test
    fun hugeTextsStillKeepTheirCommonPrefixAndSuffix() {
        val middleA = (0..2100).joinToString(" ") { "a$it" }
        val middleB = (0..2100).joinToString(" ") { "b$it" }
        val diff = WordDiff.diff("start $middleA end", "start $middleB end")
        assertEquals(listOf(seg("start ", Same), seg("$middleA ", Removed), seg("end", Same)), diff.original)
        assertEquals(listOf(seg("start ", Same), seg("$middleB ", Added), seg("end", Same)), diff.result)
    }
}
