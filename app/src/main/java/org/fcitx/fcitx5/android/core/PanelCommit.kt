// SPDX-License-Identifier: LGPL-2.1-or-later
// SPDX-FileCopyrightText: 2026 Fcitx5 Fusion contributors
package org.fcitx.fcitx5.android.core

import org.fcitx.fcitx5.android.core.FcitxEvent.CommitStringEvent.Data

/** Only single panel marks use the punctuation policy. All other text stays literal. */
internal fun panelCommit(
    text: String,
    keySerial: Int,
    query: (String, Boolean) -> String?
): Data {
    if (text.length != 1) return Data(text, -1, "", false, keySerial)
    val close = query(text, true).orEmpty()
    val commit = text + close
    val paired = close.isNotEmpty()
    return Data(commit, if (paired) 1 else -1, query(commit, false).orEmpty(), paired, keySerial)
}
