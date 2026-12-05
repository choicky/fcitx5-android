/*
 * SPDX-License-Identifier: LGPL-2.1-or-later
 */
package org.fcitx.fcitx5.android.data.pinyin

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.boolean
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.File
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
        assertEquals(PinyinDictionaryCatalog.INDEX_SHA256, PinyinDictionaryCatalog.sha256Hex(bytes))
        val parsed = PinyinDictionaryCatalog.parseIndex(bytes, PinyinDictionaryCatalog.INDEX_SHA256)
        assertTrue(parsed.toString(), parsed is DictionaryCatalogReadResult.Valid)
        val catalog = (parsed as DictionaryCatalogReadResult.Valid).catalog
        assertEquals(catalog.entries, PinyinDictionaryCatalog.entries)
        assertEquals(DictionaryCategory.entries.toSet(), catalog.categories.keys)

        assertEquals("choicky/fusion-dictionaries", PinyinDictionaryCatalog.RELEASE_REPOSITORY)
        assertEquals("dictionary-v2.0.0", PinyinDictionaryCatalog.RELEASE_TAG)
        assertEquals("0.1.3.18", PinyinDictionaryCatalog.minBaseVersion)
        assertFalse(PinyinDictionaryCatalog.baseCompatible("0.1.3-fusion.17"))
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
                "https://github.com/choicky/fusion-dictionaries/releases/download/dictionary-v2.0.0/${entry.id}.dict",
                entry.url
            )
            assertTrue(hex64.matches(entry.sha256))
            assertTrue(hex64.matches(entry.noticeSha256))
            assertEquals(40, entry.sourceRevision.length)
            assertTrue(hex64.matches(entry.sourceInputSha256))
            assertTrue(entry.size > 0)
            assertTrue(entry.entryCount > 0)
            assertTrue(entry.license.isNotBlank())
            assertTrue(entry.licenseUrl.startsWith("https://"))
            assertTrue(entry.sourceRepository.startsWith("https://"))
            assertTrue(entry.englishDisclosure.attribution.isNotBlank())
            assertTrue(entry.englishDisclosure.modificationStatement.isNotBlank())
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
        assertTrue(zhwiki.englishDisclosure.modificationStatement.contains("normalized"))
    }

    @Test
    fun iceIsNormalCatalogDownloadWithPublishedMetadata() {
        val ice = PinyinDictionaryCatalog.find("rime-ice")!!
        assertEquals("雾凇", ice.localizedDisplayName(Locale.SIMPLIFIED_CHINESE))
        assertEquals("Rime Ice", ice.localizedDisplayName(Locale.ENGLISH))
        assertEquals("Rime-Ice", ice.canonicalName)
        assertEquals(DictionaryCategory.General, ice.category)
        assertEquals(
            "https://github.com/choicky/fusion-dictionaries/releases/download/dictionary-v2.0.0/rime-ice.dict",
            ice.url
        )
        assertEquals(
            "c06ec1aea2dc3debd47a0dc3928670dce6217e9fad4dbcc80bdedc56a8492f09",
            ice.sha256
        )
        assertEquals(33_798_182L, ice.size)
        assertEquals(1_885_206L, ice.entryCount)
    }

    // Copied from dictionary-v2.0.0. Cross-repository equality is checked by hand at each follow.
    private val fixtureBytes: ByteArray by lazy {
        requireNotNull(javaClass.getResourceAsStream("/conformance-fixtures.json")).use { it.readBytes() }
    }
    private val fixtures: JsonObject by lazy {
        Json.parseToJsonElement(fixtureBytes.decodeToString()).jsonObject
    }

    @Test
    fun fixtureResourceMatchesPublishedSha256() {
        assertEquals(
            "adc4d1cf7322c5704d369a109a974174813e6859b8836f5879ab4047c350238e",
            PinyinDictionaryCatalog.sha256Hex(fixtureBytes)
        )
    }

    @Test
    fun sharedCatalogCasesMatchBothStagesAndVisibleOrder() {
        val cases = fixtures.getValue("catalog_cases").jsonArray
        assertEquals(62, cases.size)
        for (case in cases) {
            val fixture = case.jsonObject
            val caseId = fixture.text("id")
            val expect = fixture.getValue("expect").jsonObject
            val result = PinyinDictionaryCatalog.parseIndex(
                fixture.getValue("index").toString().encodeToByteArray()
            )
            val structure = result !is DictionaryCatalogReadResult.StructureError
            val semantics = when (result) {
                is DictionaryCatalogReadResult.StructureError -> null
                is DictionaryCatalogReadResult.SemanticError -> false
                is DictionaryCatalogReadResult.Valid -> true
            }
            val visibleIds = (result as? DictionaryCatalogReadResult.Valid)?.catalog?.entries?.map { it.id }
            assertEquals("$caseId structure ($result)", expect.getValue("structure").jsonPrimitive.boolean, structure)
            val expectedSemantics = expect.getValue("semantics").takeUnless { it == JsonNull }
                ?.jsonPrimitive?.boolean
            assertEquals("$caseId semantics ($result)", expectedSemantics, semantics)
            val expectedIds = expect.getValue("visible_ids").takeUnless { it == JsonNull }
                ?.jsonArray?.map { it.jsonPrimitive.content }
            assertEquals("$caseId visible IDs", expectedIds, visibleIds)
            if (caseId == "mismatch-artifact") {
                val failure = result as DictionaryCatalogReadResult.SemanticError
                assertTrue("$caseId: ${failure.reason}", failure.reason.contains(".artifact:"))
            }
        }
    }

    @Test
    fun sharedVersionCasesUseDownloadComparison() {
        val cases = fixtures.getValue("client_version_cases").jsonArray
        assertEquals(8, cases.size)
        for (case in cases) {
            val fixture = case.jsonObject
            // The Windows fixture inputs are three-component numeric versions,
            // also supported by this download comparison.
            assertEquals(
                fixture.text("id"),
                fixture.getValue("accept").jsonPrimitive.boolean,
                PinyinDictionaryCatalog.baseCompatible(fixture.text("client_version"), fixture.text("minimum"))
            )
        }
    }

    @Test
    fun sharedIndexHashCasesUseOriginalUtf8Bytes() {
        val pin = fixtures.getValue("index_hash").jsonObject
        val bytes = pin.text("index_json").encodeToByteArray()
        val cases = pin.getValue("cases").jsonArray
        assertEquals(2, cases.size)
        for (case in cases) {
            val fixture = case.jsonObject
            val caseId = fixture.text("id")
            val result = PinyinDictionaryCatalog.parseIndex(bytes, fixture.text("sha256"))
            assertEquals(
                "$caseId ($result)",
                fixture.getValue("accept").jsonPrimitive.boolean,
                result is DictionaryCatalogReadResult.Valid
            )
            if (result is DictionaryCatalogReadResult.StructureError) {
                assertTrue(caseId, result.reason.contains("SHA-256 mismatch"))
            }
        }
    }

    @Test
    fun downloadGateNormalizesGitDescribeAndRejectsInvalidVersions() {
        val cases = mapOf(
            "v0.1.3-fusion.18-0-g0123abcd" to true,
            "v0.1.3-fusion.17-0-g475ab88e" to false,
            "v0.1.3-fusion.17-5-gdeadbee" to false,
            "v0.1.3-fusion.18-2-g0123abcd-dirty" to true,
            "v0.1.3-fusion.17-5-gdeadbee-dirty" to false,
            "475ab88e" to false,
            "12345678" to false,
            "v0.1.3-fusion.2147483648-0-g0123abcd" to false,
            "2147483648.1.3" to false,
            "0.1-fusion.18" to false,
            "v0.1.3-fusion.18-0-gzzzz" to false,
        )
        for ((version, expected) in cases) {
            assertEquals(version, expected, PinyinDictionaryCatalog.baseCompatible(version))
        }
        assertFalse(PinyinDictionaryCatalog.baseCompatible("0.1.4", "0.1.3.2147483648"))
    }

    @Test
    fun invalidBundledPinLeavesAnEmptyCatalogAndClosedDownloadGate() {
        PinyinDictionaryCatalog.indexBytesProvider = { "{}".encodeToByteArray() }
        assertTrue(PinyinDictionaryCatalog.categories.isEmpty())
        assertTrue(PinyinDictionaryCatalog.entries.isEmpty())
        assertFalse(PinyinDictionaryCatalog.baseCompatible("v0.1.3-fusion.18-0-g0123abcd"))
    }

    @Test
    fun unapprovedEntryStillFailsEitherValidationStage() {
        val cases = fixtures.getValue("catalog_cases").jsonArray.map { it.jsonObject }
        val index = cases.first { it.text("id") == "filtered-distribution-approved" }
            .getValue("index").jsonObject
        val entry = index.getValue("dictionaries").jsonArray.single().jsonObject
        for ((field, value) in mapOf("size" to JsonPrimitive(0), "artifact" to JsonPrimitive("other.dict"))) {
            val changed = JsonObject(entry + (field to value))
            val candidate = JsonObject(index + ("dictionaries" to JsonArray(listOf(changed))))
            val result = PinyinDictionaryCatalog.parseIndex(candidate.toString().encodeToByteArray())
            if (field == "size") {
                assertTrue(result.toString(), result is DictionaryCatalogReadResult.StructureError)
            } else {
                assertTrue(result.toString(), result is DictionaryCatalogReadResult.SemanticError)
            }
        }
    }

    private fun JsonObject.text(key: String): String = getValue(key).jsonPrimitive.content
}
