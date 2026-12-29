// SPDX-License-Identifier: LGPL-2.1-or-later
package org.fcitx.fcitx5.android.input.voice

import java.util.concurrent.LinkedBlockingQueue
import kotlin.concurrent.thread

/** One producer. The capture ceiling bounds the queue even if decoding stalls. */
internal class SegmentingLocalAsrSession(
    private val metric: (index: Int, audioMs: Long, decodeMs: Long) -> Unit,
    private val decode: (FloatArray) -> String
) : LocalAsrSession {
    private val buffer = FloatArray(OfflineSegments.LIMIT)
    private var size = 0
    private var pendingCut = 0
    private val queue = LinkedBlockingQueue<FloatArray>()
    private val end = FloatArray(0)
    private val text = StringBuilder()
    private var failure: Throwable? = null
    @Volatile private var released = false
    private val worker = thread(name = "X-ASR offline") {
        try {
            var index = 0
            while (true) {
                val samples = queue.take()
                if (samples === end || released) break
                val start = System.nanoTime()
                val piece = try {
                    decode(samples)
                } finally {
                    metric(++index, samples.size * 1000L / OfflineSegments.RATE,
                        (System.nanoTime() - start) / 1_000_000)
                }
                if (piece.isEmpty()) continue
                if (text.isNotEmpty() && text.last().asciiWord() && piece.first().asciiWord()) {
                    text.append(' ')
                }
                text.append(piece)
            }
        } catch (error: Throwable) {
            failure = error
        }
    }

    private fun Char.asciiWord() = this in 'a'..'z' || this in 'A'..'Z' || this in '0'..'9'

    override fun accept(samples: FloatArray): String? {
        var offset = 0
        while (offset < samples.size) {
            if (pendingCut != 0) {
                queue.add(buffer.copyOf(pendingCut))
                buffer.copyInto(buffer, 0, pendingCut, size)
                size -= pendingCut
                pendingCut = 0
            }
            val count = minOf(samples.size - offset, buffer.size - size)
            samples.copyInto(buffer, size, offset, offset + count)
            offset += count
            size += count
            // An utterance ending exactly at 35 s still gets its original single decode.
            if (size == buffer.size) pendingCut = checkNotNull(OfflineSegments.cut(buffer))
        }
        return null
    }

    override fun finish(): String {
        check(!released)
        queue.add(buffer.copyOf(size))
        queue.add(end)
        worker.join()
        check(!released)
        failure?.let { throw IllegalStateException("Offline segment failed", it) }
        return text.toString()
    }

    override fun release() {
        released = true
        queue.clear()
        queue.add(end)
        // Never hand back a native lease while its stream is still decoding.
        var interrupted = false
        while (worker.isAlive) {
            try {
                worker.join()
            } catch (_: InterruptedException) {
                interrupted = true
            }
        }
        if (interrupted) Thread.currentThread().interrupt()
    }
}
