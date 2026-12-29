// SPDX-License-Identifier: LGPL-2.1-or-later
package org.fcitx.tinyasr

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.DataInputStream
import java.io.File
import java.io.InputStream
import java.util.zip.GZIPInputStream

private object Native {
    external fun load(model: ByteArray, vad: ByteArray, threads: Int): Long
    external fun transcribe(handle: Long, samples: FloatArray): ByteArray
    external fun free(handle: Long)
}

@Serializable
private data class Word(val text: String, val join: Boolean = false)

private val json = Json { ignoreUnknownKeys = true }

/** A single owner serializes all access, including disposal after a cancelled session. */
class TinyAsr private constructor(private var handle: Long) : AutoCloseable {
    @Synchronized
    fun transcribe(samples: FloatArray): String {
        check(handle != 0L) { "tinyasr model closed" }
        return joinPieces(Native.transcribe(handle, samples))
    }

    @Synchronized
    override fun close() {
        if (handle == 0L) return
        Native.free(handle)
        handle = 0
    }

    companion object {
        const val MODEL = "zh.tzf.gz"
        const val VAD = "silero_vad.onnx.gz"
        const val REVISION = BuildConfig.REVISION

        val available by lazy {
            try {
                System.loadLibrary("tinyasr_jni")
                true
            } catch (_: UnsatisfiedLinkError) {
                false
            }
        }

        fun open(directory: File, threads: Int): TinyAsr {
            check(available) { "tinyasr requires the arm64-v8a native library" }
            require(threads > 0)
            val model = inflate(directory.resolve(MODEL).inputStream(), 49852403)
            val vad = inflate(directory.resolve(VAD).inputStream(), 2204103)
            return TinyAsr(Native.load(model, vad, threads).also { check(it != 0L) })
        }

        /** Bound allocation before inflation, require exact length and consume the gzip trailer. */
        fun inflate(input: InputStream, size: Int): ByteArray = input.use { raw ->
            DataInputStream(GZIPInputStream(raw)).use { stream ->
                val data = ByteArray(size)
                stream.readFully(data)
                require(stream.read() == -1) { "Unexpected tinyasr model length" }
                data
            }
        }

        fun joinPieces(bytes: ByteArray): String {
            val pieces = try {
                json.decodeFromString<List<List<Word>>>(bytes.decodeToString(throwOnInvalidSequence = true))
            } catch (_: Exception) {
                // Serialization errors may include recognized words. Never forward their text.
                throw IllegalArgumentException("Malformed tinyasr result")
            }
            return buildString {
                for (piece in pieces) for (word in piece) {
                    if (word.text.isEmpty()) continue
                    if (isNotEmpty() && !word.join) append(' ')
                    append(word.text)
                }
            }
        }
    }
}
