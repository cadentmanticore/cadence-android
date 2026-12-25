package com.cadentelite.cadence.lyrics

/** [start] is the index of the word's first character inside the line text. */
data class LyricWord(val timeMs: Long, val start: Int, val end: Int)

data class LyricLine(val timeMs: Long, val text: String, val words: List<LyricWord> = emptyList())

object Lrc {
    private val stamp = Regex("""\[(\d{1,3}):(\d{2})(?:[.:](\d{1,3}))?]""")
    private val offsetTag = Regex("""\[offset:\s*([+-]?\d+)]""", RegexOption.IGNORE_CASE)

    /** Enhanced LRC word stamp, for example <00:12.50>. */
    private val wordStamp = Regex("""<(\d{1,3}):(\d{2})(?:[.:](\d{1,3}))?>""")

    private fun millis(m: MatchResult): Long {
        val (min, sec, frac) = m.destructured
        val ms = if (frac.isEmpty()) 0L else frac.padEnd(3, '0').toLong()
        return min.toLong() * 60_000 + sec.toLong() * 1000 + ms
    }

    /** Strips word stamps from [body] and returns the text with the timing of each stamped word. */
    private fun words(body: String, offset: Long): Pair<String, List<LyricWord>> {
        val stamps = wordStamp.findAll(body).toList()
        if (stamps.isEmpty()) return body to emptyList()
        val text = StringBuilder(body.substring(0, stamps.first().range.first).trimStart())
        val words = mutableListOf<LyricWord>()
        stamps.forEachIndexed { i, m ->
            val end = stamps.getOrNull(i + 1)?.range?.first ?: body.length
            val chunk = body.substring(m.range.last + 1, end)
            if (chunk.isNotBlank()) {
                if (text.isNotEmpty() && !text.last().isWhitespace() && chunk.first().isWhitespace()) text.append(' ')
                val start = text.length
                text.append(chunk.trim())
                words += LyricWord((millis(m) - offset).coerceAtLeast(0), start, text.length)
                if (chunk.last().isWhitespace()) text.append(' ')
            }
        }
        return text.toString().trimEnd() to words
    }

    /** Index of the word being sung at [positionMs], or -1 before the first stamped word. */
    fun activeWord(line: LyricLine, positionMs: Long): Int = line.words.indexOfLast { it.timeMs <= positionMs }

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
            val (plain, timed) = words(body, offset)
            stamps.asSequence().map { m ->
                // Word stamps are absolute, so a line repeated at several times cannot reuse them.
                LyricLine((millis(m) - offset).coerceAtLeast(0), plain, if (stamps.size == 1) timed else emptyList())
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

    private fun stamp(ms: Long) = "%02d:%02d.%02d".format(java.util.Locale.ROOT, ms / 60_000, ms / 1000 % 60, ms % 1000 / 10)

    fun format(lines: List<LyricLine>): String = lines.joinToString("\n") { line ->
        val body = if (line.words.isEmpty()) line.text else line.words.joinToString(" ") {
            "<${stamp(it.timeMs)}>${line.text.substring(it.start, it.end)}"
        }
        "[${stamp(line.timeMs)}]$body"
    }
}
