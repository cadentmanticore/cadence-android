package com.cadentelite.cadence.gestures

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import com.cadentelite.cadence.command.Actions
import com.cadentelite.cadence.ui.LocalApp
import com.cadentelite.cadence.ui.LocalNav
import com.cadentelite.cadence.ui.LocalUi
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private const val MULTI_TAP_MS = 260L

/** Attaches the user's gesture assignments for [target] to a surface. */
fun Modifier.cadenceGestures(target: GestureTarget): Modifier = composed {
    val app = LocalApp.current
    val nav = LocalNav.current
    val context = LocalContext.current
    val haptics = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val settings by rememberUpdatedState(LocalUi.current.s)

    fun perform(kind: GestureKind) {
        val id = GestureEngine.action(settings, target, kind)
        if (id == "none") return
        if (kind != GestureKind.TAP) haptics.performHapticFeedback(HapticFeedbackType.LongPress)
        Actions.run(id, context, app, navigate = nav::go, back = nav::back)
    }

    this
        .semantics { onClick(Actions.get(GestureEngine.action(settings, target, GestureKind.TAP)).label) { perform(GestureKind.TAP); true } }
        .pointerInput(target) {
            var taps = 0
            var pending: Job? = null
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false)
                var fingers = 1
                var dx = 0f
                var dy = 0f
                var heldBeforeMove = false
                var moved = false
                // One touch slop: this child then claims the drag before a scrolling parent can.
                val slop = viewConfiguration.touchSlop
                val longPress = viewConfiguration.longPressTimeoutMillis
                var last = down.uptimeMillis
                var cancelled = false
                while (true) {
                    val event = awaitPointerEvent()
                    fingers = maxOf(fingers, event.changes.count { it.pressed })
                    val primary = event.changes.firstOrNull { it.id == down.id }
                    if (primary != null) {
                        last = primary.uptimeMillis
                        if (primary.isConsumed) cancelled = true
                        val step = primary.positionChange()
                        dx += step.x
                        dy += step.y
                        if (!moved && maxOf(kotlin.math.abs(dx), kotlin.math.abs(dy)) > slop) {
                            moved = true
                            heldBeforeMove = last - down.uptimeMillis >= longPress
                        }
                    }
                    if (moved) event.changes.forEach { it.consume() }
                    if (event.changes.none { it.pressed }) break
                }
                // A child such as a play button handled this touch.
                if (cancelled && !moved) return@awaitEachGesture
                val kind = GestureEngine.classify(fingers, dx, dy, heldBeforeMove, last - down.uptimeMillis >= longPress, slop)
                    ?: return@awaitEachGesture
                if (kind != GestureKind.TAP) {
                    pending?.cancel()
                    taps = 0
                    perform(kind)
                    return@awaitEachGesture
                }
                pending?.cancel()
                taps++
                fun set(k: GestureKind) = GestureEngine.action(settings, target, k) != "none"
                val more = (taps == 1 && (set(GestureKind.DOUBLE_TAP) || set(GestureKind.TRIPLE_TAP))) ||
                    (taps == 2 && set(GestureKind.TRIPLE_TAP))
                val resolved = when (taps) { 1 -> GestureKind.TAP; 2 -> GestureKind.DOUBLE_TAP; else -> GestureKind.TRIPLE_TAP }
                if (!more) {
                    taps = 0
                    perform(resolved)
                } else {
                    pending = scope.launch {
                        delay(MULTI_TAP_MS)
                        taps = 0
                        perform(resolved)
                    }
                }
            }
        }
}
