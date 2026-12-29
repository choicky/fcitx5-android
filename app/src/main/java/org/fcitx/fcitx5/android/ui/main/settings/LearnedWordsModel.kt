// SPDX-License-Identifier: LGPL-2.1-or-later
package org.fcitx.fcitx5.android.ui.main.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import org.fcitx.fcitx5.android.core.LearnedWord
import org.fcitx.fcitx5.android.core.WordResult
import org.fcitx.fcitx5.android.daemon.FcitxConnection

/** Fragment-scoped only. A rotation retains the open editor, never a saved-state bundle. */
internal class WordDraft(val original: LearnedWord?) {
    var word = original?.word.orEmpty()
    var reading = original?.reading.orEmpty()
    var error: WordResult? = null
}

// Each completed operation has its own identity even when a fast failure skips the busy frame.
internal class WordUpdate(val writing: Boolean, var result: WordResult? = null)

internal class LearnedWordsModel : ViewModel() {
    var draft: WordDraft? = null
    var removal: WordRemoval? = null
        private set
    val updates = MutableStateFlow(WordUpdate(false))
    val writing get() = updates.value.writing

    fun save(connection: FcitxConnection, edit: WordDraft) {
        if (writing) return
        val word = edit.word
        val reading = edit.reading
        removal = null
        updates.value = WordUpdate(true)
        viewModelScope.launch {
            val outcome = wordOperation(WordResult.InternalError) {
                connection.runOnReady {
                    if (edit.original == null) addLearnedWord(LearnedWord(word, reading))
                    else changeLearnedWord(edit.original, reading)
                }
            }
            if (outcome == WordResult.Ok) draft = null else edit.error = outcome
            updates.value = WordUpdate(false, outcome)
        }
    }

    fun remove(connection: FcitxConnection, entries: Collection<LearnedWord>) {
        if (writing) return
        val batch = WordRemoval()
        removal = batch
        updates.value = WordUpdate(true)
        viewModelScope.launch {
            val outcome = batch.run(entries) { entry ->
                connection.runOnReady { removeLearnedWord(entry) }
            }
            updates.value = WordUpdate(false, outcome)
        }
    }
}
