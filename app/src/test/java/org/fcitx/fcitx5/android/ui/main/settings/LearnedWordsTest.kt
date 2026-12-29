// SPDX-License-Identifier: LGPL-2.1-or-later
package org.fcitx.fcitx5.android.ui.main.settings

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.async
import kotlinx.coroutines.runBlocking
import org.fcitx.fcitx5.android.core.LearnedWord
import org.fcitx.fcitx5.android.core.WordResult
import org.junit.Assert.*
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.io.File

class LearnedWordsTest {
    private val first = LearnedWord("甲乙", "jia'yi")
    private val second = LearnedWord("绿", "lv")
    private val entries = listOf(first, second, LearnedWord("甲", "jia"))

    @Test fun resultCodesMatchTheEntirePinnedHeader() {
        // Native returns the enum's integer directly. Fail closed on explicit assignments too.
        val prefix = File("../lib/fcitx5-chinese-addons/src/main/cpp/fcitx5-chinese-addons")
        val header = prefix.resolve("im/pinyin/pinyin_public.h").readText()
        val names = header.substringAfter("enum class PinyinUserWordResult {")
            .substringBefore("};").split(',').map { it.trim() }.filter { it.isNotEmpty() }
        assertEquals(WordResult.entries.dropLast(1).map { it.name }, names)
        names.forEachIndexed { code, name -> assertEquals(name, WordResult.fromNative(code).name) }
        val bridge = File("src/main/cpp/learned-words.h").readText()
        val missing = bridge.substringAfter("missingPinyin = ").substringBefore(';').toInt()
        assertEquals(WordResult.MissingAddon, WordResult.fromNative(missing))
        assertEquals(WordResult.InternalError, WordResult.fromNative(names.size))
        assertEquals(names.size + 1, WordResult.entries.map { it.message }.distinct().size)
    }

    @Test fun searchByCharactersAndPinyin() {
        assertEquals(listOf(first, entries.last()), entries.matching("甲"))
        for (query in listOf("jia'yi", "JIAYI", "jia yi")) assertEquals(listOf(first), entries.matching(query))
        for (query in listOf("lü", "LV", "LÜ")) assertEquals(listOf(second), entries.matching(query))
        assertTrue(entries.matching("zzz").isEmpty())
        assertEquals(entries, entries.matching(""))
    }

    @Test fun emptyAndLargeListsKeepTheRightRows() {
        assertTrue(emptyList<LearnedWord>().matching("").isEmpty())
        val many = List(20_000) { if (it == 19_999) second else first }
        assertEquals(20_000, many.matching("").size)
        assertSame(second, many.matching("lü").single())
    }

    @Test fun utf8ExportIncludesEveryReading() {
        val bytes = ByteArrayOutputStream()
        entries.exportTo(bytes)
        assertArrayEquals("甲乙\tjia'yi\n绿\tlv\n甲\tjia\n".toByteArray(), bytes.toByteArray())
    }

    @Test fun jniBytesPreserveSupplementaryCharacters() {
        val row = LearnedWord("𠀀".toByteArray(), "lü".toByteArray(), 1f)
        assertTrue(row.word == "𠀀" && row.reading == "lü" && row.cost == 1f)
    }

    @Test fun removalStopsAtFirstFailure() = runBlocking {
        val batch = WordRemoval()
        var calls = 0
        val result = batch.run(entries) {
            if (++calls == 1) WordResult.Ok else WordResult.HistorySaveFailed
        }
        assertEquals(WordResult.HistorySaveFailed, result)
        assertEquals(1, batch.count)
        assertEquals(2, calls)
    }

    @Test fun leavingDuringChangeFinishesOnlyCurrentWord() = runBlocking {
        val batch = WordRemoval()
        val started = CompletableDeferred<Unit>()
        val finish = CompletableDeferred<Unit>()
        var calls = 0
        val job = async {
            batch.run(entries) {
                calls++
                started.complete(Unit)
                finish.await()
                WordResult.Ok
            }
        }
        started.await()
        batch.stopped = true
        finish.complete(Unit)
        job.await()
        assertEquals(1, calls)
        assertEquals(1, batch.count)
    }

    @Test fun failureDoesNotTurnIntoSuccessOrContinue() = runBlocking {
        val batch = WordRemoval()
        val result = batch.run(entries) { throw IllegalStateException() }
        assertEquals(WordResult.InternalError, result)
        assertEquals(0, batch.count)
    }
}
