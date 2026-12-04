/*
 * SPDX-License-Identifier: LGPL-2.1-or-later
 * SPDX-FileCopyrightText: Copyright 2021-2023 Fcitx5 for Android Contributors
 */
package org.fcitx.fcitx5.android.data.pinyin

import org.fcitx.fcitx5.android.R
import org.fcitx.fcitx5.android.core.data.DataManager
import org.fcitx.fcitx5.android.data.pinyin.dict.BuiltinDictionary
import org.fcitx.fcitx5.android.data.pinyin.dict.LibIMEDictionary
import org.fcitx.fcitx5.android.data.pinyin.dict.PinyinDictionary
import org.fcitx.fcitx5.android.utils.appContext
import org.fcitx.fcitx5.android.utils.errorArg
import timber.log.Timber
import java.io.File
import java.io.IOException
import java.io.InputStream

object PinyinDictManager {

    private val pinyinDicDir = File(
        appContext.getExternalFilesDir(null)!!, "data/pinyin/dictionaries"
    ).also { it.mkdirs() }

    internal val dictionaryDirectory: File
        get() = pinyinDicDir

    private val builtinPinyinDictDir = File(
        DataManager.dataDir, "usr/share/fcitx5/pinyin/dictionaries"
    )

    /** The built-in English vocabulary the mixed-input engine reads, installed
     *  beside the Pinyin dictionary directory. Read-only metadata source for the
     *  Dictionary Manager; never a runtime-selectable dictionary. */
    internal val englishVocabularyFile: File
        get() = EnglishLexiconResource.file(builtinPinyinDictDir)

    private val nativeDir = File(appContext.applicationInfo.nativeLibraryDir)

    private val scel2org5 by lazy { File(nativeDir, scel2org5Name) }

    fun listDictionaries(): List<PinyinDictionary> {
        val builtin = mutableListOf<PinyinDictionary>()
        builtinPinyinDictDir.listFiles()?.forEach {
            if (it.extension == PinyinDictionary.Type.LibIME.ext) {
                builtin.add(BuiltinDictionary(it))
            }
        }
        builtin.sortBy { it.name }
        val user = mutableListOf<PinyinDictionary>()
        pinyinDicDir.listFiles()?.forEach {
            PinyinDictionary.new(it)?.let { dict ->
                if (dict is LibIMEDictionary) {
                    user.add(dict)
                }
            }
        }
        user.sortBy { it.name }
        return builtin + user
    }

    fun importFromFile(file: File): Result<LibIMEDictionary> = runCatching {
        val raw =
            PinyinDictionary.new(file) ?: errorArg(R.string.exception_dict_filename, file.path)
        // convert to libime format in dictionaries dir
        // preserve original file name
        val new = raw.toLibIMEDictionary(
            File(
                pinyinDicDir,
                file.nameWithoutExtension + ".${PinyinDictionary.Type.LibIME.ext}"
            )
        )
        Timber.d("Converted $raw to $new")
        new
    }

    fun importFromInputStream(stream: InputStream, name: String): Result<LibIMEDictionary> {
        val tempFile = File(appContext.cacheDir, name)
        tempFile.outputStream().use {
            stream.copyTo(it)
        }
        val new = importFromFile(tempFile)
        tempFile.delete()
        return new
    }

    internal fun installCatalogEntry(
        entry: PinyinDictionaryCatalogEntry,
        source: (Long) -> DictionaryStream?,
        cancelled: () -> Boolean = { false },
        progress: (Long, Long) -> Unit = { _, _ -> },
        verifying: () -> Unit = {}
    ): Result<LibIMEDictionary> = runCatching {
        val file = PinyinDictionaryInstaller(pinyinDicDir).install(
            entry, source, cancelled, progress, verifying
        )
        // Phase 5D: successful install/update takes the installed-version identity of
        // the catalog that shipped these bytes.
        recordCatalogInstall(entry)
        PinyinDictionary.new(file) as? LibIMEDictionary
            ?: errorArg(R.string.exception_dict_filename, file.path)
    }

    internal fun stagedCatalogBytes(entry: PinyinDictionaryCatalogEntry): Long =
        PinyinDictionaryInstaller(pinyinDicDir).stagedBytes(entry)

    internal fun discardCatalogDownload(entry: PinyinDictionaryCatalogEntry) {
        PinyinDictionaryInstaller(pinyinDicDir).discardDownload(entry)
    }

    private val catalogInstallState = PinyinDictionaryInstallState(pinyinDicDir)

    @Volatile
    private var catalogRecords: Map<String, DictionaryInstallRecord> = emptyMap()

    @Volatile
    private var mismatchedCatalogIds: Set<String> = emptySet()

    internal fun catalogRecords(): Map<String, DictionaryInstallRecord> = catalogRecords

    internal fun mismatchedCatalogIds(): Set<String> = mismatchedCatalogIds

    /**
     * Re-read the install identity store without touching dictionary bytes. Cheap;
     * safe from any thread.
     */
    internal fun refreshCatalogRecords(): Map<String, DictionaryInstallRecord> =
        catalogInstallState.load().also { catalogRecords = it }

    /** Record the current catalog identity for a verified catalog artifact on disk. */
    internal fun recordCatalogInstall(entry: PinyinDictionaryCatalogEntry) {
        catalogInstallState.record(entry)
        mismatchedCatalogIds = mismatchedCatalogIds - entry.id
        refreshCatalogRecords()
    }

    /**
     * Phase 5D recovery + migration entry point. Hashes installed catalog files, so
     * callers must run it off the main thread (dictionary directory IO only).
     */
    internal fun recoverCatalogIdentity(): Map<String, DictionaryInstallRecord> {
        catalogInstallState.recover(PinyinDictionaryCatalog.entries)
        catalogInstallState.migrate(PinyinDictionaryCatalog.entries)
        mismatchedCatalogIds = catalogInstallState.mismatchedUnrecorded(PinyinDictionaryCatalog.entries)
        return refreshCatalogRecords()
    }

    internal fun forgetCatalogRecord(id: String) {
        catalogInstallState.forget(id)
        mismatchedCatalogIds = mismatchedCatalogIds - id
        refreshCatalogRecords()
    }

    fun sougouDictConv(src: String, dest: String) {
        val process = Runtime.getRuntime()
            .exec(
                arrayOf(scel2org5.absolutePath, "-o", dest, src),
                arrayOf("LD_LIBRARY_PATH=${nativeDir.absolutePath}")
            )
        process.waitFor()
        if (process.exitValue() != 0) {
            throw IOException(process.errorStream.bufferedReader().readText())
        }
    }

    @JvmStatic
    external fun pinyinDictConv(src: String, dest: String, mode: Boolean)

    const val MODE_BIN_TO_TXT = true
    const val MODE_TXT_TO_BIN = false
    private const val scel2org5Name = "libscel2org5.so"

}
