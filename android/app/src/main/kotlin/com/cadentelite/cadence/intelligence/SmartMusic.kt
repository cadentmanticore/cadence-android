package com.cadentelite.cadence.intelligence

import com.cadentelite.cadence.data.repository.PlayedTrack
import com.cadentelite.cadence.domain.model.Track

/** On-device recommendations and search. No network, no accounts, no external AI. */
object SmartMusic {
    data class Query(
        val text: String = "",
        val artist: String? = null,
        val genre: String? = null,
        val maxMs: Long? = null,
        val minMs: Long? = null,
        val addedWithinDays: Int? = null,
        val favoritesOnly: Boolean = false,
        val mostPlayed: Boolean = false,
        val neverPlayed: Boolean = false,
        val mood: Mood? = null,
    ) {
        val isStructured get() = this != Query(text = text)
    }

    enum class Mood(val label: String, val words: List<String>) {
        CALM("Calm", listOf("ambient", "calm", "chill", "sleep", "piano", "acoustic", "classical", "lofi", "lo-fi", "dream", "silent", "night")),
        ENERGY("Energy", listOf("rock", "metal", "dance", "edm", "electronic", "house", "techno", "punk", "drum", "workout", "fire", "run")),
        FOCUS("Focus", listOf("instrumental", "classical", "ambient", "study", "focus", "soundtrack", "score", "lofi", "lo-fi", "jazz")),
        HAPPY("Happy", listOf("pop", "funk", "disco", "happy", "summer", "sun", "love", "dance", "reggae")),
        MELANCHOLY("Melancholy", listOf("blues", "sad", "rain", "alone", "lost", "goodbye", "tears", "blue", "echo")),
    }

    /** Understands requests like "favorite jazz songs under 4 minutes added this week". */
    fun parse(input: String): Query {
        var rest = " ${input.lowercase().trim()} "
        fun take(regex: Regex): MatchResult? = regex.find(rest)?.also { rest = rest.removeRange(it.range).let { s -> " ${s.trim()} " } }

        var query = Query()
        take(Regex("""\b(under|shorter than|less than) (\d+) ?(minutes|minute|mins|min)\b"""))?.let { query = query.copy(maxMs = it.groupValues[2].toLong() * 60_000) }
        take(Regex("""\b(over|longer than|more than) (\d+) ?(minutes|minute|mins|min)\b"""))?.let { query = query.copy(minMs = it.groupValues[2].toLong() * 60_000) }
        take(Regex("""\b(added|new) (today|this week|this month|this year)\b"""))?.let {
            val days = mapOf("today" to 1, "this week" to 7, "this month" to 31, "this year" to 366)
            query = query.copy(addedWithinDays = days.getValue(it.groupValues[2]))
        }
        take(Regex("""\b(favorite|favorites|favourite|liked)\b"""))?.let { query = query.copy(favoritesOnly = true) }
        take(Regex("""\b(most played|top)\b"""))?.let { query = query.copy(mostPlayed = true) }
        take(Regex("""\b(never played|unplayed)\b"""))?.let { query = query.copy(neverPlayed = true) }
        for (mood in Mood.entries) {
            take(Regex("""\b${mood.label.lowercase()}( mood)?\b"""))?.let { query = query.copy(mood = mood) }
        }
        take(Regex("""\bgenre ([\w-]+)"""))?.let { query = query.copy(genre = it.groupValues[1]) }
        take(Regex("""\bby (.+?)(?= (under|over|added|songs|tracks)\b| $)"""))?.let { query = query.copy(artist = it.groupValues[1].trim()) }
        if (query.isStructured) rest = rest.replace(Regex("""\b(songs|tracks|music|my|show|me|play|some)\b"""), " ")
        return query.copy(text = rest.trim().replace(Regex("\\s+"), " "))
    }

    fun search(query: Query, library: List<Track>, favorites: Set<String>, played: List<PlayedTrack>, nowSeconds: Long): List<Track> {
        val counts = played.associate { it.track.mediaId to it.playCount }
        var result = library.filter { t ->
            (query.artist == null || t.artist.lowercase().contains(query.artist)) &&
                (query.genre == null || t.genre.lowercase().contains(query.genre)) &&
                (query.maxMs == null || t.durationMs <= query.maxMs) &&
                (query.minMs == null || t.durationMs >= query.minMs) &&
                (query.addedWithinDays == null || nowSeconds - t.dateAdded <= query.addedWithinDays * 86_400L) &&
                (!query.favoritesOnly || t.mediaId in favorites) &&
                (!query.neverPlayed || (counts[t.mediaId] ?: 0) == 0) &&
                (!query.mostPlayed || (counts[t.mediaId] ?: 0) > 0) &&
                (query.mood == null || matches(t, query.mood)) &&
                (query.text.isEmpty() || query.text.split(' ').all { word -> "${t.title} ${t.artist} ${t.album} ${t.genre}".lowercase().contains(word) })
        }
        if (query.mostPlayed) result = result.sortedByDescending { counts[it.mediaId] ?: 0 }
        return result
    }

    /** Keyword heuristic over genre, title and album. It does not analyse audio. */
    fun matches(track: Track, mood: Mood): Boolean {
        val words = "${track.genre} ${track.title} ${track.album}".lowercase().split(Regex("[^a-z-]+")).toSet()
        return mood.words.any { it in words }
    }

    /** Ranks unheard or neglected tracks by affinity to the artists and genres you play. */
    fun recommend(library: List<Track>, played: List<PlayedTrack>, favorites: List<Track>, seed: Long, limit: Int = 30): List<Track> {
        val artist = HashMap<String, Int>()
        val genre = HashMap<String, Int>()
        for (p in played) {
            artist.merge(p.track.artist, p.playCount, Int::plus)
            if (p.track.genre.isNotEmpty()) genre.merge(p.track.genre, p.playCount, Int::plus)
        }
        for (f in favorites) {
            artist.merge(f.artist, 3, Int::plus)
            if (f.genre.isNotEmpty()) genre.merge(f.genre, 2, Int::plus)
        }
        val counts = played.associate { it.track.mediaId to it.playCount }
        val random = kotlin.random.Random(seed)
        return library.map { t ->
            val score = (artist[t.artist] ?: 0) * 2.0 + (genre[t.genre] ?: 0) - (counts[t.mediaId] ?: 0) * 3.0 + random.nextDouble() * 4
            t to score
        }.sortedByDescending { it.second }.take(limit).map { it.first }
    }

    fun forgottenFavorites(favorites: List<Track>, played: List<PlayedTrack>, nowMs: Long): List<Track> {
        val last = played.associate { it.track.mediaId to it.lastPlayedAt }
        return favorites.filter { nowMs - (last[it.mediaId] ?: 0L) > 14L * 86_400_000 }
    }

    /** Proposes a cleaner title/artist for badly tagged files. Returns null when nothing should change. */
    fun cleanTags(title: String, artist: String): Pair<String, String>? {
        var t = title
            .replace(Regex("""\.(mp3|flac|m4a|ogg|wav|opus)$""", RegexOption.IGNORE_CASE), "")
            .replace('_', ' ')
            .replace(Regex("""^\s*\d{1,3}\s*[.\-)]\s+"""), "")
            .replace(Regex("""\s*[\[(](official|lyrics?|audio|video|hd|hq|\d{3}kbps)[^\])]*[\])]""", RegexOption.IGNORE_CASE), "")
            .replace(Regex("\\s+"), " ").trim()
        var a = artist
        if ((a.isBlank() || a.equals("<unknown>", true) || a.equals("Unknown artist", true)) && " - " in t) {
            a = t.substringBefore(" - ").trim()
            t = t.substringAfter(" - ").trim()
        }
        return if (t.isNotEmpty() && (t != title || a != artist)) t to a else null
    }
}
