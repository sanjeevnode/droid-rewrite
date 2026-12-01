package com.sanjeevnode.droid_rewrite.data.remote.http

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.cancel
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import java.io.IOException
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger

class AbortableCallTest {

    /** Starts [block] under [abortable] on the I/O dispatcher, cancels it once it runs, and returns what it threw. */
    private fun cancelWhileRunning(block: (aborted: CountDownLatch) -> Unit): Throwable? = runBlocking {
        val started = CountDownLatch(1)
        val aborted = CountDownLatch(1)
        val call = CoroutineScope(Dispatchers.IO).async {
            abortable(abort = aborted::countDown) {
                started.countDown()
                block(aborted)
            }
        }
        assertTrue(started.await(5, TimeUnit.SECONDS))
        call.cancel()
        try {
            call.await()
            null
        } catch (e: Throwable) {
            e
        }
    }

    @Test
    fun returnsTheResultWithoutAborting() = runBlocking {
        val aborts = AtomicInteger()
        assertEquals(42, abortable(abort = { aborts.incrementAndGet() }) { 42 })
        assertEquals(0, aborts.get())
    }

    @Test
    fun failuresOfALiveCallAreRethrown() = runBlocking {
        try {
            abortable(abort = {}) { throw IOException("reset") }
            fail("Expected IOException")
        } catch (e: IOException) {
            assertEquals("reset", e.message)
        }
    }

    @Test
    fun cancellingAbortsTheBlockAndReportsCancellationInsteadOfTheIOException() {
        val thrown = cancelWhileRunning { aborted ->
            assertTrue(aborted.await(5, TimeUnit.SECONDS))
            throw IOException("Socket closed")
        }
        assertTrue("Got $thrown", thrown is CancellationException)
    }

    @Test
    fun anyFailureCausedByTheAbortIsReportedAsCancellation() {
        val thrown = cancelWhileRunning { aborted ->
            assertTrue(aborted.await(5, TimeUnit.SECONDS))
            throw IllegalStateException("connection was disconnected")
        }
        assertTrue("Got $thrown", thrown is CancellationException)
    }

    @Test
    fun anAlreadyCancelledCallerDoesNotRunTheBlock() {
        val ran = AtomicBoolean(false)
        val call = CoroutineScope(Dispatchers.IO).async {
            cancel()
            abortable(abort = {}) { ran.set(true) }
        }
        val thrown = runBlocking {
            try {
                call.await()
                null
            } catch (e: Throwable) {
                e
            }
        }
        assertTrue("Got $thrown", thrown is CancellationException)
        assertFalse(ran.get())
    }
}
