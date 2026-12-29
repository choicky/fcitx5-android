/*
 * SPDX-License-Identifier: LGPL-2.1-or-later
 */
package org.fcitx.fcitx5.android.ui.main.settings

import android.os.Bundle
import org.fcitx.fcitx5.android.R
import org.fcitx.fcitx5.android.ui.common.PaddingPreferenceFragment
import org.fcitx.fcitx5.android.utils.addCategory
import org.fcitx.fcitx5.android.utils.addPreference
import org.fcitx.fcitx5.android.utils.navigateWithAnim

class WordsAndPhrasesFragment : PaddingPreferenceFragment() {
    override fun onCreatePreferences(savedInstanceState: Bundle?, rootKey: String?) {
        preferenceScreen = preferenceManager.createPreferenceScreen(requireContext()).apply {
            addCategory(R.string.my_words) {
                addPreference(R.string.learned_words, R.string.learned_words_summary) {
                    navigateWithAnim(SettingsRoute.LearnedWords)
                }
            }
            addCategory(R.string.dictionaries) {
                addPreference(R.string.manage_dictionaries, R.string.manage_dictionaries_summary) {
                    navigateWithAnim(SettingsRoute.PinyinDict())
                }
            }
            addCategory(R.string.phrases) {
                addPreference(R.string.custom_phrases, R.string.custom_phrases_summary) {
                    navigateWithAnim(SettingsRoute.PinyinCustomPhrase)
                }
                addPreference(R.string.quick_phrases_title, R.string.quick_phrases_summary) {
                    navigateWithAnim(SettingsRoute.QuickPhraseList)
                }
            }
        }
    }
}
