package com.sanjeevnode.droid_rewrite.domain.text

import org.junit.Assert.assertEquals
import org.junit.Test

class OutputCleanerTest {

    private fun assertCleaned(expected: String, raw: String) = assertEquals(expected, OutputCleaner.clean(raw))

    @Test
    fun plainTextIsOnlyTrimmed() = assertCleaned("Hello world.", "  \n Hello world. \n\t")

    @Test
    fun emptyAndBlankBecomeEmpty() {
        assertCleaned("", "")
        assertCleaned("", "  \n ")
    }

    @Test
    fun keepsInnerLineBreaks() = assertCleaned("Line one.\n\nLine two.", "\nLine one.\n\nLine two.\n")

    @Test
    fun unwrapsFenceWithLanguage() = assertCleaned("Hello there.", "```text\nHello there.\n```")

    @Test
    fun unwrapsFenceWithoutLanguage() = assertCleaned("Hello there.", "```\nHello there.\n```")

    @Test
    fun unwrapsFenceWithCrLf() = assertCleaned("Line one.\r\nLine two.", "```markdown\r\nLine one.\r\nLine two.\r\n```")

    @Test
    fun unwrapsFenceSurroundedByWhitespace() = assertCleaned("Hello.", "\n  ```text\nHello.\n```  \n")

    @Test
    fun unwrapsFenceWhenClosingFenceFollowsTextOnSameLine() = assertCleaned("Hello.", "```\nHello.```")

    @Test
    fun unwrapsFenceAndTrimsInside() = assertCleaned("Hello.", "```\n\n  Hello.  \n\n```")

    @Test
    fun emptyFenceBecomesEmpty() = assertCleaned("", "```text\n```")

    @Test
    fun keepsInlineBackticks() = assertCleaned("Run `ls` now.", "Run `ls` now.")

    @Test
    fun keepsFenceThatIsOnlyPartOfTheOutput() {
        val raw = "Here you go:\n```\nHello.\n```"
        assertCleaned(raw, raw)
    }

    @Test
    fun keepsTwoFencedBlocks() {
        val raw = "```\nOne.\n```\nand\n```\nTwo.\n```"
        assertCleaned(raw, raw)
    }

    @Test
    fun keepsUnclosedFence() {
        val raw = "```text\nHello."
        assertCleaned(raw, raw)
    }

    @Test
    fun stripsStraightDoubleQuotes() = assertCleaned("Hello there.", "\"Hello there.\"")

    @Test
    fun stripsStraightSingleQuotes() = assertCleaned("Hello there.", "'Hello there.'")

    @Test
    fun stripsCurlyDoubleQuotes() = assertCleaned("Hello there.", "“Hello there.”")

    @Test
    fun stripsCurlySingleQuotes() = assertCleaned("Hello there.", "‘Hello there.’")

    @Test
    fun stripsOnlyOnePairOfQuotes() = assertCleaned("\"Hello.\"", "\"\"Hello.\"\"")

    @Test
    fun keepsInnerQuotes() {
        assertCleaned("He said \"hi\" to me.", "\"He said \"hi\" to me.\"")
        assertCleaned("He said 'hi' to me.", "\"He said 'hi' to me.\"")
        assertCleaned("He said “hi” to me.", "“He said “hi” to me.”")
    }

    @Test
    fun keepsApostrophesInsideSingleQuotes() {
        assertCleaned("It's fine, isn't it?", "'It's fine, isn't it?'")
        assertCleaned("The dog’s bone.", "‘The dog’s bone.’")
        assertCleaned("The ’90s were fun.", "‘The ’90s were fun.’")
        assertCleaned("The '90s were fun.", "'The '90s were fun.'")
    }

    @Test
    fun keepsQuotesThatAreNotOnePair() {
        assertCleaned("\"Yes,\" she said, \"it is.\"", "\"Yes,\" she said, \"it is.\"")
        assertCleaned("“Yes,” she said, “it is.”", "“Yes,” she said, “it is.”")
        assertCleaned("'One' and 'two'", "'One' and 'two'")
    }

    @Test
    fun keepsMismatchedQuotes() {
        assertCleaned("\"Hello.'", "\"Hello.'")
        assertCleaned("“Hello.\"", "“Hello.\"")
    }

    @Test
    fun keepsLoneQuote() = assertCleaned("\"", "\"")

    @Test
    fun emptyQuotesBecomeEmpty() = assertCleaned("", "\"\"")

    @Test
    fun trimsInsideQuotes() = assertCleaned("Hello.", "\"  Hello.  \"")

    @Test
    fun stripsQuotesInsideFence() = assertCleaned("Hello there.", "```\n\"Hello there.\"\n```")

    @Test
    fun stripsQuotesAroundMultipleLines() = assertCleaned("Line one.\nLine two.", "\"Line one.\nLine two.\"")

    @Test
    fun keepsQuotesOnlyAtOneEnd() {
        assertCleaned("\"Hello\" is a word.", "\"Hello\" is a word.")
        assertCleaned("A word: \"hello\"", "A word: \"hello\"")
    }

    @Test
    fun previewOfPlainTextDropsLeadingWhitespace() = assertEquals("Hello wor", OutputCleaner.streamingPreview("\n  Hello wor"))

    @Test
    fun previewHidesOpeningFenceWhileItArrives() {
        assertEquals("", OutputCleaner.streamingPreview(""))
        assertEquals("", OutputCleaner.streamingPreview("`"))
        assertEquals("", OutputCleaner.streamingPreview("``"))
        assertEquals("", OutputCleaner.streamingPreview("```"))
        assertEquals("", OutputCleaner.streamingPreview("```tex"))
    }

    @Test
    fun previewHidesFenceLine() {
        assertEquals("", OutputCleaner.streamingPreview("```text\n"))
        assertEquals("Hel", OutputCleaner.streamingPreview("```text\nHel"))
        assertEquals("Hello", OutputCleaner.streamingPreview("```\r\nHello"))
    }

    @Test
    fun previewHidesClosingFenceWhileItArrives() {
        assertEquals("Hello.", OutputCleaner.streamingPreview("```text\nHello.\n`"))
        assertEquals("Hello.", OutputCleaner.streamingPreview("```text\nHello.\n``"))
        assertEquals("Hello.", OutputCleaner.streamingPreview("```text\nHello.\n```"))
    }

    @Test
    fun previewHidesClosingFenceFollowedByWhitespace() {
        assertEquals("Hello.", OutputCleaner.streamingPreview("```text\nHello.\n```\n"))
        assertEquals("Hello.", OutputCleaner.streamingPreview("```text\r\nHello.\r\n```\r\n\r\n"))
        assertEquals("Hello.", OutputCleaner.streamingPreview("```text\nHello.\n```  "))
    }

    @Test
    fun previewHidesClosingFenceOnTheLastTextLine() {
        assertEquals("Hello.", OutputCleaner.streamingPreview("```text\nHello.```"))
        assertEquals("Run `ls`", OutputCleaner.streamingPreview("```text\nRun `ls`"))
    }

    @Test
    fun previewDropsBlankLinesAfterFenceLine() {
        assertEquals("", OutputCleaner.streamingPreview("```text\n\n"))
        assertEquals("Hello", OutputCleaner.streamingPreview("```text\n\n  Hello"))
    }

    @Test
    fun previewOfFencedOutputMatchesCleanedResult() {
        listOf("```text\nHello there.\n```", "```\nHello there.```", "```md\r\n\r\nHello there.\r\n```\r\n").forEach { raw ->
            assertEquals(raw, OutputCleaner.clean(raw), OutputCleaner.streamingPreview(raw))
        }
    }

    @Test
    fun previewKeepsBackticksInPlainText() = assertEquals("Run `ls`", OutputCleaner.streamingPreview("Run `ls`"))
}
