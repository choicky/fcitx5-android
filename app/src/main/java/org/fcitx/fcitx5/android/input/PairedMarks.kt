// SPDX-License-Identifier: LGPL-2.1-or-later
// SPDX-FileCopyrightText: 2026 Fcitx5 Fusion contributors
package org.fcitx.fcitx5.android.input

import android.view.inputmethod.InputConnection
import org.fcitx.fcitx5.android.core.FcitxEvent.CommitStringEvent.Data
import org.fcitx.fcitx5.android.input.cursor.CursorRange
import org.fcitx.fcitx5.android.input.cursor.CursorTracker

/** Editor decisions for marks identified by the shared engine. Main thread only. */
internal class PairedMarks(private val selection: CursorTracker) {
    private data class Insertion(val text: String, val caret: Int, val serial: Int)

    private var pending: Insertion? = null

    fun cancel() {
        pending = null
    }

    // A remote editor can refuse surrounding text, including in a password field.
    private fun matches(read: () -> CharSequence?, mark: String): Boolean = try {
        read()?.toString()?.startsWith(mark) == true
    } catch (_: RuntimeException) {
        false
    }

    /** True if the mark was handled. False asks the service to commit as usual. */
    fun commit(ic: InputConnection, data: Data, composing: CursorRange): Boolean {
        cancel()
        if (!data.paired && data.passOver.isEmpty()) return false
        val range = selection.latest
        val start = if (composing.isEmpty()) range.start else composing.start
        if (start < 0) return false
        val mark = data.passOver
        if (mark.isNotEmpty() && range.isEmpty() &&
            (composing.isEmpty() || range.start == composing.end) &&
            matches({ ic.getTextAfterCursor(mark.length, 0) }, mark)
        ) {
            val target = start + mark.length
            if (composing.isEmpty()) {
                if (ic.setSelection(target, target)) {
                    selection.predict(target)
                    return true
                }
            } else {
                // A highlighted punctuation candidate may itself be the preedit.
                // Replace that preview, leaving the existing closer in the editor.
                ic.beginBatchEdit()
                try {
                    if (ic.commitText("", 1)) {
                        if (ic.setSelection(target, target)) {
                            selection.predict(target)
                            return true
                        }
                        selection.predict(start)
                        if (ic.commitText(data.text, 1)) {
                            selection.predict(start + data.text.length)
                        }
                        return true
                    }
                } finally {
                    ic.endBatchEdit()
                }
            }
        }
        if (!data.paired) return false
        val target = start + data.cursor
        ic.beginBatchEdit()
        try {
            if (!ic.commitText(data.text, 1)) return false
            if (ic.setSelection(target, target)) {
                selection.predict(target)
                pending = Insertion(data.text, target, data.keySerial)
            } else {
                selection.predict(start + data.text.length)
            }
        } finally {
            ic.endBatchEdit()
        }
        return true
    }

    /** Spend the opportunity on the first press, even if verification fails. */
    fun backspace(ic: InputConnection?, serial: Int): Boolean {
        val pair = pending ?: return false
        cancel()
        if (ic == null || serial != pair.serial + 1 ||
            !selection.latest.rangeEquals(pair.caret, pair.caret)
        ) return false
        // The engine only tags pairs of two single UTF-16 units with cursor 1.
        if (!matches({ ic.getTextBeforeCursor(1, 0) }, pair.text.take(1)) ||
            !matches({ ic.getTextAfterCursor(1, 0) }, pair.text.drop(1))
        ) return false
        if (!ic.deleteSurroundingText(1, 1)) return false
        selection.predict(pair.caret - 1)
        return true
    }
}
