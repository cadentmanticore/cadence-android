package com.cadentelite.cadence.gestures

import com.cadentelite.cadence.settings.Settings
import kotlin.math.abs

enum class GestureTarget(val id: String, val title: String) {
    PILL("pill", "Playback pill"),
    ARTWORK("artwork", "Player artwork"),
    PLAYER_TITLE("title", "Player track title"),
    LYRICS_HEADER("lyrics", "Lyrics header"),
    QUEUE_HEADER("queue", "Queue header"),
}

enum class GestureKind(val id: String, val title: String) {
    TAP("tap", "Tap"), DOUBLE_TAP("double", "Double tap"), TRIPLE_TAP("triple", "Triple tap"), LONG_PRESS("long", "Long press"),
    SWIPE_LEFT("left", "Swipe left"), SWIPE_RIGHT("right", "Swipe right"), SWIPE_UP("up", "Swipe up"), SWIPE_DOWN("down", "Swipe down"),
    HOLD_LEFT("hold_left", "Hold, then drag left"), HOLD_RIGHT("hold_right", "Hold, then drag right"),
    HOLD_UP("hold_up", "Hold, then drag up"), HOLD_DOWN("hold_down", "Hold, then drag down"),
    TWO_TAP("two_tap", "Two-finger tap"), TWO_LEFT("two_left", "Two-finger swipe left"), TWO_RIGHT("two_right", "Two-finger swipe right"),
    TWO_UP("two_up", "Two-finger swipe up"), TWO_DOWN("two_down", "Two-finger swipe down"),
}

object GestureEngine {
    fun key(target: GestureTarget, kind: GestureKind) = "${target.id}:${kind.id}"

    private fun d(t: GestureTarget, vararg pairs: Pair<GestureKind, String>) = pairs.map { key(t, it.first) to it.second }

    val defaults: Map<String, String> = (
        d(GestureTarget.PILL, GestureKind.TAP to "open_player", GestureKind.SWIPE_LEFT to "previous", GestureKind.SWIPE_RIGHT to "next",
            GestureKind.DOUBLE_TAP to "favorite", GestureKind.LONG_PRESS to "open_queue", GestureKind.SWIPE_UP to "open_player", GestureKind.SWIPE_DOWN to "play_pause") +
            d(GestureTarget.ARTWORK, GestureKind.SWIPE_LEFT to "next", GestureKind.SWIPE_RIGHT to "previous", GestureKind.SWIPE_UP to "open_queue",
                GestureKind.SWIPE_DOWN to "back", GestureKind.DOUBLE_TAP to "favorite", GestureKind.LONG_PRESS to "open_lyrics") +
            d(GestureTarget.PLAYER_TITLE, GestureKind.DOUBLE_TAP to "share") +
            d(GestureTarget.LYRICS_HEADER, GestureKind.DOUBLE_TAP to "play_pause") +
            d(GestureTarget.QUEUE_HEADER, GestureKind.DOUBLE_TAP to "shuffle")
        ).toMap()

    fun action(s: Settings, target: GestureTarget, kind: GestureKind): String =
        key(target, kind).let { s.gestureMap[it] ?: legacy(s, target, kind) ?: defaults[it] ?: "none" }

    /** Artwork gestures chosen in Cadence 2.0 carry over until the user reassigns them. */
    private fun legacy(s: Settings, target: GestureTarget, kind: GestureKind): String? {
        if (target != GestureTarget.ARTWORK) return null
        val old = when (kind) {
            GestureKind.SWIPE_LEFT -> s.gestures.swipeLeft
            GestureKind.SWIPE_RIGHT -> s.gestures.swipeRight
            GestureKind.SWIPE_UP -> s.gestures.swipeUp
            GestureKind.SWIPE_DOWN -> s.gestures.swipeDown
            GestureKind.DOUBLE_TAP -> s.gestures.doubleTap
            GestureKind.LONG_PRESS -> s.gestures.longPress
            else -> return null
        }
        return when (old.name) {
            "QUEUE" -> "open_queue"
            "LYRICS" -> "open_lyrics"
            "EQUALIZER" -> "open_equalizer"
            "SEEK_FORWARD" -> "seek_fwd_15"
            "SEEK_BACK" -> "seek_back_15"
            "CLOSE" -> "back"
            "SLEEP_TIMER" -> "sleep_30"
            else -> old.name.lowercase()
        }
    }

    /** Turns raw pointer facts into a gesture. Taps return [GestureKind.TAP]; the caller counts repeats. */
    fun classify(fingers: Int, dx: Float, dy: Float, heldBeforeMove: Boolean, longPressed: Boolean, slop: Float): GestureKind? {
        val moved = maxOf(abs(dx), abs(dy)) > slop
        val horizontal = abs(dx) > abs(dy)
        if (!moved) {
            return when {
                fingers == 2 -> GestureKind.TWO_TAP
                fingers > 2 -> null
                longPressed -> GestureKind.LONG_PRESS
                else -> GestureKind.TAP
            }
        }
        val index = if (horizontal) { if (dx < 0) 0 else 1 } else { if (dy < 0) 2 else 3 }
        return when {
            fingers == 2 -> listOf(GestureKind.TWO_LEFT, GestureKind.TWO_RIGHT, GestureKind.TWO_UP, GestureKind.TWO_DOWN)[index]
            fingers > 2 -> null
            heldBeforeMove -> listOf(GestureKind.HOLD_LEFT, GestureKind.HOLD_RIGHT, GestureKind.HOLD_UP, GestureKind.HOLD_DOWN)[index]
            else -> listOf(GestureKind.SWIPE_LEFT, GestureKind.SWIPE_RIGHT, GestureKind.SWIPE_UP, GestureKind.SWIPE_DOWN)[index]
        }
    }

    /** Human-readable warnings about assignments that make each other harder to perform. */
    fun conflicts(s: Settings, target: GestureTarget): List<String> {
        fun set(k: GestureKind) = action(s, target, k) != "none"
        return buildList {
            if (set(GestureKind.TAP) && (set(GestureKind.DOUBLE_TAP) || set(GestureKind.TRIPLE_TAP)))
                add("Single tap waits briefly because a double or triple tap is also assigned.")
            if (set(GestureKind.DOUBLE_TAP) && set(GestureKind.TRIPLE_TAP))
                add("Double tap waits briefly because triple tap is also assigned.")
            if (GestureKind.entries.none { set(it) && action(s, target, it) != "back" } )
                add("Nothing useful is assigned to this surface.")
            if (target == GestureTarget.PILL && action(s, target, GestureKind.TAP) != "open_player" &&
                GestureKind.entries.none { action(s, target, it) == "open_player" })
                add("No pill gesture opens Now Playing any more.")
        }
    }

    /** Every distinct (surface, gesture, action) assignment the editor can make, excluding "do nothing". */
    fun combinationCount(actions: Int): Int = GestureTarget.entries.size * GestureKind.entries.size * (actions - 1)
}
