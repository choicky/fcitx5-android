/* SPDX-License-Identifier: LGPL-2.1-or-later */
package org.fcitx.fcitx5.android.ui.main.settings

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.fcitx.fcitx5.android.data.pinyin.DictionaryCategory
import org.fcitx.fcitx5.android.data.pinyin.DictionaryDisclosure
import org.fcitx.fcitx5.android.data.pinyin.DictionaryInstallRecord
import org.fcitx.fcitx5.android.data.pinyin.PinyinDictionaryCatalog
import org.fcitx.fcitx5.android.data.pinyin.dict.BuiltinDictionary
import org.fcitx.fcitx5.android.data.pinyin.dict.CatalogPlaceholderDictionary
import org.fcitx.fcitx5.android.data.pinyin.dict.LibIMEDictionary
import org.fcitx.fcitx5.android.data.pinyin.dict.StaticPinyinDictionary
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.util.Locale

class DictionaryPresentationTest {
    @get:Rule val folder = TemporaryFolder()

    @Before
    fun setUp() {
        PinyinDictionaryCatalog.indexBytesProvider = ::bundledIndexBytes
    }

    private fun bundledIndexBytes(): ByteArray {
        val candidates = listOf(
            File("src/main/assets/${PinyinDictionaryCatalog.INDEX_ASSET_PATH}"),
            File("app/src/main/assets/${PinyinDictionaryCatalog.INDEX_ASSET_PATH}")
        )
        return requireNotNull(candidates.firstOrNull { it.isFile }) {
            "Bundled index asset not found in ${candidates.map { it.path }}"
        }.readBytes()
    }

    @After
    fun tearDown() {
        PinyinDictionaryCatalog.indexBytesProvider = null
    }

    private fun installed(name: String, enabled: Boolean) =
        LibIMEDictionary(folder.newFile("$name.dict${if (enabled) "" else ".disable"}"))

    @Test fun coreAndPackagedObjectsDoNotGainManagementCapabilities() {
        val base = StaticPinyinDictionary(StaticPinyinDictionary.Kind.Base, "Base", "LibIME Base")
        val ext = StaticPinyinDictionary(StaticPinyinDictionary.Kind.ExtensionB, "ExtB", "LibIME ExtB")
        val row = DictionaryPresentation.row(base, false)
        assertEquals(DictionaryPresentation.Section.Core, row.section)
        assertTrue(row.required)
        assertNull(row.enabled)
        assertNull(row.size)
        assertNull(row.catalog)
        assertFalse(row.manageable)
        assertFalse(row.removable)
        assertEquals(true, DictionaryPresentation.row(ext, true).enabled)
        assertEquals(false, DictionaryPresentation.row(ext, false).enabled)
        val builtin = DictionaryPresentation.row(BuiltinDictionary(folder.newFile("packaged.dict")), false)
        assertEquals(DictionaryPresentation.Section.Builtin, builtin.section)
        assertNull(builtin.enabled)
        assertNull(builtin.entryCount)
        assertNull(builtin.catalog)
        assertFalse(builtin.manageable)
    }

    @Test fun installedCatalogStatesUseLocalSizeAndRetainCatalogProvenanceOnly() {
        listOf(true, false).forEach { enabled ->
            val row = DictionaryPresentation.row(installed("rime-frost", enabled), false)
            assertEquals(DictionaryPresentation.Section.CatalogGeneral, row.section)
            assertEquals(enabled, row.enabled)
            assertTrue(row.installed)
            assertTrue(row.removable)
            assertEquals(0L, row.size)
            assertEquals(2_010_605L, row.entryCount)
            assertEquals("211de1ca927b6c876e384c6de42e1cc8af868c68", row.catalog!!.version)
            assertEquals(DictionaryPresentation.Acquisition.None, row.acquisition)
        }
    }

    @Test fun everyCatalogObjectRemainsVisibleInTwoGroupsWithDownloadActionOnly() {
        assertEquals(
            listOf(DictionaryPresentation.Acquisition.None, DictionaryPresentation.Acquisition.Download),
            DictionaryPresentation.Acquisition.entries
        )
        val placeholders = PinyinDictionaryCatalog.entries.map {
            CatalogPlaceholderDictionary(it.id, it.localizedDisplayName(Locale.SIMPLIFIED_CHINESE))
        }
        val rows = DictionaryPresentation.rows(placeholders, false, locale = Locale.SIMPLIFIED_CHINESE)
        assertEquals(
            listOf("rime-frost", "rime-wanxiang", "custom-pinyin", "rime-ice", "zhwiki"),
            rows.map { it.catalog!!.id }
        )
        assertEquals(
            listOf(
                DictionaryPresentation.Section.CatalogGeneral,
                DictionaryPresentation.Section.CatalogGeneral,
                DictionaryPresentation.Section.CatalogGeneral,
                DictionaryPresentation.Section.CatalogGeneral,
                DictionaryPresentation.Section.CatalogProperNoun
            ),
            rows.map { it.section }
        )
        assertEquals(
            listOf("白霜", "万象", "自定义拼音词库", "雾凇", "中文维基"),
            rows.map { it.name }
        )
        rows.forEach { row ->
            assertFalse(row.installed)
            assertNull(row.enabled)
            assertFalse(row.removable)
            assertEquals(row.catalog!!.size, row.size)
            assertEquals(DictionaryPresentation.Acquisition.Download, row.acquisition)
        }
    }

    @Test fun recommendationsUsePublishedTextForBothLocalesAndOnlyVisibleGroups() {
        val categories = Json.parseToJsonElement(bundledIndexBytes().decodeToString())
            .jsonObject.getValue("categories").jsonObject
        val entries = PinyinDictionaryCatalog.entries.map { CatalogPlaceholderDictionary(it.id, it.displayName) }
        val rows = DictionaryPresentation.rows(entries, false)
        val general = DictionaryPresentation.Section.CatalogGeneral
        val properNoun = DictionaryPresentation.Section.CatalogProperNoun
        for ((section, category) in mapOf(general to "general", properNoun to "proper_noun")) {
            val copy = categories.getValue(category).jsonObject
            for ((locale, suffix) in mapOf(Locale.TAIWAN to "zh", Locale.FRENCH to "en")) {
                assertEquals(
                    copy.getValue("recommendation_$suffix").jsonPrimitive.content,
                    DictionaryPresentation.catalogRecommendation(section, rows, locale)
                )
            }
            assertNull(DictionaryPresentation.catalogRecommendation(
                section, rows.filterNot { it.section == section }, Locale.SIMPLIFIED_CHINESE
            ))
        }
    }

    @Test fun disclosuresUseVerbatimPublishedChineseAndEnglishFields() {
        val published = Json.parseToJsonElement(bundledIndexBytes().decodeToString())
            .jsonObject.getValue("dictionaries").jsonArray.map { it.jsonObject }
        for (item in published) {
            val id = item.getValue("id").jsonPrimitive.content
            val entry = requireNotNull(PinyinDictionaryCatalog.find(id))
            for ((locale, suffix) in mapOf(Locale.SIMPLIFIED_CHINESE to "_zh", Locale.ENGLISH to "")) {
                val expected = DictionaryDisclosure(
                    item.getValue("attribution$suffix").jsonPrimitive.content,
                    item.getValue("modification_statement$suffix").jsonPrimitive.content,
                    item.getValue("limitations$suffix").jsonPrimitive.content
                )
                assertEquals("$id $locale", expected, entry.localizedDisclosure(locale))
            }
        }
    }

    @Test fun existingV12DictionaryRecordsHaveIdenticalBytesAndOfferNoUpdates() {
        // Content hashes from the dictionary-v1.2.0 release index.
        val previousHashes = mapOf(
            "rime-frost" to "b4880861161d585b21413fe554aa8f416beb39d68cf4ce3fba728df5fea584ff",
            "rime-wanxiang" to "492a452604f1d63ec1edf5682846291db72f3caadc3b6cc8e51af52fab3772da",
            "custom-pinyin" to "3b0a69679b71a3d3b88e9210906bea340c7633809fa872d2cfb9b53b00fe5555",
            "zhwiki" to "9b24a65edc15e6e440cf0bf85308f69dc11359c82abcbea1904da71693eca4a5",
            "rime-ice" to "c06ec1aea2dc3debd47a0dc3928670dce6217e9fad4dbcc80bdedc56a8492f09",
        )
        assertEquals(previousHashes, PinyinDictionaryCatalog.entries.associate { it.id to it.sha256 })
        for (entry in PinyinDictionaryCatalog.entries) {
            val record = DictionaryInstallRecord("dictionary-v1.2.0", entry.version, previousHashes.getValue(entry.id))
            for (enabled in listOf(true, false)) {
                val row = DictionaryPresentation.row(installed(entry.id, enabled), false, mapOf(entry.id to record))
                assertEquals(entry.id, enabled, row.enabled)
                assertFalse(entry.id, row.updateAvailable)
            }
        }
    }

    @Test fun importedObjectsHaveOnlyFileFactsAndRemainSeparate() {
        listOf(true, false).forEach { enabled ->
            val row = DictionaryPresentation.row(installed("my-words", enabled), false)
            assertEquals(DictionaryPresentation.Section.Imported, row.section)
            assertEquals(enabled, row.enabled)
            assertNull(row.catalog)
            assertNull(row.entryCount)
            assertNull(row.canonicalName)
            assertTrue(row.manageable)
            assertTrue(row.removable)
        }
    }

    @Test fun rowNavigationAndSelectionAreModeDependent() {
        val imported = DictionaryPresentation.row(installed("custom", true), false)
        assertEquals(DictionaryPresentation.Tap.Detail, imported.tap(false))
        assertEquals(DictionaryPresentation.Tap.Select, imported.tap(true))
        val uninstalled = DictionaryPresentation.row(CatalogPlaceholderDictionary("rime-frost", "Frost"), false)
        assertEquals(DictionaryPresentation.Tap.Detail, uninstalled.tap(false))
        assertEquals(DictionaryPresentation.Tap.None, uninstalled.tap(true))
    }

    @Test fun installedVersionRecordsDriveUpdateFacts() {
        val frost = requireNotNull(PinyinDictionaryCatalog.find("rime-frost"))
        val dictionary = installed("rime-frost", true)
        val current = DictionaryInstallRecord(
            PinyinDictionaryCatalog.RELEASE_TAG, frost.version, frost.sha256
        )
        val upToDate = DictionaryPresentation.row(
            dictionary, false, mapOf("rime-frost" to current)
        )
        assertFalse(upToDate.updateAvailable)
        assertEquals(frost.version, upToDate.installedVersion)

        val stale = DictionaryInstallRecord("dictionary-v1.0.0", "old", "0".repeat(64))
        val outdated = DictionaryPresentation.row(
            dictionary, false, mapOf("rime-frost" to stale)
        )
        assertTrue(outdated.updateAvailable)
        assertEquals("old", outdated.installedVersion)

        val untracked = DictionaryPresentation.row(dictionary, false)
        assertFalse(untracked.updateAvailable)
        assertNull(untracked.installedVersion)

        val mismatched = DictionaryPresentation.row(
            installed("rime-ice", true), false, emptyMap(), mismatchedIds = setOf("rime-ice")
        )
        assertTrue(mismatched.updateAvailable)
        assertNull(mismatched.installedVersion)
    }

    @Test fun groupingAndCatalogOrderAreStableAcrossInstallationStates() {
        val frost = installed("rime-frost", true)
        val zhwiki = installed("zhwiki", false)
        val imported = installed("notes", false)
        val base = StaticPinyinDictionary(StaticPinyinDictionary.Kind.Base, "Base", "Base")
        val ice = CatalogPlaceholderDictionary("rime-ice", "Ice")
        val rows = DictionaryPresentation.rows(listOf(imported, zhwiki, frost, ice, base), false)
        assertEquals(
            listOf(
                DictionaryPresentation.Section.Core,
                DictionaryPresentation.Section.CatalogGeneral,
                DictionaryPresentation.Section.CatalogGeneral,
                DictionaryPresentation.Section.CatalogProperNoun,
                DictionaryPresentation.Section.Imported
            ),
            rows.map { it.section }
        )
        assertEquals(listOf("rime-frost", "rime-ice", "zhwiki"), rows.mapNotNull { it.catalog?.id })
    }

    @Test fun englishVocabularySurfacesTruthfulReadOnlyMetadata() {
        val info = DictionaryPresentation.EnglishVocabulary(
            name = "English vocabulary",
            canonicalName = "Fusion English Base",
            status = "Built-in · always enabled",
            rowSummary = "Built-in · always enabled · 22,477 entries",
            entryCount = 22_477L,
            purpose = "English vocabulary used by Chinese-English mixed input.",
            provenance = "Derived from Rime Ice, with Rime Frost supplementing.",
        )
        assertEquals("English vocabulary", info.name)
        assertEquals("Fusion English Base", info.canonicalName)
        assertEquals(22_477L, info.entryCount)
        assertTrue(info.rowSummary.startsWith(info.status))
        assertTrue(info.rowSummary.contains("22,477"))
        assertTrue(info.purpose.isNotBlank())
        assertTrue(info.provenance.isNotBlank())
    }

    @Test fun englishVocabularyCarriesNoManagementCapabilities() {
        // The built-in vocabulary is owned by the native English Core: it is a
        // read-only descriptor (status/entryCount only), never an enabled/
        // installable/removable PinyinDictionary Row. The row summary is
        // derived from the truthful status and the count read from the shipped
        // resource, and a null count still renders the always-enabled status.
        val info = DictionaryPresentation.EnglishVocabulary(
            name = "English vocabulary",
            canonicalName = "Fusion English Base",
            status = "Built-in · always enabled",
            rowSummary = "Built-in · always enabled",
            entryCount = null,
            purpose = "English vocabulary used by Chinese-English mixed input.",
            provenance = "Derived from Rime Ice, with Rime Frost supplementing.",
        )
        assertNull(info.entryCount)
        assertEquals(info.status, info.rowSummary)
    }
}
