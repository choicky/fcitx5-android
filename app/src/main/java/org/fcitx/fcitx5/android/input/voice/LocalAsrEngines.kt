/*
 * SPDX-License-Identifier: LGPL-2.1-or-later
 * SPDX-FileCopyrightText: Copyright 2026 Fcitx5 for Android Contributors
 */

package org.fcitx.fcitx5.android.input.voice

import com.k2fsa.sherpa.onnx.OfflineFunAsrNanoModelConfig
import com.k2fsa.sherpa.onnx.OfflineModelConfig
import com.k2fsa.sherpa.onnx.OfflineRecognizer
import com.k2fsa.sherpa.onnx.OfflineRecognizerConfig
import com.k2fsa.sherpa.onnx.OfflineTransducerModelConfig
import com.k2fsa.sherpa.onnx.OnlineModelConfig
import com.k2fsa.sherpa.onnx.OnlineRecognizer
import com.k2fsa.sherpa.onnx.OnlineRecognizerConfig
import com.k2fsa.sherpa.onnx.OnlineTransducerModelConfig
import timber.log.Timber
import org.fcitx.tinyasr.TinyAsr
import java.io.File

/** sherpa-onnx v1.13.8 is included in every build variant. */
internal object LocalAsrEngines {

    const val AVAILABLE = true

    fun available(model: LocalAsrModel) =
        if (model == LocalAsrModel.TinyAsrChinese) TinyAsr.available else AVAILABLE

    /**
     * Two 960 ms chunks of zero padding at stop. The previous one-chunk (960 ms)
     * padding left the last partial chunk undecoded on a 16.2 s two-sentence
     * clip: the final text lost its last two characters. Two chunks restore the
     * tail; the padding is decoded faster than real time, so it does not add two
     * seconds of stop-to-final latency.
     */
    const val X_ASR_STREAMING_TAIL_MS = 1920

    /**
     * The streaming export rarely emits sentence-final punctuation. On the fixed
     * corpus, modified_beam_search (default four paths) lowered mean CER against
     * the offline X-ASR reference from 0.0767 to 0.0584 together with the
     * two-chunk tail, and restored the final punctuation on one of seven clips.
     * Most final punctuation is still absent from the model output itself; this
     * decoder setting does not invent it.
     */
    const val X_ASR_STREAMING_DECODING = "modified_beam_search"

    fun load(model: LocalAsrModel, modelDir: File, threads: Int): LocalAsrRecognizer =
        when (model) {
            LocalAsrModel.TinyAsrChinese -> object : LocalAsrRecognizer {
                private val engine = TinyAsr.open(modelDir, threads)
                override fun newSession() = BufferingLocalAsrSession(engine::transcribe)
                override fun release() = engine.close()
            }
            LocalAsrModel.FunAsrNano -> funAsrNano(modelDir, threads)
            LocalAsrModel.XAsrOffline -> xAsrOffline(modelDir, threads)
            LocalAsrModel.XAsrStreaming960 -> zipformer(
                modelDir, threads, "encoder.int8.onnx", "decoder.onnx", "joiner.int8.onnx", "",
                trailingSilenceSamples = AudioCapture.SAMPLE_RATE * X_ASR_STREAMING_TAIL_MS / 1000,
                decodingMethod = X_ASR_STREAMING_DECODING
            )
        }

    private fun zipformer(
        dir: File,
        threads: Int,
        encoder: String,
        decoder: String,
        joiner: String,
        modelType: String,
        trailingSilenceSamples: Int = 0,
        decodingMethod: String = "greedy_search"
    ): LocalAsrRecognizer {
        val recognizer = OnlineRecognizer(
            config = OnlineRecognizerConfig(
                modelConfig = OnlineModelConfig(
                    transducer = OnlineTransducerModelConfig(
                        encoder = dir.resolve(encoder).path,
                        decoder = dir.resolve(decoder).path,
                        joiner = dir.resolve(joiner).path
                    ),
                    tokens = dir.resolve("tokens.txt").path,
                    numThreads = threads,
                    modelType = modelType
                ),
                enableEndpoint = false,
                decodingMethod = decodingMethod
            )
        )
        return object : LocalAsrRecognizer {
            override fun newSession(): LocalAsrSession {
                val stream = recognizer.createStream()
                return StreamingLocalAsrSession(object : StreamingDecoder {
                    override fun acceptWaveform(samples: FloatArray) =
                        stream.acceptWaveform(samples, AudioCapture.SAMPLE_RATE)

                    override fun decodeReady(): String {
                        while (recognizer.isReady(stream)) recognizer.decode(stream)
                        return recognizer.getResult(stream).text
                    }

                    override fun inputFinished() = stream.inputFinished()
                    override fun release() = stream.release()
                }, trailingSilenceSamples)
            }

            override fun release() = recognizer.release()
        }
    }

    private fun xAsrOffline(dir: File, threads: Int): LocalAsrRecognizer {
        val recognizer = OfflineRecognizer(
            config = OfflineRecognizerConfig(
                modelConfig = OfflineModelConfig(
                    transducer = OfflineTransducerModelConfig(
                        encoder = dir.resolve("encoder-epoch-99-avg-1.int8.onnx").path,
                        decoder = dir.resolve("decoder-epoch-99-avg-1.onnx").path,
                        joiner = dir.resolve("joiner-epoch-99-avg-1.int8.onnx").path
                    ),
                    tokens = dir.resolve("tokens.txt").path,
                    numThreads = threads
                ),
                decodingMethod = "modified_beam_search"
            )
        )
        return object : LocalAsrRecognizer {
            override fun newSession(): LocalAsrSession {
                return SegmentingLocalAsrSession({ index, audio, duration ->
                    Timber.i("X-ASR segment=%d audio=%dms decode=%dms", index, audio, duration)
                }) { samples ->
                    // A new lease may overlap a cancelled session draining its last stream.
                    synchronized(recognizer) { decode(samples) }
                }
            }

            private fun decode(samples: FloatArray): String {
                val stream = recognizer.createStream()
                return try {
                    stream.acceptWaveform(samples, AudioCapture.SAMPLE_RATE)
                    recognizer.decode(stream)
                    recognizer.getResult(stream).text
                } finally {
                    stream.release()
                }
            }

            override fun release() = recognizer.release()
        }
    }

    private fun funAsrNano(dir: File, threads: Int): LocalAsrRecognizer {
        val recognizer = OfflineRecognizer(
            config = OfflineRecognizerConfig(
                modelConfig = OfflineModelConfig(
                    funasrNano = OfflineFunAsrNanoModelConfig(
                        encoderAdaptor = dir.resolve("encoder_adaptor.int8.onnx").path,
                        llm = dir.resolve("llm.int8.onnx").path,
                        embedding = dir.resolve("embedding.int8.onnx").path,
                        tokenizer = dir.resolve("Qwen3-0.6B").path
                    ),
                    numThreads = threads
                )
            )
        )
        return object : LocalAsrRecognizer {
            override fun newSession(): LocalAsrSession = BufferingLocalAsrSession { samples ->
                val stream = recognizer.createStream()
                try {
                    stream.acceptWaveform(samples, AudioCapture.SAMPLE_RATE)
                    recognizer.decode(stream)
                    recognizer.getResult(stream).text
                } finally {
                    stream.release()
                }
            }

            override fun release() = recognizer.release()
        }
    }
}
