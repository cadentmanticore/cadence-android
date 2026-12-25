package com.cadentelite.cadence.lyrics

data class LyricLine(val timeMs: Long, val text: String)

object Lrc {
    private val stamp = Regex("""\[(\d{1,3}):(\d{2})(?:[.:](\d{1,3}))?]""")
    private val offsetTag = Regex("""\[offset:\s*([+-]?\d+)]""", RegexOption.IGNORE_CASE)

    /** Returns timed lines sorted by time. Empty when the text carries no timestamps. */
    fun parse(text: String): List<LyricLine> {
        val offset = offsetTag.find(text)?.groupValues?.get(1)?.toLongOrNull() ?: 0L
        return text.lineSequence().flatMap { raw ->
            val line = raw.trim()
            val stamps = generateSequence(stamp.find(line)) { previous ->
                stamp.find(line, previous.range.last + 1)?.takeIf { it.range.first == previous.range.last + 1 }
            }.toList()
            if (stamps.isEmpty() || stamps.first().range.first != 0) return@flatMap emptySequence()
            val body = line.substring(stamps.last().range.last + 1).trim()
            stamps.asSequence().map { m ->
                val (min, sec, frac) = m.destructured
                val ms = if (frac.isEmpty()) 0L else frac.padEnd(3, '0').toLong()
                LyricLine((min.toLong() * 60_000 + sec.toLong() * 1000 + ms - offset).coerceAtLeast(0), body)
            }
        }.sortedBy { it.timeMs }.toList()
    }

    /** Index of the active line at [positionMs], or -1 before the first line. */
    fun activeIndex(lines: List<LyricLine>, positionMs: Long): Int {
        var low = 0
        var high = lines.size - 1
        var found = -1
        while (low <= high) {
            val mid = (low + high) / 2
            if (lines[mid].timeMs <= positionMs) {
                found = mid
                low = mid + 1
            } else {
                high = mid - 1
            }
        }
        return found
    }

    fun format(lines: List<LyricLine>): String = lines.joinToString("\n") {
        "[%02d:%02d.%02d]%s".format(it.timeMs / 60_000, it.timeMs / 1000 % 60, it.timeMs % 1000 / 10, it.text)
    }
}
