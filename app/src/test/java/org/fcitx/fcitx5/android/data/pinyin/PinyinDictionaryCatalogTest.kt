/*
 * SPDX-License-Identifier: LGPL-2.1-or-later
 */
package org.fcitx.fcitx5.android.data.pinyin

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.File
import java.security.MessageDigest
import java.util.Locale

class PinyinDictionaryCatalogTest {

    @Before
    fun setUp() {
        PinyinDictionaryCatalog.indexBytesProvider = { bundledIndexBytes() }
    }

    @After
    fun tearDown() {
        PinyinDictionaryCatalog.indexBytesProvider = null
    }

    private fun bundledIndexBytes(): ByteArray {
        val candidates = listOf(
            File("src/main/assets/${PinyinDictionaryCatalog.INDEX_ASSET_PATH}"),
            File("app/src/main/assets/${PinyinDictionaryCatalog.INDEX_ASSET_PATH}")
        )
        val file = candidates.firstOrNull { it.isFile }
            ?: error("Bundled index asset not found in ${candidates.map { it.path }}")
        return file.readBytes()
    }

    @Test
    fun embeddedIndexMatchesPinnedSha256AndParsesFiveEntriesInOrder() {
        val bytes = bundledIndexBytes()
        val digest = MessageDigest.getInstance("SHA-256").digest(bytes)
            .joinToString("") { "%02x".format(it) }
        assertEquals(PinyinDictionaryCatalog.INDEX_SHA256, digest)

        assertEquals("choicky/fusion-dictionaries", PinyinDictionaryCatalog.RELEASE_REPOSITORY)
        assertEquals("dictionary-v1.2.0", PinyinDictionaryCatalog.RELEASE_TAG)
        assertEquals("0.1.3", PinyinDictionaryCatalog.minBaseVersion)
        assertTrue(PinyinDictionaryCatalog.baseCompatible("0.1.3-fusion.17"))
        assertFalse(PinyinDictionaryCatalog.baseCompatible("0.1.2-fusion.1"))

        assertEquals(
            listOf("rime-frost", "rime-wanxiang", "custom-pinyin", "zhwiki", "rime-ice"),
            PinyinDictionaryCatalog.entries.map { it.id }
        )
        val properNounIds = PinyinDictionaryCatalog.entries
            .filter { it.category == DictionaryCategory.ProperNoun }
            .map { it.id }
        assertEquals(listOf("zhwiki"), properNounIds)
        val generalIds = PinyinDictionaryCatalog.entries
            .filter { it.category == DictionaryCategory.General }
            .map { it.id }
        assertEquals(listOf("rime-frost", "rime-wanxiang", "custom-pinyin", "rime-ice"), generalIds)
    }

    @Test
    fun releaseEntriesCarryPinnedArtifactAndSourceMetadata() {
        val hex64 = Regex("^[0-9a-f]{64}$")
        PinyinDictionaryCatalog.entries.forEach { entry ->
            assertEquals(
                "https://github.com/choicky/fusion-dictionaries/releases/download/dictionary-v1.2.0/${entry.id}.dict",
                entry.url
            )
            assertTrue(hex64.matches(entry.sha256))
            assertNotNull(entry.noticeSha256)
            assertTrue(hex64.matches(entry.noticeSha256!!))
            assertEquals(40, entry.sourceRevision.length)
            if (entry.sourceInputSha256 != null) assertTrue(hex64.matches(entry.sourceInputSha256))
            assertTrue(entry.size > 0)
            assertTrue(entry.entryCount == null || entry.entryCount > 0)
            assertTrue(entry.license.isNotBlank())
            assertTrue(entry.licenseUrl.startsWith("https://"))
            assertTrue(entry.sourceRepository.startsWith("https://"))
            assertTrue(entry.attribution.isNotBlank())
            assertTrue(entry.modificationStatement.isNotBlank())
            assertTrue(entry.displayNameZh.isNotBlank())
        }
    }

    @Test
    fun releaseEntriesMatchPublishedReleaseIndex() {
        assertEquals(37_322_174L, PinyinDictionaryCatalog.find("rime-frost")!!.size)
        assertEquals(
            "b4880861161d585b21413fe554aa8f416beb39d68cf4ce3fba728df5fea584ff",
            PinyinDictionaryCatalog.find("rime-frost")!!.sha256
        )
        assertEquals(2_010_605L, PinyinDictionaryCatalog.find("rime-frost")!!.entryCount)
        assertEquals(24_683_718L, PinyinDictionaryCatalog.find("rime-wanxiang")!!.size)
        assertEquals(
            "492a452604f1d63ec1edf5682846291db72f3caadc3b6cc8e51af52fab3772da",
            PinyinDictionaryCatalog.find("rime-wanxiang")!!.sha256
        )
        assertEquals(1_425_249L, PinyinDictionaryCatalog.find("rime-wanxiang")!!.entryCount)
    }

    @Test
    fun catalogKeepsLocalizedAndCanonicalNames() {
        val frost = PinyinDictionaryCatalog.find("rime-frost")
        val wanxiang = PinyinDictionaryCatalog.find("rime-wanxiang")

        assertNotNull(frost)
        assertNotNull(wanxiang)
        assertEquals("白霜", frost!!.localizedDisplayName(Locale.SIMPLIFIED_CHINESE))
        assertEquals("Rime Frost", frost.localizedDisplayName(Locale.ENGLISH))
        assertEquals("Rime-Frost", frost.canonicalName)
        assertEquals("万象", wanxiang!!.localizedDisplayName(Locale.SIMPLIFIED_CHINESE))
        assertEquals("Wanxiang (jichu)", wanxiang.localizedDisplayName(Locale.ENGLISH))
        assertEquals("Rime-Wanxiang (jichu)", wanxiang.canonicalName)
    }

    @Test
    fun normalizedCustomEntryUsesProjectReleaseMetadata() {
        val custom = PinyinDictionaryCatalog.find("custom-pinyin")!!
        assertEquals(28_438_655L, custom.size)
        assertEquals(1_498_781L, custom.entryCount)
        assertEquals("0673212e83c9db1fef24fdf950b22c994bf27e9c", custom.version)
        assertEquals("CC-BY-SA-4.0", custom.license)
        assertEquals("CustomPinyinDictionary", custom.canonicalName)
        assertEquals(DictionaryCategory.General, custom.category)
    }

    @Test
    fun zhwikiUsesWikimediaProvenanceMetadata() {
        val zhwiki = PinyinDictionaryCatalog.find("zhwiki")!!
        assertEquals(
            "GFDL-1.3-or-later AND CC-BY-SA-4.0 (generated Wikimedia text data; exceptions/Terms of Use apply)",
            zhwiki.license
        )
        assertEquals(34_496_975L, zhwiki.size)
        assertEquals(1_673_006L, zhwiki.entryCount)
        assertEquals(DictionaryCategory.ProperNoun, zhwiki.category)
        assertTrue(zhwiki.modificationStatement.contains("normalized"))
    }

    @Test
    fun iceIsNormalCatalogDownloadWithPublishedMetadata() {
        val ice = PinyinDictionaryCatalog.find("rime-ice")!!
        assertEquals("雾凇", ice.localizedDisplayName(Locale.SIMPLIFIED_CHINESE))
        assertEquals("Rime Ice", ice.localizedDisplayName(Locale.ENGLISH))
        assertEquals("Rime-Ice", ice.canonicalName)
        assertEquals(DictionaryCategory.General, ice.category)
        assertEquals(
            "https://github.com/choicky/fusion-dictionaries/releases/download/dictionary-v1.2.0/rime-ice.dict",
            ice.url
        )
        assertEquals(
            "c06ec1aea2dc3debd47a0dc3928670dce6217e9fad4dbcc80bdedc56a8492f09",
            ice.sha256
        )
        assertEquals(33_798_182L, ice.size)
        assertEquals(1_885_206L, ice.entryCount)
    }

    @Test
    fun loaderRejectsWrongSchema() {
        val logs = mutableListOf<String>()
        val json = validIndexJson(schema = "fcitx5-moqi-dictionary-index-v2")
        val loaded = PinyinDictionaryCatalog.parseIndex(json.toByteArray(), logger = logs::add)
        assertTrue(loaded.entries.isEmpty())
        assertTrue(logs.any { it.contains("schema", ignoreCase = true) })
    }

    @Test
    fun loaderRejectsMissingRequiredField() {
        val logs = mutableListOf<String>()
        val json = """
            {
              "schema": "fcitx5-moqi-dictionary-index-v3",
              "release_tag": "dictionary-v1.2.0",
              "min_client_versions": {"android": "0.1.3"},
              "dictionaries": [
                {
                  "id": "demo",
                  "display_name": "Demo"
                }
              ]
            }
        """.trimIndent()
        val loaded = PinyinDictionaryCatalog.parseIndex(json.toByteArray(), logger = logs::add)
        assertTrue(loaded.entries.isEmpty())
        assertTrue(logs.isNotEmpty())
    }

    @Test
    fun loaderRejectsBadHash() {
        val logs = mutableListOf<String>()
        val json = validIndexJson(
            entries = listOf(validEntryJson(id = "demo", sha256 = "not-a-valid-sha256"))
        )
        val loaded = PinyinDictionaryCatalog.parseIndex(json.toByteArray(), logger = logs::add)
        assertTrue(loaded.entries.isEmpty())
        assertTrue(logs.any { it.contains("SHA-256", ignoreCase = true) })
    }

    @Test
    fun loaderRejectsDuplicateId() {
        val logs = mutableListOf<String>()
        val json = validIndexJson(
            entries = listOf(validEntryJson(id = "demo"), validEntryJson(id = "demo"))
        )
        val loaded = PinyinDictionaryCatalog.parseIndex(json.toByteArray(), logger = logs::add)
        assertTrue(loaded.entries.isEmpty())
        assertTrue(logs.any { it.contains("duplicate", ignoreCase = true) })
    }

    @Test
    fun loaderRejectsNonPositiveSizeAndWrongArtifactName() {
        val sizeLogs = mutableListOf<String>()
        val badSize = validIndexJson(entries = listOf(validEntryJson(id = "demo", size = 0)))
        assertTrue(PinyinDictionaryCatalog.parseIndex(badSize.toByteArray(), logger = sizeLogs::add).entries.isEmpty())
        assertTrue(sizeLogs.any { it.contains("size", ignoreCase = true) })

        val artifactLogs = mutableListOf<String>()
        val badArtifact = validIndexJson(entries = listOf(validEntryJson(id = "demo", artifact = "other.dict")))
        assertTrue(PinyinDictionaryCatalog.parseIndex(badArtifact.toByteArray(), logger = artifactLogs::add).entries.isEmpty())
        assertTrue(artifactLogs.any { it.contains("artifact", ignoreCase = true) })
    }

    @Test
    fun loaderSkipsUnknownCategoryAndUnapprovedEntries() {
        val logs = mutableListOf<String>()
        val json = validIndexJson(
            entries = listOf(
                validEntryJson(id = "good"),
                validEntryJson(id = "mystery", category = "experimental"),
                validEntryJson(id = "unapproved-tech", technicalApproved = false),
                validEntryJson(id = "unapproved-dist", distributionApproved = false)
            )
        )
        val loaded = PinyinDictionaryCatalog.parseIndex(json.toByteArray(), logger = logs::add)
        assertEquals(listOf("good"), loaded.entries.map { it.id })
        assertTrue(logs.any { it.contains("mystery") && it.contains("category", ignoreCase = true) })
        assertTrue(logs.any { it.contains("unapproved-tech") && it.contains("approved", ignoreCase = true) })
        assertTrue(logs.any { it.contains("unapproved-dist") && it.contains("approved", ignoreCase = true) })
    }

    private fun validIndexJson(
        schema: String = PinyinDictionaryCatalog.EXPECTED_SCHEMA,
        entries: List<String> = listOf(validEntryJson(id = "demo"))
    ): String = """
        {
          "schema": "$schema",
          "release_tag": "dictionary-v1.2.0",
          "min_client_versions": {
            "android": "0.1.3",
            "windows": "0.1.0"
          },
          "dictionaries": [
            ${entries.joinToString(",\n")}
          ]
        }
    """.trimIndent()

    private fun validEntryJson(
        id: String,
        category: String = "general",
        artifact: String = "$id.dict",
        sha256: String = "a".repeat(64),
        size: Long = 1024L,
        technicalApproved: Boolean = true,
        distributionApproved: Boolean = true
    ): String = """
        {
          "id": "$id",
          "display_name": "Demo $id",
          "canonical_name": "Demo-$id",
          "display_name_zh": "示例 $id",
          "category": "$category",
          "artifact": "$artifact",
          "version": "dictionary-v1.2.0",
          "source_repository": "https://example.test/$id",
          "source_revision": "${"1".repeat(40)}",
          "source_input_sha256": "${"2".repeat(64)}",
          "sha256": "$sha256",
          "size": $size,
          "entry_count": 100,
          "license": "MIT",
          "license_url": "https://example.test/license",
          "license_file": "$id.LICENSE",
          "license_sha256": "${"3".repeat(64)}",
          "notice_file": "$id.NOTICE",
          "notice_sha256": "${"4".repeat(64)}",
          "limitations": "None",
          "attribution": "Test attribution",
          "modification_statement": "Converted for testing",
          "technical_approved": $technicalApproved,
          "distribution_approved": $distributionApproved,
          "compatibility": "libime-1.1"
        }
    """.trimIndent()
}
