package com.sanjeevnode.droid_rewrite.data.remote.sse

import com.sanjeevnode.droid_rewrite.data.remote.http.LineSource
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow

/** One server-sent event: the optional `event:` name and the `data:` lines joined with `\n`. */
data class SseEvent(val event: String?, val data: String)

/**
 * The one server-sent-events reader all provider clients share.
 *
 * - `event:` and `data:` fields; one optional space after the colon is dropped; other fields are ignored.
 * - Several `data:` lines in one event are joined with `\n`.
 * - Lines starting with `:` are comments.
 * - A blank line dispatches the event; an event without data is dropped. A last event without a closing
 *   blank line is still dispatched when the stream ends.
 * - A trailing `\r` is dropped from every line, so CRLF streams work.
 * - The event whose data is [DONE_SENTINEL] (OpenAI) ends the stream.
 */
object SseReader {
    const val DONE_SENTINEL = "[DONE]"

    fun events(source: LineSource): Flow<SseEvent> = flow {
        var eventName: String? = null
        val data = StringBuilder()
        var hasData = false
        var firstLine = true

        while (true) {
            var line = source.readLine() ?: break
            if (firstLine) {
                line = line.removePrefix(BYTE_ORDER_MARK)
                firstLine = false
            }
            line = line.removeSuffix("\r")

            if (line.isEmpty()) {
                if (hasData) {
                    if (data.toString() == DONE_SENTINEL) return@flow
                    emit(SseEvent(eventName, data.toString()))
                }
                eventName = null
                data.clear()
                hasData = false
                continue
            }
            if (line.startsWith(":")) continue

            val colon = line.indexOf(':')
            val field = if (colon < 0) line else line.substring(0, colon)
            val value = if (colon < 0) "" else line.substring(colon + 1).removePrefix(" ")
            when (field) {
                "event" -> eventName = value
                "data" -> {
                    if (hasData) data.append('\n')
                    data.append(value)
                    hasData = true
                }
            }
        }

        if (hasData && data.toString() != DONE_SENTINEL) emit(SseEvent(eventName, data.toString()))
    }

    private const val BYTE_ORDER_MARK = "\uFEFF"
}
