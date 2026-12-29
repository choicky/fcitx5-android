// SPDX-License-Identifier: LGPL-2.1-or-later
package org.fcitx.fcitx5.android.input.voice

import org.junit.Assert.*
import org.junit.Test
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import kotlin.concurrent.thread

class OfflineSegmentsTest {
    private fun session(decode: (FloatArray) -> String) =
        SegmentingLocalAsrSession({ _, _, _ -> }, decode)

    private fun verify(input: FloatArray, cuts: List<Int>) {
        val lengths = mutableListOf<Int>()
        var offset = 0
        val session = session { segment ->
            assertTrue(segment.size in 1..560000)
            assertTrue(segment.contentEquals(input.copyOfRange(offset, offset + segment.size)))
            offset += segment.size
            lengths += offset
            ""
        }
        try {
            for (i in input.indices step 3011) {
                assertNull(session.accept(input.copyOfRange(i, minOf(input.size, i + 3011))))
            }
            assertEquals("", session.finish())
            assertEquals(cuts + input.size, lengths)
        } finally {
            session.release()
        }
    }

    @Test fun shortUtteranceIsOneIdenticalDecode() {
        val input = FloatArray(559999) { (it % 101) / 128f }
        assertNull(OfflineSegments.cut(input))
        verify(input, emptyList())
        verify(FloatArray(560000), emptyList())
    }

    @Test fun quietCutsReconstructLongUtterances() {
        for (length in listOf(776000, 1552000, 2880000)) {
            val input = FloatArray(length) { (100 + it % 50) / 256f }
            val cuts = mutableListOf<Int>()
            var start = 0
            while (length - start >= 560000) {
                start += 400000
                input.fill(0f, start - 2400, start + 2400)
                cuts += start
            }
            verify(input, cuts)
        }
    }

    @Test fun earliestTieAndLastCompleteWindow() {
        for (level in listOf(0f, 1f)) verify(FloatArray(1552000) { level },
            listOf(320000, 640000, 960000, 1280000))
        val last = FloatArray(560000) { 1f }
        last.fill(0f, 555200)
        assertEquals(557600, OfflineSegments.cut(last))
    }

    @Test fun serialResultsSkipEmptyAndSpaceOnlyAsciiNeighbours() {
        val pieces = listOf("A", "", "2", "中", "1", "Z", "。", "b", "界")
        val metrics = mutableListOf<Int>()
        val session = SegmentingLocalAsrSession({ index, audio, ms ->
            metrics += index
            assertEquals(20000L, audio)
            assertTrue(ms >= 0)
        }) { pieces[metrics.size] }
        try {
            session.accept(FloatArray(2880000))
            assertEquals("A 2中1 Z。b界", session.finish())
            assertEquals((1..9).toList(), metrics)
        } finally {
            session.release()
        }
    }

    @Test fun failureRejectsTheEntireFinal() {
        var calls = 0
        val session = session { if (++calls == 2) error("fake failure") else "ok" }
        try {
            session.accept(FloatArray(960000))
            val error = runCatching { session.finish() }.exceptionOrNull()
            assertTrue(error?.cause is IllegalStateException)
        } finally {
            session.release()
        }
    }

    @Test(timeout = 10000) fun captureContinuesAndReleaseWaitsAndDropsQueuedWork() {
        val entered = CountDownLatch(1)
        val unblock = CountDownLatch(1)
        val done = CountDownLatch(1)
        val calls = AtomicInteger()
        val session = session {
            calls.incrementAndGet()
            entered.countDown()
            unblock.await(5, TimeUnit.SECONDS)
            ""
        }
        try {
            assertNull(session.accept(FloatArray(560001)))
            assertTrue(entered.await(2, TimeUnit.SECONDS))
            assertNull(session.accept(FloatArray(640000)))
            val closer = thread {
                session.release()
                done.countDown()
            }
            assertFalse(done.await(100, TimeUnit.MILLISECONDS))
            unblock.countDown()
            closer.join()
            assertEquals(1, calls.get())
        } finally {
            unblock.countDown()
            session.release()
        }
    }

    @Test fun segmentedSummaryOmitsCallerRtf() {
        val summary = LocalAsrMetrics(LocalAsrModel.XAsrOffline, 2, null, 48000, null,
            0, 10, 10, 4, segmented = true).summary()
        assertFalse(summary.contains("rtf"))
    }
}
