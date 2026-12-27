// SPDX-License-Identifier: LGPL-2.1-or-later
// SPDX-FileCopyrightText: 2026 Fcitx5 Fusion contributors
package org.fcitx.fcitx5.android.input

import android.view.inputmethod.InputConnection
import org.fcitx.fcitx5.android.core.FcitxEvent
import org.fcitx.fcitx5.android.core.FcitxEvent.CommitStringEvent.Data
import org.fcitx.fcitx5.android.core.panelCommit
import org.fcitx.fcitx5.android.input.cursor.CursorRange
import org.fcitx.fcitx5.android.input.cursor.CursorTracker
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.lang.reflect.Proxy

class PairedMarksTest {
    private val selection = CursorTracker()
    private val marks = PairedMarks(selection)
    private val composing = CursorRange()
    private val pair = Data("（）", 1, "", true, 10)
    private val closer = Data("）", 1, "）", false, 11)

    // Model absolute UTF-16 selection, replacement of composing text and edits.
    // Selection notifications are deliberately not delivered automatically.
    private var text = ""
    private var caret = 0
    private var end = 0
    private var reads = 0
    private var batch = 0
    private var readable = true
    private var movable = true
    private var deletable = true

    private fun move(to: Int, through: Int = to) {
        caret = to
        end = through
    }

    private val ic = Proxy.newProxyInstance(
        InputConnection::class.java.classLoader,
        arrayOf(InputConnection::class.java)
    ) { _, method, args ->
        when (method.name) {
            "getTextBeforeCursor" -> {
                reads++
                if (readable) text.take(caret).takeLast(args[0] as Int) else null
            }
            "getTextAfterCursor" -> {
                reads++
                if (readable) text.drop(end).take(args[0] as Int) else null
            }
            "setSelection" -> {
                if (movable) move(args[0] as Int, args[1] as Int)
                movable
            }
            "commitText" -> {
                val value = args[0].toString()
                val from = if (composing.isEmpty()) caret else composing.start
                val until = if (composing.isEmpty()) end else composing.end
                text = text.replaceRange(from, until, value)
                move(from + value.length)
                composing.clear()
                true
            }
            "deleteSurroundingText" -> {
                if (deletable) {
                    val start = caret - (args[0] as Int)
                    text = text.removeRange(start, end + (args[1] as Int))
                    move(start)
                }
                deletable
            }
            "beginBatchEdit" -> { batch++; true }
            "endBatchEdit" -> { batch--; true }
            else -> error(method.name)
        }
    } as InputConnection

    private fun commit(data: Data) = marks.commit(ic, data, composing)

    private fun expect(expected: String, pos: Int) {
        assertEquals(expected, text)
        assertEquals(pos, caret)
        assertEquals(pos, end)
        assertEquals(pos, selection.latest.start)
        assertEquals(pos, selection.latest.end)
        assertEquals(0, batch)
    }

    @Test
    fun nativeCommitCarriesTheQueryResultAndKeyOrder() {
        val event = FcitxEvent.create(1, arrayOf("“”", 1, "”", true), 7)
        assertEquals(Data("“”", 1, "”", true, 7), event.data)
    }

    @Test
    fun fastNestedPairsAndPassOverUsePredictedCaret() {
        assertTrue(commit(pair))
        assertTrue(commit(Data("《》", 1, "", true, 11)))
        expect("（《》）", 2)
        assertEquals(0, reads)
        assertTrue(commit(Data("》", 1, "》", false, 12)))
        assertTrue(commit(closer.copy(keySerial = 13)))
        expect("（《》）", 4)
        assertEquals(2, reads)
        assertTrue(selection.consume(1))
        assertTrue(selection.consume(4))
        expect("（《》）", 4)
        assertFalse(marks.backspace(ic, 14))
    }

    @Test
    fun nextQuotePassesOverInsteadOfOpeningAnotherPair() {
        val quote = Data("“”", 1, "”", true, 1)
        assertTrue(commit(quote))
        expect("“”", 1)
        assertTrue(commit(quote.copy(keySerial = 2)))
        expect("“”", 2)
    }

    @Test
    fun mismatchedEmptyAndUnavailableAnswersUseOrdinaryCommit() {
        assertFalse(commit(closer))
        text = "x"
        assertFalse(commit(closer))
        text = "）"
        readable = false
        assertFalse(commit(closer))
        readable = true
        movable = false
        assertFalse(commit(closer))
        expect("）", 0)
        assertEquals(4, reads)
    }

    @Test
    fun selectionNeverPassesOver() {
        text = "ab）"
        move(0, 2)
        selection.resetTo(0, 2)
        assertFalse(commit(closer))
        assertTrue(commit(Data("“”", 1, "”", true, 1)))
        expect("“”）", 1)
        assertEquals(0, reads)
    }

    @Test
    fun replacesHighlightedPreeditAndSkipsExistingCloser() {
        text = "】】"
        move(1)
        selection.resetTo(1)
        composing.update(0, 1)
        assertTrue(commit(Data("】", -1, "】", false, 3)))
        expect("】", 1)
    }

    @Test
    fun rejectedMoveAfterPreeditCommitsTheMarkOnce() {
        text = "】】"
        move(1)
        selection.resetTo(1)
        composing.update(0, 1)
        movable = false
        assertTrue(commit(Data("】", -1, "】", false, 3)))
        expect("】】", 1)
    }

    @Test
    fun panelQuoteQueriesThePairAndPassesOverOnSecondTap() {
        fun quote(serial: Int) = panelCommit("“", serial) { mark, opening ->
            assertEquals(if (opening) "“" else "“”", mark)
            "”"
        }
        assertTrue(commit(quote(1)))
        expect("“”", 1)
        assertTrue(commit(quote(2)))
        expect("“”", 2)
    }

    @Test
    fun heldDeleteRemovesOnePairAndReadsOnlyOncePerSide() {
        assertTrue(commit(pair))
        assertTrue(marks.backspace(ic, 11))
        expect("", 0)
        assertFalse(marks.backspace(ic, 12))
        assertEquals(2, reads)
    }

    @Test
    fun focusChangeOrAnotherKeyOrCommitCancelsDeletion() {
        assertTrue(commit(pair))
        marks.cancel()
        assertFalse(marks.backspace(ic, 11))
        assertTrue(commit(pair))
        assertFalse(marks.backspace(ic, 12))
        assertTrue(commit(pair))
        assertFalse(commit(Data("ordinary", -1, "", false, 10)))
        assertFalse(marks.backspace(ic, 11))
        assertEquals(0, reads)
    }

    @Test
    fun selectionChangeOrChangedMarksPreventDeletion() {
        assertTrue(commit(pair))
        selection.resetTo(0, 1)
        assertFalse(marks.backspace(ic, 11))
        assertEquals(0, reads)
        selection.resetTo(1)
        assertTrue(commit(pair))
        text = "（x））"
        assertFalse(marks.backspace(ic, 11))
        assertTrue(commit(pair))
        text = "（x（x））"
        assertFalse(marks.backspace(ic, 11))
        assertEquals(3, reads)
    }

    @Test
    fun unavailableTextOrRejectedDeleteFallsBackWithoutRetry() {
        assertTrue(commit(pair))
        readable = false
        assertFalse(marks.backspace(ic, 11))
        readable = true
        assertFalse(marks.backspace(ic, 11))
        expect("（）", 1)
        assertTrue(commit(pair))
        deletable = false
        assertFalse(marks.backspace(ic, 11))
        expect("（（））", 2)
    }

    @Test
    fun panelUsesOnlyEngineAnswersAndBypassesMultiCharacterText() {
        val open = panelCommit("（", 10) { text, opening ->
            if (opening && text == "（") "）" else ""
        }
        assertEquals(pair, open)
        assertTrue(commit(open))
        val close = panelCommit("）", 11) { text, opening -> if (opening) "" else text }
        assertTrue(commit(close))
        expect("（）", 2)
        for (raw in listOf("“”", "（）", "🙂", "abc", "")) {
            val literal = panelCommit(raw, 1) { _, _ -> error("unexpected query") }
            assertEquals(Data(raw, -1, "", false, 1), literal)
        }
    }

    @Test
    fun panelDisabledMissingOrUnmappedAndOrdinaryTypingDoNotRead() {
        for (raw in listOf("(", "（", "）", "❲")) {
            assertFalse(commit(panelCommit(raw, 4) { _, _ -> "" }))
            assertFalse(commit(panelCommit(raw, 5) { _, _ -> null }))
        }
        assertFalse(commit(Data("x", -1, "", false, 6)))
        assertFalse(marks.backspace(ic, 7))
        assertEquals(0, reads)
    }
}
