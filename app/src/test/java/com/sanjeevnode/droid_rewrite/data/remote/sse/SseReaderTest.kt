package com.sanjeevnode.droid_rewrite.data.remote.sse

import com.sanjeevnode.droid_rewrite.data.remote.http.LineSource
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

class SseReaderTest {
    private var reads = 0

    /** Serves [text] split on `\n` only, so a `\r` before it stays in the line (as a raw CRLF stream would). */
    private fun source(text: String): LineSource {
        val lines = text.removeSuffix("\n").split("\n").iterator()
        return LineSource {
            if (lines.hasNext()) {
                reads++
                lines.next()
            } else {
                null
            }
        }
    }

    private suspend fun events(text: String) = SseReader.events(source(text)).toList()

    @Test
    fun dataEventIsDispatchedOnBlankLine() = runTest {
        assertEquals(listOf(SseEvent(null, "hello")), events("data: hello\n\n"))
    }

    @Test
    fun eventNameIsKeptWithItsData() = runTest {
        assertEquals(
            listOf(SseEvent("content_block_delta", "{\"a\":1}")),
            events("event: content_block_delta\ndata: {\"a\":1}\n\n"),
        )
    }

    @Test
    fun multiLineDataIsJoinedWithNewline() = runTest {
        assertEquals(listOf(SseEvent(null, "first\nsecond\nthird")), events("data: first\ndata: second\ndata: third\n\n"))
    }

    @Test
    fun commentLinesAreIgnored() = runTest {
        assertEquals(listOf(SseEvent(null, "x")), events(": ping\ndata: x\n: inside\n\n: keep-alive\n\n"))
    }

    @Test
    fun crlfLineEndingsAreTolerated() = runTest {
        assertEquals(
            listOf(SseEvent("message_start", "a"), SseEvent(null, "b\nc")),
            events("event: message_start\r\ndata: a\r\n\r\ndata: b\r\ndata: c\r\n\r\n"),
        )
    }

    @Test
    fun onlyOneSpaceAfterTheColonIsDropped() = runTest {
        assertEquals(listOf(SseEvent(null, "x"), SseEvent(null, "  y")), events("data:x\n\ndata:   y\n\n"))
    }

    @Test
    fun eventWithoutDataIsDroppedAndItsNameDoesNotLeak() = runTest {
        assertEquals(listOf(SseEvent(null, "x")), events("event: ping\n\ndata: x\n\n"))
    }

    @Test
    fun emptyDataLineDispatchesEmptyData() = runTest {
        assertEquals(listOf(SseEvent(null, "")), events("data:\n\n"))
    }

    @Test
    fun unknownFieldsAreIgnored() = runTest {
        assertEquals(listOf(SseEvent(null, "x")), events("id: 7\nretry: 1000\nfoo\ndata: x\n\n"))
    }

    @Test
    fun doneSentinelEndsTheStreamWithoutReadingFurther() = runTest {
        val text = "data: a\n\ndata: [DONE]\n\ndata: b\n\n"
        assertEquals(listOf(SseEvent(null, "a")), events(text))
        assertEquals(4, reads)
    }

    @Test
    fun lastEventWithoutClosingBlankLineIsDispatchedAtEnd() = runTest {
        assertEquals(listOf(SseEvent(null, "a"), SseEvent(null, "tail")), events("data: a\n\ndata: tail"))
    }

    @Test
    fun doneSentinelWithoutClosingBlankLineIsNotEmitted() = runTest {
        assertEquals(listOf(SseEvent(null, "a")), events("data: a\n\ndata: [DONE]"))
    }

    @Test
    fun byteOrderMarkAtStartIsIgnored() = runTest {
        assertEquals(listOf(SseEvent(null, "x")), events("\uFEFFdata: x\n\n"))
    }

    @Test
    fun emptyStreamHasNoEvents() = runTest {
        assertEquals(emptyList<SseEvent>(), events(""))
    }
}
