package com.andrin.examcountdown.data

import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.OutputStream
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.async
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertTrue
import org.junit.Test

class DocumentExportTest {
    @Test fun slowProviderDoesNotHoldCallerAndTextIsClosedBeforeSuccess() = runBlocking {
        val caller = Thread.currentThread()
        val opening = CompletableDeferred<Thread>()
        val allowOpen = CountDownLatch(1)
        val output = object : ByteArrayOutputStream() {
            var closes = 0
            override fun close() { closes++ }
        }

        val export = async(start = CoroutineStart.UNDISPATCHED) {
            writeDocumentText(open = {
                opening.complete(Thread.currentThread())
                check(allowOpen.await(2, TimeUnit.SECONDS)) { "Caller could not proceed while provider waited" }
                output
            }, text = "Prüfung • ✓")
        }
        try {
            assertNotSame(caller, withTimeout(2_000) { opening.await() })
            assertFalse(export.isCompleted)
        } finally {
            allowOpen.countDown()
        }

        export.await()
        assertEquals("Prüfung • ✓", output.toString(Charsets.UTF_8.name()))
        assertEquals(1, output.closes)
    }

    @Test fun cancellationInterruptsSlowWriteAndClosesStream() = runBlocking {
        val waiting = CompletableDeferred<Unit>()
        val release = CountDownLatch(1)
        val closed = AtomicBoolean(false)
        val finished = AtomicBoolean(false)
        val output = object : OutputStream() {
            override fun write(value: Int) {
                waiting.complete(Unit)
                check(release.await(2, TimeUnit.SECONDS)) { "Caller could not cancel" }
            }
            override fun close() { closed.set(true) }
        }
        val job = launch(start = CoroutineStart.UNDISPATCHED) {
            writeDocumentData({ output }) { it.write(42) }
            finished.set(true)
        }
        try {
            withTimeout(2_000) {
                waiting.await()
                job.cancelAndJoin()
            }
        } finally {
            release.countDown()
        }
        assertTrue(closed.get())
        assertFalse(finished.get())
    }

    @Test fun failuresFromOpenAndCloseAreReportedInsteadOfSuccess() = runBlocking {
        val unavailable = runCatching { writeDocumentText({ null }, "Test") }.exceptionOrNull()
        assertTrue(unavailable is IOException)
        assertEquals("Datei konnte nicht geschrieben werden.", unavailable?.message)

        val brokenClose = object : ByteArrayOutputStream() {
            override fun close() { throw IOException("synthetic close failure") }
        }
        val error = runCatching { writeDocumentData({ brokenClose }) { it.write(42) } }.exceptionOrNull()
        assertTrue(error is IOException)
        assertEquals("synthetic close failure", error?.message)
    }
}
