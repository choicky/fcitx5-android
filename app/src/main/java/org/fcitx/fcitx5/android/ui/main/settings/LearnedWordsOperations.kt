// SPDX-License-Identifier: LGPL-2.1-or-later
package org.fcitx.fcitx5.android.ui.main.settings

import kotlinx.coroutines.CancellationException
import org.fcitx.fcitx5.android.core.LearnedWord
import org.fcitx.fcitx5.android.core.LearnedWords
import org.fcitx.fcitx5.android.core.WordResult
import org.fcitx.fcitx5.android.daemon.FcitxConnection
import java.io.OutputStream

private fun String.searchKey() = lowercase().replace('ü', 'v').replace("'", "").replace(" ", "")

internal fun List<LearnedWord>.matching(query: String): List<LearnedWord> {
    val text = query.trim()
    val key = text.searchKey()
    if (text.isEmpty()) return this
    return filter { it.word.contains(text) || key.isNotEmpty() && it.reading.searchKey().contains(key) }
}

internal fun List<LearnedWord>.exportTo(output: OutputStream) {
    output.bufferedWriter(Charsets.UTF_8).use { writer ->
        for (entry in this) {
            writer.append(entry.word).append('\t').append(entry.reading).append('\n')
        }
    }
}

// Transport failures must not expose exception messages or masquerade as successful edits.
internal suspend fun <T> wordOperation(failure: T, action: suspend () -> T): T =
    try {
        action()
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        failure
    }

internal suspend fun FcitxConnection.readWords() =
    wordOperation(LearnedWords(WordResult.InternalError, emptyList())) {
        runOnReady { listLearnedWords() }
    }

/** Main-thread coordinator. Leaving the page lets only the current engine call finish. */
internal class WordRemoval {
    var stopped = false
    var count = 0
        private set

    suspend fun run(entries: Collection<LearnedWord>, remove: suspend (LearnedWord) -> WordResult): WordResult {
        for (entry in entries) {
            if (stopped) break
            val result = wordOperation(WordResult.InternalError) { remove(entry) }
            if (result != WordResult.Ok) return result
            count++
        }
        return WordResult.Ok
    }
}
