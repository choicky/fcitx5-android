/*
 * SPDX-License-Identifier: LGPL-2.1-or-later
 * SPDX-FileCopyrightText: Copyright 2026 Fcitx5 for Android Contributors
 */
package org.fcitx.fcitx5.android.data.pinyin

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.ByteArrayInputStream
import java.io.IOException
import java.io.InputStream

class PinyinDictionaryInstallerTest {

    @get:Rule
    val temporaryFolder = TemporaryFolder()

    @Test
    fun freshInstallPlacesVerifiedDictionaryDisabled() {
        val content = "dictionary".toByteArray()
        val entry = entry(content)
        val installer = PinyinDictionaryInstaller(temporaryFolder.root)

        val installed = installer.install(entry, ByteArrayInputStream(content))

        assertEquals(temporaryFolder.root.resolve("${entry.fileName}.disable").path, installed.path)
        assertEquals(content.toList(), installed.readBytes().toList())
        assertFalse(installer.target(entry).exists())
        assertTrue(installer.isInstalled(entry))
        assertFalse(temporaryFolder.root.resolve(".${entry.fileName}.download").exists())
    }

    @Test
    fun rejectsMismatchWithoutReplacingExistingDictionary() {
        val content = "dictionary".toByteArray()
        val entry = entry(content)
        val installer = PinyinDictionaryInstaller(temporaryFolder.root)
        val installed = installer.install(entry, ByteArrayInputStream(content))

        val failure = assertThrows(DictionaryInstallFailure.Mismatch::class.java) {
            installer.install(entry, ByteArrayInputStream("different".toByteArray()))
        }

        assertEquals(entry.sha256, failure.expected)
        assertEquals(content.toList(), installed.readBytes().toList())
        assertTrue(installer.isInstalled(entry))
    }

    @Test
    fun cancellationDoesNotReplaceExistingDictionary() {
        val content = "dictionary".toByteArray()
        val entry = entry(content)
        val installer = PinyinDictionaryInstaller(temporaryFolder.root)
        val installed = installer.install(entry, ByteArrayInputStream(content))

        assertThrows(DictionaryInstallFailure.Cancelled::class.java) {
            installer.install(entry, ByteArrayInputStream("replacement".toByteArray()), { true })
        }

        assertEquals(content.toList(), installed.readBytes().toList())
        assertTrue(installer.isInstalled(entry))
    }

    @Test
    fun rejectsWhenThereIsNotEnoughSpace() {
        val content = "dictionary".toByteArray()
        val entry = entry(content)
        val installer = PinyinDictionaryInstaller(temporaryFolder.root)

        // The test cannot control filesystem free space; a negative declared size is invalid
        // input and exercises the same guard without allocating a large fixture.
        val impossible = entry.copy(size = Long.MAX_VALUE)
        assertThrows(DictionaryInstallFailure.NotEnoughSpace::class.java) {
            installer.install(impossible, ByteArrayInputStream(content))
        }
    }

    @Test
    fun removesOnlyTheCatalogArtifact() {
        val content = "dictionary".toByteArray()
        val entry = entry(content)
        val installer = PinyinDictionaryInstaller(temporaryFolder.root)
        installer.install(entry, ByteArrayInputStream(content))

        installer.remove(entry)

        assertFalse(installer.target(entry).exists())
    }

    @Test
    fun resumesACompletePartialDownloadBeforeInstalling() {
        val content = "dictionary".toByteArray()
        val entry = entry(content)
        val installer = PinyinDictionaryInstaller(temporaryFolder.root)
        temporaryFolder.root.resolve(".${entry.fileName}.download").writeBytes(content.copyOf(4))

        val installed = installer.install(entry, { offset ->
            assertEquals(4, offset)
            DictionaryStream(ByteArrayInputStream(content.copyOfRange(4, content.size)), offset)
        })

        assertEquals(content.toList(), installed.readBytes().toList())
        assertTrue(installer.isInstalled(entry))
    }

    @Test
    fun replacesPartialFileWhenServerFallsBackToFullResponse() {
        val content = "dictionary".toByteArray()
        val entry = entry(content)
        val installer = PinyinDictionaryInstaller(temporaryFolder.root)
        temporaryFolder.root.resolve(".${entry.fileName}.download").writeBytes(content.copyOf(4))

        val installed = installer.install(entry, { offset ->
            assertEquals(4, offset)
            // A 200 response is represented by offset zero, so the installer
            // must truncate the partial file instead of appending duplicate bytes.
            DictionaryStream(ByteArrayInputStream(content), 0)
        })

        assertEquals(content.toList(), installed.readBytes().toList())
        assertTrue(installer.isInstalled(entry))
    }

    @Test
    fun reportsMonotonicProgressAndPreservesPartialOnNetworkFailure() {
        val content = "dictionary".toByteArray()
        val entry = entry(content)
        val installer = PinyinDictionaryInstaller(temporaryFolder.root)
        val progress = mutableListOf<Pair<Long, Long>>()
        val source = object : InputStream() {
            private var sent = false

            override fun read(buffer: ByteArray, offset: Int, length: Int): Int {
                if (sent) throw IOException("connection lost")
                sent = true
                content.copyInto(buffer, offset, 0, 4)
                return 4
            }

            override fun read(): Int = error("buffered read expected")
        }

        assertThrows(DictionaryInstallFailure.Io::class.java) {
            installer.install(
                entry,
                { DictionaryStream(source, 0, content.size.toLong()) },
                progress = { done, total -> progress += done to total }
            )
        }

        assertTrue(progress.zipWithNext().all { it.first.first <= it.second.first })
        assertEquals(content.size.toLong(), progress.last().second)
        assertEquals(4L, installer.stagedBytes(entry))
        assertFalse(installer.isInstalled(entry))
        installer.discardDownload(entry)
        assertEquals(0, installer.stagedBytes(entry))
    }

    @Test
    fun updateOntoDisabledDictionaryPreservesDisabledState() {
        val v1 = "dictionary".toByteArray()
        val old = entry(v1)
        val installer = PinyinDictionaryInstaller(temporaryFolder.root)
        val disabled = installer.install(old, ByteArrayInputStream(v1))
        assertEquals(temporaryFolder.root.resolve("${old.fileName}.disable").path, disabled.path)

        val v2 = "replacement".toByteArray()
        val new = old.copy(
            size = v2.size.toLong(),
            sha256 = PinyinDictionaryInstaller.sha256(
                temporaryFolder.newFile("update-disabled-input").also { it.writeBytes(v2) }
            )
        )
        val installed = installer.install(new, ByteArrayInputStream(v2))

        assertEquals(disabled.path, installed.path)
        assertEquals(v2.toList(), disabled.readBytes().toList())
        assertFalse(temporaryFolder.root.resolve(new.fileName).exists())
        assertTrue(installer.isInstalled(new))
    }

    @Test
    fun updateOntoEnabledDictionaryPreservesEnabledState() {
        val v1 = "dictionary".toByteArray()
        val old = entry(v1)
        val installer = PinyinDictionaryInstaller(temporaryFolder.root)
        val enabled = installer.target(old).also { it.writeBytes(v1) }

        val v2 = "replacement".toByteArray()
        val new = old.copy(
            size = v2.size.toLong(),
            sha256 = PinyinDictionaryInstaller.sha256(
                temporaryFolder.newFile("update-enabled-input").also { it.writeBytes(v2) }
            )
        )
        val installed = installer.install(new, ByteArrayInputStream(v2))

        assertEquals(enabled.path, installed.path)
        assertEquals(v2.toList(), enabled.readBytes().toList())
        assertFalse(temporaryFolder.root.resolve("${new.fileName}.disable").exists())
        assertTrue(installer.isInstalled(new))
    }

    @Test
    fun manualImportedDictRemainsEnabled() {
        val manual = temporaryFolder.root.resolve("user-manual.dict")
        manual.writeBytes("manual".toByteArray())
        val dict = org.fcitx.fcitx5.android.data.pinyin.dict.LibIMEDictionary(manual)
        assertTrue(dict.isEnabled)
        assertEquals("user-manual", dict.name)
    }

    @Test
    fun isInstalledAcceptsBothEnabledAndDisabledSpellings() {
        val content = "dictionary".toByteArray()
        val entry = entry(content)
        val installer = PinyinDictionaryInstaller(temporaryFolder.root)
        val disabled = installer.install(entry, ByteArrayInputStream(content))

        assertTrue(installer.isInstalled(entry))
        assertTrue(disabled.renameTo(installer.target(entry)))
        assertTrue(installer.isInstalled(entry))
    }

    private fun entry(content: ByteArray) = PinyinDictionaryCatalogEntry(
        id = "test-dictionary",
        displayName = "Test dictionary",
        displayNameZh = "测试词库",
        category = DictionaryCategory.General,
        version = "test",
        url = "https://example.test/test.dict",
        size = content.size.toLong(),
        sha256 = PinyinDictionaryInstaller.sha256(
            temporaryFolder.newFile("hash-input").also { it.writeBytes(content) }
        ),
        noticeSha256 = "0".repeat(64),
        license = "test",
        licenseUrl = "https://example.test/license",
        sourceRepository = "https://example.test/source",
        sourceRevision = "test",
        sourceInputSha256 = "test",
        englishDisclosure = DictionaryDisclosure("test", "test", "test"),
        chineseDisclosure = DictionaryDisclosure("test", "test", "test"),
        entryCount = 1
    )
}
