// SPDX-License-Identifier: LGPL-2.1-or-later
package org.fcitx.fcitx5.android.ui.main.settings

import android.app.AlertDialog
import android.os.Bundle
import android.view.LayoutInflater
import android.view.Menu
import android.view.MenuInflater
import android.view.MenuItem
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.view.MenuProvider
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.isVisible
import androidx.core.widget.doAfterTextChanged
import androidx.fragment.app.Fragment
import androidx.fragment.app.activityViewModels
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.fcitx.fcitx5.android.R
import org.fcitx.fcitx5.android.core.LearnedWord
import org.fcitx.fcitx5.android.core.WordResult
import org.fcitx.fcitx5.android.ui.main.MainViewModel
import splitties.views.setPaddingDp

class LearnedWordsFragment : Fragment(), MenuProvider {
    private val main by activityViewModels<MainViewModel>()
    private val model by viewModels<LearnedWordsModel>()
    private var editor: LearnedWordEditor? = null
    private var confirmation: AlertDialog? = null

    private val export = registerForActivityResult(ActivityResultContracts.CreateDocument("text/plain")) { uri ->
        if (uri == null) return@registerForActivityResult
        val context = requireContext().applicationContext
        lifecycleScope.launch {
            val snapshot = main.fcitx.readWords()
            val message = if (snapshot.result != WordResult.Ok) context.getString(snapshot.result.message)
            else withContext(Dispatchers.IO) {
                wordOperation(context.getString(R.string.words_export_failed)) {
                    val stream = checkNotNull(context.contentResolver.openOutputStream(uri, "wt"))
                    snapshot.words.exportTo(stream)
                    context.getString(R.string.words_exported, snapshot.words.size)
                }
            }
            Toast.makeText(context, message, Toast.LENGTH_LONG).show()
        }
    }

    override fun onCreateMenu(menu: Menu, menuInflater: MenuInflater) {
        menu.add(Menu.NONE, R.string.words_export, Menu.NONE, R.string.words_export)
            .isEnabled = !model.writing
    }

    override fun onMenuItemSelected(menuItem: MenuItem): Boolean {
        if (menuItem.itemId != R.string.words_export) return false
        if (!model.writing) export.launch(getString(R.string.learned_words) + ".txt")
        return true
    }

    private fun showEditor(draft: WordDraft, writing: Boolean) {
        model.draft = draft
        if (editor == null) {
            editor = LearnedWordEditor(requireContext(), draft, cancel = {
                model.draft = null
                editor = null
            }, save = { model.save(main.fcitx, draft) })
        }
        editor?.update(writing)
    }

    private fun confirmRemoval(rows: WordRows) {
        val selected = rows.selected
        confirmation = AlertDialog.Builder(requireContext())
            .setTitle(getString(R.string.words_confirm, selected.size))
            .setMessage(R.string.words_history)
            .setNegativeButton(android.R.string.cancel, null)
            .setPositiveButton(R.string.delete) { _, _ ->
                model.remove(main.fcitx, selected)
            }.setOnDismissListener { confirmation = null }.show()
    }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, state: Bundle?): View {
        val ctx = requireContext()
        val query = MutableStateFlow("")
        val status = TextView(ctx).apply { accessibilityLiveRegion = View.ACCESSIBILITY_LIVE_REGION_POLITE }
        val action = Button(ctx).apply { isEnabled = false }
        val rows = WordRows(
            edit = { if (!model.writing) showEditor(WordDraft(it), false) },
            selection = {
                action.text = if (it == 0) getString(R.string.words_add) else getString(R.string.words_delete, it)
            }
        )
        action.setOnClickListener {
            if (rows.selected.isEmpty()) showEditor(WordDraft(null), false) else confirmRemoval(rows)
        }
        val list = RecyclerView(ctx).apply {
            layoutManager = LinearLayoutManager(ctx)
            adapter = rows
        }
        val root = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            privateFields()
            val info = TextView(ctx).apply {
                setText(R.string.words_info)
                setPaddingDp(16, 8, 16, 4)
            }
            addView(info)
            addView(EditText(ctx).apply {
                isSaveEnabled = false
                setSingleLine()
                setHint(R.string.words_search)
                setPaddingDp(16, 12, 16, 12)
                doAfterTextChanged { query.value = it.toString() }
            })
            addView(LinearLayout(ctx).apply {
                setPaddingDp(16, 0, 12, 0)
                addView(status, LinearLayout.LayoutParams(0, -2, 1f))
                addView(action)
            })
            addView(list, LinearLayout.LayoutParams(-1, 0, 1f))
            ViewCompat.setOnApplyWindowInsetsListener(this) { v, insets ->
                info.isVisible = !insets.isVisible(WindowInsetsCompat.Type.ime())
                val bottom = insets.getInsets(
                    WindowInsetsCompat.Type.navigationBars() or WindowInsetsCompat.Type.ime()
                ).bottom
                v.setPadding(0, 0, 0, bottom)
                insets
            }
        }

        requireActivity().addMenuProvider(this, viewLifecycleOwner, Lifecycle.State.RESUMED)
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.RESUMED) {
                model.updates.collectLatest { update ->
                    requireActivity().invalidateMenu()
                    action.isEnabled = false
                    status.setText(R.string.words_loading)
                    rows.replace(emptyList())
                    val draft = model.draft
                    if (draft != null) showEditor(draft, update.writing) else {
                        editor?.dismiss()
                        editor = null
                    }
                    if (update.writing) return@collectLatest
                    update.result?.let { result ->
                        val batch = model.removal
                        if (batch != null || draft == null) {
                            val count = batch?.let { getString(R.string.words_removed, it.count) }
                            val message = if (count == null) getString(result.message)
                                else if (result == WordResult.Ok) count else "$count  ${getString(result.message)}"
                            Toast.makeText(ctx, message, Toast.LENGTH_LONG).show()
                        }
                        update.result = null
                    }
                    val snapshot = main.fcitx.readWords()
                    if (snapshot.result != WordResult.Ok) {
                        status.setText(snapshot.result.message)
                        return@collectLatest
                    }
                    action.isEnabled = true
                    query.collectLatest { filter ->
                        val matches = withContext(Dispatchers.Default) { snapshot.words.matching(filter) }
                        rows.replace(matches)
                        status.text = when {
                            snapshot.words.isEmpty() -> getString(R.string.words_empty)
                            matches.isEmpty() -> getString(R.string.words_no_match)
                            else -> getString(R.string.words_count, matches.size)
                        }
                        list.scrollToPosition(0)
                    }
                }
            }
        }
        return root
    }

    override fun onPause() {
        model.removal?.stopped = true
        confirmation?.dismiss()
        confirmation = null
        super.onPause()
    }

    override fun onDestroyView() {
        editor?.dismiss()
        editor = null
        super.onDestroyView()
    }
}

private class WordRows(
    val edit: (LearnedWord) -> Unit,
    val selection: (Int) -> Unit
) : RecyclerView.Adapter<WordRows.Holder>() {
    class Holder(view: View) : RecyclerView.ViewHolder(view) {
        val word: TextView = view.findViewById(android.R.id.text1)
        val reading: TextView = view.findViewById(android.R.id.text2)
    }

    private var entries = emptyList<LearnedWord>()
    var selected = linkedSetOf<LearnedWord>()
        private set

    fun replace(words: List<LearnedWord>) {
        entries = words
        selected = linkedSetOf()
        selection(0)
        notifyDataSetChanged()
    }

    override fun getItemCount() = entries.size

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) = Holder(
        LayoutInflater.from(parent.context).inflate(android.R.layout.simple_list_item_activated_2, parent, false)
    )

    override fun onBindViewHolder(holder: Holder, position: Int) {
        val entry = entries[position]
        holder.word.text = entry.word
        holder.reading.text = entry.reading
        val row = holder.itemView
        row.isActivated = entry in selected
        fun toggle() {
            if (!selected.add(entry)) selected.remove(entry)
            row.isActivated = entry in selected
            selection(selected.size)
        }
        row.setOnLongClickListener { toggle(); true }
        row.setOnClickListener { if (selected.isEmpty()) edit(entry) else toggle() }
    }
}
