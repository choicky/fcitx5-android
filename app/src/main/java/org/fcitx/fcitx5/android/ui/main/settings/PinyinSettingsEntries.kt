/*
 * SPDX-License-Identifier: LGPL-2.1-or-later
 */
package org.fcitx.fcitx5.android.ui.main.settings

import org.fcitx.fcitx5.android.utils.config.ConfigDescriptor
import org.fcitx.fcitx5.android.utils.config.ConfigDescriptor.ConfigExternal
import org.fcitx.fcitx5.android.utils.config.ConfigDescriptor.ConfigTopLevelDef

// Pinyin and Shuangpin share this engine type. Other screens also have phrase editors.
internal fun ConfigTopLevelDef.forEachSettingsEntry(
    wordsAndPhrases: () -> Unit,
    option: (ConfigDescriptor<*, *>) -> Unit
) {
    for (entry in values) {
        if (name == "PinyinEngineConfig" && entry is ConfigExternal) {
            when (entry.name) {
                "DictManager" -> {
                    wordsAndPhrases()
                    continue
                }
                "CustomPhrase", "QuickPhrase" -> continue
            }
        }
        option(entry)
    }
}
