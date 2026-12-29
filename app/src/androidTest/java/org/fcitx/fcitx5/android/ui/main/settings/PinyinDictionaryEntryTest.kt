/* SPDX-License-Identifier: LGPL-2.1-or-later */
package org.fcitx.fcitx5.android.ui.main.settings

import android.content.Intent
import androidx.preference.Preference
import androidx.preference.PreferenceGroup
import androidx.test.platform.app.InstrumentationRegistry
import org.fcitx.fcitx5.android.R
import org.fcitx.fcitx5.android.data.prefs.AppPrefs
import org.fcitx.fcitx5.android.ui.main.MainActivity
import org.fcitx.fcitx5.android.ui.main.settings.im.InputMethodConfigFragment
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Home, Pinyin and Shuangpin share one Dictionaries and phrases page. */
class PinyinDictionaryEntryTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val app = instrumentation.targetContext

    private fun open(name: String): MainActivity = instrumentation.startActivitySync(
        Intent(app, MainActivity::class.java)
            .setAction(Intent.ACTION_RUN)
            .putExtra(
                MainActivity.EXTRA_SETTINGS_ROUTE,
                SettingsRoute.InputMethodConfig(name, name.lowercase())
            )
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
    ) as MainActivity

    @Test
    fun homeReplacesTheDirectDictionaryEntryWithWordsAndPhrases() {
        val activity = instrumentation.startActivitySync(
            Intent(app, MainActivity::class.java)
                .setAction(Intent.ACTION_RUN)
                .putExtra(MainActivity.EXTRA_SETTINGS_ROUTE, SettingsRoute.Index)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
        ) as MainActivity
        try {
            instrumentation.waitForIdleSync()
            val main = activity.supportFragmentManager.fragments
                .flatMap { it.childFragmentManager.fragments }
                .first { it is org.fcitx.fcitx5.android.ui.main.MainFragment }
            val screen = (main as org.fcitx.fcitx5.android.ui.main.MainFragment).preferenceScreen
            val titles = requireNotNull(screen).rows().map { it.title }
            assertTrue(app.getString(R.string.words_and_phrases) in titles)
            assertFalse(app.getString(R.string.pinyin_dict) in titles)
        } finally {
            activity.finish()
        }
    }

    private fun PreferenceGroup.rows(): List<Preference> = buildList {
        for (index in 0 until preferenceCount) {
            val row = getPreference(index)
            if (row is PreferenceGroup) addAll(row.rows()) else add(row)
        }
    }

    private fun waitUntil(description: String, ready: () -> Boolean) {
        val deadline = System.currentTimeMillis() + 10_000
        while (true) {
            instrumentation.waitForIdleSync()
            var done = false
            instrumentation.runOnMainSync { done = ready() }
            if (done) return
            check(System.currentTimeMillis() < deadline) { "timed out waiting for $description" }
            Thread.sleep(20)
        }
    }

    @Test
    fun pinyinAndShuangpinOpenTheDictionaryThroughWordsAndPhrasesAndReturn() {
        // Key options are hidden by default. Exercise the screen with them visible.
        val hideKeys = AppPrefs.getInstance().advanced.hideKeyConfig
        val original = hideKeys.getValue()
        try {
            hideKeys.setValue(false)
            listOf("Pinyin", "Shuangpin").forEach { displayName ->
                val activity = open(displayName)
                try {
                    checkDictionaryRoute(activity, displayName)
                } finally {
                    activity.finish()
                }
            }
        } finally {
            hideKeys.setValue(original)
        }
    }

    private fun checkDictionaryRoute(activity: MainActivity, displayName: String) {
        fun current() = activity.supportFragmentManager.fragments
            .flatMap { it.childFragmentManager.fragments }
            .singleOrNull { it.isResumed }

        waitUntil("$displayName config") {
            val settings = current() as? InputMethodConfigFragment
            (settings?.preferenceScreen?.preferenceCount ?: 0) > 0
        }
        lateinit var settings: InputMethodConfigFragment
        instrumentation.runOnMainSync {
            settings = current() as InputMethodConfigFragment
            val rows = requireNotNull(settings.preferenceScreen).rows()
            val keys = rows.map { it.key }
            val entries = rows.filter { it.title == activity.getString(R.string.words_and_phrases) }
            assertEquals(1, entries.size)
            assertFalse("DictManager" in keys)
            assertFalse("CustomPhrase" in keys)
            assertFalse("QuickPhrase" in keys)
            assertTrue("Punctuation" in keys)
            assertTrue("QuickPhraseKey" in keys)
            assertTrue(rows.indexOf(entries.single()) < keys.indexOf("Punctuation"))
            entries.single().performClick()
        }
        waitUntil("words and phrases") { current() is WordsAndPhrasesFragment }
        instrumentation.runOnMainSync {
            val page = current() as WordsAndPhrasesFragment
            requireNotNull(page.preferenceScreen).rows()
                .single { it.title == activity.getString(R.string.manage_dictionaries) }
                .performClick()
        }
        waitUntil("dictionary manager") { current() is PinyinDictionaryFragment }
        instrumentation.runOnMainSync { activity.onBackPressedDispatcher.onBackPressed() }
        waitUntil("return to words and phrases") { current() is WordsAndPhrasesFragment }
        instrumentation.runOnMainSync { activity.onBackPressedDispatcher.onBackPressed() }
        waitUntil("return to $displayName") { current() === settings }
    }
}
