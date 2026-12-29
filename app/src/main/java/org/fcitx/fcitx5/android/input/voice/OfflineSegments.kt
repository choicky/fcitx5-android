// SPDX-License-Identifier: LGPL-2.1-or-later
package org.fcitx.fcitx5.android.input.voice

/** Full windows only. 35 s leaves headroom below the pinned export's ~40 s limit. */
internal object OfflineSegments {
    const val RATE = 16000
    const val LIMIT = 35 * RATE
    private const val FIRST = 20 * RATE
    private const val HALF = RATE * 150 / 1000

    /** Earliest minimum-energy centre in the first full buffer, or null until ready. */
    fun cut(samples: FloatArray): Int? {
        if (samples.size < LIMIT) return null
        fun energy(i: Int): Double {
            val x = samples[i].toDouble()
            return x * x
        }
        var sum = 0.0
        for (i in FIRST - HALF until FIRST + HALF) sum += energy(i)
        var best = FIRST
        var minimum = sum
        for (centre in FIRST + 1..LIMIT - HALF) {
            sum += energy(centre + HALF - 1) - energy(centre - HALF - 1)
            if (sum < minimum) {
                minimum = sum
                best = centre
            }
        }
        return best
    }
}
