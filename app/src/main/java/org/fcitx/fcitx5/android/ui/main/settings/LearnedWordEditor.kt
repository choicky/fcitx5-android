// SPDX-License-Identifier: LGPL-2.1-or-later
package org.fcitx.fcitx5.android.ui.main.settings

import android.app.AlertDialog
import android.content.Context
import android.os.Build
import android.text.InputType
import android.view.View
import android.view.inputmethod.EditorInfo
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.core.widget.doAfterTextChanged
import org.fcitx.fcitx5.android.R
import org.fcitx.fcitx5.android.core.WordResult
import org.fcitx.fcitx5.android.utils.materialTextInput
import org.fcitx.fcitx5.android.utils.negativeButton
import org.fcitx.fcitx5.android.utils.onPositiveButtonClick
import org.fcitx.fcitx5.android.utils.positiveButton
import splitties.views.setPaddingDp

internal val WordResult.message: Int
    get() = when (this) {
        WordResult.Ok -> R.string.words_saved
        WordResult.Busy -> R.string.words_busy
        WordResult.InvalidReading -> R.string.words_invalid_reading
        WordResult.InvalidWord -> R.string.words_invalid_word
        WordResult.AlreadyExists -> R.string.words_exists
        WordResult.NotFound -> R.string.words_missing
        WordResult.DictionarySaveFailed -> R.string.words_dictionary_failed
        WordResult.HistorySaveFailed -> R.string.words_history_failed
        WordResult.RollbackFailed -> R.string.words_rollback_failed
        WordResult.InternalError -> R.string.words_internal
        WordResult.MissingAddon -> R.string.words_unavailable
    }

internal fun View.privateFields() {
    isSaveFromParentEnabled = false
    if (Build.VERSION.SDK_INT >= 29) importantForContentCapture = View.IMPORTANT_FOR_CONTENT_CAPTURE_NO_EXCLUDE_DESCENDANTS
    if (Build.VERSION.SDK_INT >= 26) importantForAutofill = View.IMPORTANT_FOR_AUTOFILL_NO_EXCLUDE_DESCENDANTS
}

internal class LearnedWordEditor(
    context: Context,
    private val draft: WordDraft,
    cancel: () -> Unit,
    save: () -> Unit
) {
    private val error = TextView(context).apply { accessibilityLiveRegion = View.ACCESSIBILITY_LIVE_REGION_POLITE }
    private val word = context.materialTextInput {
        hint = context.getString(R.string.words_word)
        it.isSaveEnabled = false
        it.setSingleLine()
        it.isEnabled = draft.original == null
        it.setText(draft.word)
        it.doAfterTextChanged { text -> draft.word = text.toString() }
    }
    private val reading = context.materialTextInput {
        hint = context.getString(R.string.words_reading)
        it.isSaveEnabled = false
        it.setSingleLine()
        // The default Fcitx password policy switches to direct input. Using the raw type
        // leaves the reading visible and does not replace the editor's key listener.
        it.setRawInputType(InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD or
                InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS)
        it.imeOptions = EditorInfo.IME_FLAG_FORCE_ASCII or EditorInfo.IME_ACTION_DONE
        it.setText(draft.reading)
        it.doAfterTextChanged { text -> draft.reading = text.toString() }
    }
    private val dialog = AlertDialog.Builder(context)
        .setTitle(if (draft.original == null) R.string.words_add else R.string.words_change)
        .setView(ScrollView(context).apply {
            privateFields()
            addView(LinearLayout(context).apply {
                orientation = LinearLayout.VERTICAL
                setPaddingDp(20, 8, 20, 0)
                addView(word.first)
                addView(reading.first)
                addView(error)
            })
        })
        .setPositiveButton(android.R.string.ok, null)
        .setNegativeButton(android.R.string.cancel) { _, _ -> cancel() }
        .setOnCancelListener { cancel() }
        .show().onPositiveButtonClick {
            update(true)
            save()
            false
        }

    fun update(writing: Boolean) {
        dialog.setCancelable(!writing)
        dialog.positiveButton.isEnabled = !writing
        dialog.negativeButton.isEnabled = !writing
        error.text = draft.error?.let { error.context.getString(it.message) }
    }

    fun dismiss() = dialog.dismiss()
}
