/*
 * SPDX-License-Identifier: LGPL-2.1-or-later
 */
package org.fcitx.fcitx5.android.ui.main.settings

import org.fcitx.fcitx5.android.utils.config.ConfigDescriptor
import org.fcitx.fcitx5.android.utils.config.ConfigDescriptor.ConfigExternal
import org.fcitx.fcitx5.android.utils.config.ConfigDescriptor.ConfigString
import org.fcitx.fcitx5.android.utils.config.ConfigDescriptor.ConfigTopLevelDef
import org.junit.Assert.assertEquals
import org.junit.Test

class PinyinSettingsEntriesTest {
    private fun entries(type: String, vararg options: ConfigDescriptor<*, *>) = buildList<Any> {
        ConfigTopLevelDef(type, options.toList(), emptyList()).forEachSettingsEntry(
            wordsAndPhrases = { add("WordsAndPhrases") },
            option = { add(it) }
        )
    }

    @Test
    fun pinyinReplacesOnlyTheThreeEditorsAtTheDictionaryPosition() {
        val limit = ConfigString("LongWordLengthLimit")
        val punctuation = ConfigExternal("Punctuation")
        val conversion = ConfigExternal("Chttrans")
        val key = ConfigString("QuickPhraseKey")
        val useV = ConfigString("VAsQuickphrase")
        val regex = ConfigString("QuickPhraseTriggerRegex")
        val fuzzy = ConfigString("Fuzzy")
        assertEquals(
            listOf(limit, "WordsAndPhrases", punctuation, conversion, key, useV, regex, fuzzy),
            entries(
                "PinyinEngineConfig", limit, ConfigExternal("DictManager"),
                ConfigExternal("CustomPhrase"), punctuation, conversion, key, useV,
                ConfigExternal("QuickPhrase"), regex, fuzzy
            )
        )
    }

    @Test
    fun quickPhraseAddonKeepsItsEditor() {
        val editor = ConfigExternal("Editor", knownType = ConfigExternal.ETy.QuickPhrase)
        assertEquals(listOf(editor), entries("QuickPhraseConfig", editor))
    }

    @Test
    fun tableKeepsItsOptions() {
        val options = listOf(
            ConfigString("QuickPhraseKey"), ConfigString("QuickPhraseText"),
            ConfigExternal("TableGlobal")
        )
        assertEquals(options, entries("TableConfig", *options.toTypedArray()))
    }
}
