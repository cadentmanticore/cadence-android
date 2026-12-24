// FILE: app/src/main/kotlin/com/cadentelite/cadence/core/designsystem/CadenceMotion.kt
// PURPOSE: Centralized animation timing, easing, and reduced-motion-aware animation specifications for Cadence.

package com.cadentelite.cadence.core.designsystem

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import com.cadentelite.cadence.data.local.datastore.AnimationIntensity

object CadenceMotion {
    const val Instant = 0
    const val Micro = 100
    const val Fast = 160
    const val Standard = 240
    const val Emphasized = 360
    const val Slow = 480
    const val ArtworkTransition = 520

    val StandardEasing: Easing =
        CubicBezierEasing(0.2f, 0f, 0f, 1f)

    val EnterEasing: Easing =
        CubicBezierEasing(0f, 0f, 0.2f, 1f)

    val ExitEasing: Easing =
        CubicBezierEasing(0.4f, 0f, 1f, 1f)

    val ExpressiveEasing: Easing =
        CubicBezierEasing(0.22f, 1f, 0.36f, 1f)

    fun duration(
        intensity: AnimationIntensity,
        requestedMillis: Int
    ): Int {
        val safeDuration = requestedMillis.coerceAtLeast(0)

        return when (intensity) {
            AnimationIntensity.NONE -> Instant
            AnimationIntensity.SUBTLE ->
                (safeDuration * 0.75f).toInt()
            AnimationIntensity.NORMAL -> safeDuration
        }
    }

    fun <T> tweenSpec(
        intensity: AnimationIntensity,
        durationMillis: Int = Standard,
        easing: Easing = StandardEasing,
        delayMillis: Int = 0
    ): FiniteAnimationSpec<T> {
        val effectiveDuration = duration(intensity, durationMillis)

        return tween(
            durationMillis = effectiveDuration,
            delayMillis = if (effectiveDuration == 0) {
                0
            } else {
                delayMillis.coerceAtLeast(0)
            },
            easing = if (effectiveDuration == 0) {
                LinearEasing
            } else {
                easing
            }
        )
    }
}

object CadencePressMotion {
    const val PressedScale = 0.97f
    const val DefaultScale = 1f

    const val PressInDuration = CadenceMotion.Micro
    const val ReleaseDuration = CadenceMotion.Fast
}
