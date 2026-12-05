/* SPDX-License-Identifier: LGPL-2.1-or-later */
package org.fcitx.fcitx5.android.ui.main.settings

import org.fcitx.fcitx5.android.data.pinyin.DictionaryCategory
import org.fcitx.fcitx5.android.data.pinyin.DictionaryInstallRecord
import org.fcitx.fcitx5.android.data.pinyin.PinyinDictionaryCatalog
import org.fcitx.fcitx5.android.data.pinyin.PinyinDictionaryCatalogEntry
import org.fcitx.fcitx5.android.data.pinyin.dict.BuiltinDictionary
import org.fcitx.fcitx5.android.data.pinyin.dict.CatalogPlaceholderDictionary
import org.fcitx.fcitx5.android.data.pinyin.dict.LibIMEDictionary
import org.fcitx.fcitx5.android.data.pinyin.dict.PinyinDictionary
import org.fcitx.fcitx5.android.data.pinyin.dict.StaticPinyinDictionary
import java.util.Locale

/** Ephemeral facts for rendering, never an installation or persistence authority. */
internal object DictionaryPresentation {
    enum class Section { Core, Builtin, CatalogGeneral, CatalogProperNoun, Imported }
    enum class Acquisition { None, Download }
    enum class Tap { None, Detail, Select }

    data class Row(
        val dictionary: PinyinDictionary,
        val section: Section,
        val name: String,
        val canonicalName: String? = null,
        val catalog: PinyinDictionaryCatalogEntry? = null,
        val enabled: Boolean? = null,
        val required: Boolean = false,
        val installed: Boolean = true,
        val size: Long? = null,
        val entryCount: Long? = null,
        val manageable: Boolean = false,
        val removable: Boolean = false,
        val acquisition: Acquisition = Acquisition.None,
        /** Phase 5D: the catalog carries different bytes than the recorded install. */
        val updateAvailable: Boolean = false,
        /** Catalog version recorded at install time, when identity exists. */
        val installedVersion: String? = null,
    ) {
        fun tap(multiselect: Boolean): Tap = when {
            multiselect -> if (removable) Tap.Select else Tap.None
            manageable -> Tap.Detail
            else -> Tap.None
        }
    }

    /** Read-only descriptor for the built-in English vocabulary used by
     *  Chinese-English mixed input. It is deliberately NOT a [Row]: the
     *  vocabulary is not a PinyinDictionary, is always enabled, and exposes no
     *  enable/disable, download, update or delete action. All display strings
     *  are localized by the caller; only [entryCount] is derived from the
     *  shipped resource. */
    data class EnglishVocabulary(
        val name: String,
        val canonicalName: String,
        val status: String,
        val rowSummary: String,
        val entryCount: Long?,
        val purpose: String,
        val provenance: String,
    )

    fun generalDictionaryNames(
        entries: List<PinyinDictionaryCatalogEntry> = PinyinDictionaryCatalog.entries,
        locale: Locale = Locale.getDefault()
    ): String {
        val names = entries
            .filter { it.category == DictionaryCategory.General }
            .map { it.localizedDisplayName(locale) }
        if (names.isEmpty()) return ""
        if (locale.language.equals("zh", ignoreCase = true)) {
            return names.joinToString("、")
        }
        return when (names.size) {
            1 -> names[0]
            else -> "${names.dropLast(1).joinToString(", ")} or ${names.last()}"
        }
    }

    fun rows(
        entries: List<PinyinDictionary>,
        extBEnabled: Boolean,
        records: Map<String, DictionaryInstallRecord> = emptyMap(),
        mismatchedIds: Set<String> = emptySet(),
        locale: Locale = Locale.getDefault()
    ): List<Row> =
        entries.map { row(it, extBEnabled, records, mismatchedIds, locale) }.sortedWith(
            compareBy<Row> { it.section.ordinal }.thenBy {
                it.catalog?.let { catalog -> PinyinDictionaryCatalog.entries.indexOf(catalog) } ?: 0
            }
        )

    fun row(
        dictionary: PinyinDictionary,
        extBEnabled: Boolean,
        records: Map<String, DictionaryInstallRecord> = emptyMap(),
        mismatchedIds: Set<String> = emptySet(),
        locale: Locale = Locale.getDefault()
    ): Row {
        if (dictionary is StaticPinyinDictionary) {
            val base = dictionary.kind == StaticPinyinDictionary.Kind.Base
            return Row(dictionary, Section.Core, dictionary.label,
                dictionary.canonicalName, enabled = if (base) null else extBEnabled,
                required = base)
        }
        if (dictionary is BuiltinDictionary) {
            return Row(dictionary, Section.Builtin, dictionary.name)
        }
        val catalog = when (dictionary) {
            is CatalogPlaceholderDictionary -> PinyinDictionaryCatalog.find(dictionary.entryId)
            is LibIMEDictionary -> PinyinDictionaryCatalog.find(dictionary.name)
            else -> null
        }
        val installed = dictionary !is CatalogPlaceholderDictionary
        val libime = dictionary as? LibIMEDictionary
        val record = catalog?.let { records[it.id] }
        val section = when (catalog?.category) {
            DictionaryCategory.General -> Section.CatalogGeneral
            DictionaryCategory.ProperNoun -> Section.CatalogProperNoun
            null -> Section.Imported
        }
        val updateAvailable = installed && catalog != null && (
            (record != null && record.sha256 != catalog.sha256) ||
                (record == null && catalog.id in mismatchedIds)
            )
        return Row(
            dictionary, section,
            catalog?.localizedDisplayName(locale) ?: dictionary.name, catalog?.canonicalName,
            catalog, libime?.isEnabled, installed = installed,
            size = if (installed) dictionary.file.length() else catalog?.size,
            entryCount = catalog?.entryCount,
            manageable = catalog != null || libime != null,
            removable = libime != null,
            acquisition = if (installed || catalog == null) Acquisition.None else Acquisition.Download,
            updateAvailable = updateAvailable,
            installedVersion = record?.version,
        )
    }
}
