package com.cadentelite.cadence.artwork

/** Pure color math so it can be unit tested on the JVM. */
object Palettes {
    fun dominant(pixels: IntArray, limit: Int = 5): List<Int> {
        val counts = HashMap<Int, IntArray>() // bucket -> count, r, g, b
        for (p in pixels) {
            val r = p shr 16 and 0xFF
            val g = p shr 8 and 0xFF
            val b = p and 0xFF
            val bucket = (r shr 5 shl 6) or (g shr 5 shl 3) or (b shr 5)
            val acc = counts.getOrPut(bucket) { IntArray(4) }
            acc[0]++; acc[1] += r; acc[2] += g; acc[3] += b
        }
        return counts.values.sortedByDescending { it[0] }.take(limit).map {
            0xFF000000.toInt() or ((it[1] / it[0]) shl 16) or ((it[2] / it[0]) shl 8) or (it[3] / it[0])
        }
    }

    fun luminance(color: Int): Float =
        (0.2126f * (color shr 16 and 0xFF) + 0.7152f * (color shr 8 and 0xFF) + 0.0722f * (color and 0xFF)) / 255f
}
