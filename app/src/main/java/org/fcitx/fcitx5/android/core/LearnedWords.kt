// SPDX-License-Identifier: LGPL-2.1-or-later
package org.fcitx.fcitx5.android.core

/** A copy of one engine entry. Deliberately omit the contents from toString(). */
class LearnedWord(val word: String, val reading: String, val cost: Float = 0f) {
    // JNI strings use modified UTF-8. Keep the engine's standard UTF-8 intact instead.
    constructor(word: ByteArray, reading: ByteArray, cost: Float) :
            this(word.decodeToString(), reading.decodeToString(), cost)
}

enum class WordResult {
    Ok, Busy, InvalidReading, InvalidWord, AlreadyExists, NotFound,
    DictionarySaveFailed, HistorySaveFailed, RollbackFailed, InternalError,
    MissingAddon;

    companion object {
        fun fromNative(code: Int): WordResult = when (code) {
            -1 -> MissingAddon
            in 0 until MissingAddon.ordinal -> entries[code]
            else -> InternalError
        }
    }
}

class LearnedWords(val result: WordResult, val words: List<LearnedWord>)

/** Called only from Fcitx.withFcitxContext. A failed list never exposes partial rows. */
internal object LearnedWordBridge {
    private external fun listWords(output: ArrayList<LearnedWord>): Int
    private external fun editWord(word: ByteArray, reading: ByteArray, replacement: ByteArray?, remove: Boolean): Int

    fun list(): LearnedWords {
        val rows = ArrayList<LearnedWord>()
        val result = WordResult.fromNative(listWords(rows))
        return LearnedWords(result, if (result == WordResult.Ok) rows else emptyList())
    }

    fun edit(entry: LearnedWord, replacement: String? = null, remove: Boolean = false) =
        WordResult.fromNative(editWord(
            entry.word.encodeToByteArray(throwOnInvalidSequence = true),
            entry.reading.encodeToByteArray(throwOnInvalidSequence = true),
            replacement?.encodeToByteArray(throwOnInvalidSequence = true), remove
        ))
}
