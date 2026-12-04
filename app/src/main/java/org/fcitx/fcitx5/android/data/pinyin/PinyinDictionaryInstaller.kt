/*
 * SPDX-License-Identifier: LGPL-2.1-or-later
 * SPDX-FileCopyrightText: Copyright 2026 Fcitx5 for Android Contributors
 */
package org.fcitx.fcitx5.android.data.pinyin

import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.security.MessageDigest

internal sealed class DictionaryInstallFailure(message: String) : Exception(message) {
    class Cancelled : DictionaryInstallFailure("cancelled")
    class NotEnoughSpace(val needed: Long, val available: Long) :
        DictionaryInstallFailure("needs $needed bytes, $available available")
    class Mismatch(val expected: String, val actual: String) :
        DictionaryInstallFailure("dictionary SHA-256 mismatch")
    class Io(cause: IOException) : DictionaryInstallFailure(cause.message ?: "I/O failure")
}

internal data class DictionaryStream(
    val input: InputStream,
    val offset: Long,
    /** Total bytes represented by this response, when the HTTP response knows it. */
    val totalSize: Long? = null
)

/** Installs one verified `.dict` artifact without touching the active file until verification. */
internal class PinyinDictionaryInstaller(private val root: File) {

    fun target(entry: PinyinDictionaryCatalogEntry) = root.resolve(entry.fileName)

    // Identity spans both spellings of the live file: a disabled catalog dictionary
    // is still the installed bytes under `<id>.dict.disable`.
    fun isInstalled(entry: PinyinDictionaryCatalogEntry): Boolean =
        PinyinDictionaryInstallState.activeFile(root, entry)
            ?.let { it.length() == entry.size && sha256(it) == entry.sha256 } ?: false

    fun stagedBytes(entry: PinyinDictionaryCatalogEntry): Long =
        staged(entry).takeIf { it.isFile }?.length()?.coerceAtMost(entry.size) ?: 0

    fun discardDownload(entry: PinyinDictionaryCatalogEntry) {
        staged(entry).delete()
    }

    fun install(
        entry: PinyinDictionaryCatalogEntry,
        source: InputStream,
        cancelled: () -> Boolean = { false },
        progress: (Long, Long) -> Unit = { _, _ -> },
        verifying: () -> Unit = {}
    ): File = install(entry, { DictionaryStream(source, 0) }, cancelled, progress, verifying)

    fun install(
        entry: PinyinDictionaryCatalogEntry,
        source: (Long) -> DictionaryStream?,
        cancelled: () -> Boolean = { false },
        progress: (Long, Long) -> Unit = { _, _ -> },
        verifying: () -> Unit = {}
    ): File {
        root.mkdirs()
        val available = root.usableSpace
        val staged = staged(entry)
        val existing = staged.takeIf { it.isFile }?.length()?.coerceAtMost(entry.size) ?: 0
        if (available < entry.size - existing) {
            throw DictionaryInstallFailure.NotEnoughSpace(entry.size - existing, available)
        }
        try {
            if (existing == entry.size && sha256(staged) == entry.sha256) {
                verifying()
                return swapIn(entry, staged)
            }
            val stream = source(existing) ?: throw IOException("no dictionary response")
            stream.input.use { input ->
                val append = existing > 0 && stream.offset == existing
                val copied = if (append) existing else 0
                val output = if (append) FileOutputStream(staged, true) else staged.outputStream()
                output.use {
                    copyVerified(
                        entry,
                        input,
                        it,
                        copied,
                        stream.totalSize ?: entry.size,
                        cancelled,
                        progress,
                        verifying
                    )
                }
            }
            return swapIn(entry, staged)
        } catch (e: DictionaryInstallFailure) {
            if (e is DictionaryInstallFailure.Mismatch) staged.delete()
            throw e
        } catch (e: IOException) {
            throw DictionaryInstallFailure.Io(e)
        }
    }

    fun remove(entry: PinyinDictionaryCatalogEntry) {
        val destination = PinyinDictionaryInstallState.activeFile(root, entry) ?: return
        val trash = destination.resolveSibling(".${destination.name}.trash")
        trash.delete()
        if (destination.renameTo(trash)) trash.delete() else destination.delete()
    }

    private fun copyVerified(
        entry: PinyinDictionaryCatalogEntry,
        source: InputStream,
        output: OutputStream,
        offset: Long,
        totalSize: Long,
        cancelled: () -> Boolean,
        progress: (Long, Long) -> Unit,
        verifying: () -> Unit
    ) {
        val digest = MessageDigest.getInstance("SHA-256")
        val buffer = ByteArray(64 * 1024)
        var copied = offset
        if (offset > 0) {
            root.resolve(".${entry.fileName}.download").inputStream().use { existing ->
                while (true) {
                    val count = existing.read(buffer)
                    if (count < 0) break
                    digest.update(buffer, 0, count)
                }
            }
        }
        progress(copied, totalSize)
        while (true) {
            if (cancelled()) throw DictionaryInstallFailure.Cancelled()
            val count = source.read(buffer)
            if (count < 0) break
            copied += count
            if (copied > entry.size) {
                throw DictionaryInstallFailure.Mismatch(entry.sha256, "oversized")
            }
            digest.update(buffer, 0, count)
            output.write(buffer, 0, count)
            progress(copied, totalSize)
        }
        verifying()
        val actual = digest.digest().joinToString("") { "%02x".format(it) }
        if (copied != entry.size || actual != entry.sha256) {
            throw DictionaryInstallFailure.Mismatch(entry.sha256, actual)
        }
    }

    private fun swapIn(entry: PinyinDictionaryCatalogEntry, staged: File): File {
        val old = root.resolve(".${entry.fileName}.old")
        old.delete()
        val live = PinyinDictionaryInstallState.activeFile(root, entry)
        if (live == null) {
            // Fresh catalog download installs disabled (`<id>.dict.disable`).
            val disabledTarget = root.resolve("${entry.fileName}.disable")
            if (!staged.renameTo(disabledTarget)) {
                throw IOException("cannot install ${disabledTarget.name}")
            }
            return disabledTarget
        }
        // Update onto an existing catalog dictionary preserves its enabled/disabled state.
        val wasDisabled = live.name != entry.fileName
        if (!live.renameTo(old)) {
            throw IOException("cannot preserve ${live.name}")
        }
        val installed = root.resolve(entry.fileName)
        if (!staged.renameTo(installed)) {
            old.renameTo(live)
            throw IOException("cannot install ${installed.name}")
        }
        // Re-apply the disable suffix; if that rename fails the verified bytes simply
        // stay enabled, which is recoverable and loses no data.
        val finalFile = if (wasDisabled && !installed.renameTo(live)) {
            installed
        } else {
            live
        }
        old.delete()
        return finalFile
    }

    private fun staged(entry: PinyinDictionaryCatalogEntry) =
        root.resolve(".${entry.fileName}.download")

    companion object {
        fun sha256(file: File): String = MessageDigest.getInstance("SHA-256").apply {
            file.inputStream().use { input ->
                val buffer = ByteArray(64 * 1024)
                while (true) {
                    val count = input.read(buffer)
                    if (count < 0) break
                    update(buffer, 0, count)
                }
            }
        }.digest().joinToString("") { "%02x".format(it) }
    }
}
