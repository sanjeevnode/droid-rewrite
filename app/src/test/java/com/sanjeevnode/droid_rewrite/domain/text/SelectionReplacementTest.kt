package com.sanjeevnode.droid_rewrite.domain.text

import org.junit.Assert.assertEquals
import org.junit.Test

class SelectionReplacementTest {
    @Test
    fun aSelectionWithoutSurroundingWhitespaceGetsTheRewriteAsItIs() {
        assertEquals("Send the report.", SelectionReplacement.of("pls send report", "Send the report."))
    }

    @Test
    fun aTrailingSpaceIsKeptSoTheNextWordDoesNotRunIn() {
        assertEquals("Send the report. ", SelectionReplacement.of("pls send report ", "Send the report."))
    }

    @Test
    fun aTrailingLineBreakIsKeptSoParagraphsStayApart() {
        assertEquals("Send the report.\n\n", SelectionReplacement.of("pls send report\n\n", "Send the report."))
    }

    @Test
    fun leadingWhitespaceIsKeptToo() {
        assertEquals("\n  Send the report.\n", SelectionReplacement.of("\n  pls send report\n", "  Send the report.  "))
    }

    @Test
    fun aSelectionOfOnlyWhitespaceKeepsItOnce() {
        assertEquals("  Hi", SelectionReplacement.of("  ", "Hi"))
    }
}
