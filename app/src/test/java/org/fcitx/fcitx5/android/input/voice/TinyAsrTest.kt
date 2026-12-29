// SPDX-License-Identifier: LGPL-2.1-or-later
package org.fcitx.fcitx5.android.input.voice

import org.fcitx.tinyasr.TinyAsr
import org.junit.Assert.*
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.util.zip.GZIPOutputStream

class TinyAsrTest {
    private val model = LocalAsrModel.TinyAsrChinese
    private val service = AsrServiceId.Local(model)
    private val selection = VoiceSelection(service, setOf(service), true)

    @Test fun mixedWordsKeepJoinAcrossPieces() {
        val input = """[[{"text":"中","start":0},{"text":"文","join":true}],
            [{"text":"A"},{"text":"B","join":false},{"text":"。","join":true}]]"""
        assertEquals("中文 A B。", TinyAsr.joinPieces(input.encodeToByteArray()))
    }

    @Test fun emptyResultIsEmpty() {
        for (input in listOf("[]", "[[],[]]")) assertEquals("", TinyAsr.joinPieces(input.encodeToByteArray()))
    }

    @Test fun malformedResultNeverExposesInput() {
        for (input in listOf("", "{}", "[[{}]]", """[[{"text":"private","join":1}]]""")) {
            val failure = runCatching { TinyAsr.joinPieces(input.encodeToByteArray()) }.exceptionOrNull()
            assertTrue(failure is IllegalArgumentException)
            assertEquals("Malformed tinyasr result", failure?.message)
            assertNull(failure?.cause)
        }
    }

    @Test fun exactInflationRejectsShortLongOrDamagedData() {
        val data = byteArrayOf(1, 2, 3)
        val output = ByteArrayOutputStream()
        GZIPOutputStream(output).use { it.write(data) }
        val zipped = output.toByteArray()
        assertArrayEquals(data, TinyAsr.inflate(zipped.inputStream(), 3))
        for (n in listOf(2, 4)) assertTrue(runCatching { TinyAsr.inflate(zipped.inputStream(), n) }.isFailure)
        zipped[zipped.size - 8]++
        assertTrue(runCatching { TinyAsr.inflate(zipped.inputStream(), 3) }.isFailure)
    }

    @Test fun engineAndBothDownloadedFilesUseOneRevision() {
        val entry = ModelCatalogEntry.of(model)
        assertTrue(TinyAsr.REVISION.matches(Regex("[0-9a-f]{40}")))
        assertEquals(TinyAsr.REVISION, entry.version)
        assertEquals(listOf("zh.tzf.gz", "silero_vad.onnx.gz").map {
            "https://raw.githubusercontent.com/dkaraush/tinyasr/${TinyAsr.REVISION}/models/$it"
        }, entry.files.map { entry.downloadUrl(it) })
        assertEquals(39185302L, entry.totalBytes)
    }

    @Test fun installedAndEnabledIsManualOnly() {
        val local = LocalStatus(true, setOf(model))
        assertFalse(model.production)
        assertFalse(model.recommendationEligible)
        assertEquals(Recommendation.Nothing,
            recommend(local, selection, SystemAsrAuthorization.Declined) { false })
        assertNull(fallbackTarget(AsrServiceId.Qwen, selection, local))
        assertEquals(AsrResolution.Ready(service, VoiceBackendKind.LocalAsr(model)),
            resolveCurrentService(selection, local, SystemAsrAuthorization.Declined, { false }, ExternalServices.None))
    }

    @Test fun absentEngineMakesInstalledServiceUnavailable() {
        val local = LocalStatus(true, setOf(model)) { false }
        assertEquals(AsrResolution.CurrentUnavailable(service, UnavailableReason.NoLocalRuntime),
            resolveCurrentService(selection, local, SystemAsrAuthorization.Declined, { false }, ExternalServices.None))
    }
}
