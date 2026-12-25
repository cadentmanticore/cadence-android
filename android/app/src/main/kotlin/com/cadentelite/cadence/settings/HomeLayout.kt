package com.cadentelite.cadence.settings

import kotlinx.serialization.Serializable

/** Sections the Home screen can show. Add new entries at the end so saved layouts stay readable. */
enum class HomeSection(val label: String, val detail: String) {
    NOW_PLAYING("Now playing card", "Artwork, seek bar and transport"),
    SHORTCUTS("Shortcuts", "Favorites, playlists, history, downloads"),
    RECENT("Recently played", "Or recently added before your first play"),
    PICKED("Picked for you", "Suggestions built on this device"),
    FAVORITES("Favorites", "Your first five favorite tracks"),
}

@Serializable
data class HomeLayout(
    val order: List<HomeSection> = HomeSection.entries.toList(),
    val hidden: Set<HomeSection> = setOf(HomeSection.FAVORITES),
) {
    /** Removes duplicates and appends sections an older or hand-edited layout does not know about. */
    fun normalized(): HomeLayout {
        val seen = order.distinct()
        val missing = HomeSection.entries - seen.toSet()
        return HomeLayout(seen + missing, hidden + missing.filter { it == HomeSection.FAVORITES })
    }

    val visible: List<HomeSection> get() = normalized().order.filterNot { it in hidden }

    fun move(from: Int, to: Int): HomeLayout {
        val list = normalized().order.toMutableList()
        if (from !in list.indices || to !in list.indices || from == to) return this
        list.add(to, list.removeAt(from))
        return copy(order = list)
    }

    fun toggle(section: HomeSection): HomeLayout =
        copy(hidden = if (section in hidden) hidden - section else hidden + section)

    fun export(): String = CadenceJson.encodeToString(serializer(), normalized())

    companion object {
        /** Returns null for anything that is not a layout, including unknown section names. */
        fun import(raw: String): HomeLayout? {
            if (raw.length > 4_000 || !raw.contains("\"order\"")) return null
            return runCatching { kotlinx.serialization.json.Json.decodeFromString(serializer(), raw.trim()).normalized() }.getOrNull()
        }
    }
}

/** Bounded undo/redo over immutable values. */
data class History<T>(val present: T, val past: List<T> = emptyList(), val future: List<T> = emptyList()) {
    val canUndo get() = past.isNotEmpty()
    val canRedo get() = future.isNotEmpty()

    fun push(next: T): History<T> =
        if (next == present) this else History(next, (past + present).takeLast(50))

    fun undo(): History<T> =
        if (!canUndo) this else History(past.last(), past.dropLast(1), listOf(present) + future)

    fun redo(): History<T> =
        if (!canRedo) this else History(future.first(), past + present, future.drop(1))
}
