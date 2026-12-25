package com.cadentelite.cadence.audio

import com.cadentelite.cadence.settings.ParametricBand
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.log10
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/** RBJ cookbook biquad in transposed direct form II, with state per channel. */
class Biquad private constructor(
    private val b0: Double, private val b1: Double, private val b2: Double,
    private val a1: Double, private val a2: Double,
) {
    private val z1 = DoubleArray(8)
    private val z2 = DoubleArray(8)

    fun process(x: Double, channel: Int): Double {
        val y = b0 * x + z1[channel]
        z1[channel] = b1 * x - a1 * y + z2[channel]
        z2[channel] = b2 * x - a2 * y
        return y
    }

    /** Magnitude response in dB at [frequency], used to draw the curve and by tests. */
    fun responseDb(frequency: Double, sampleRate: Int): Double {
        val w = 2 * PI * frequency / sampleRate
        fun mag(c0: Double, c1: Double, c2: Double): Double {
            val re = c0 + c1 * cos(w) + c2 * cos(2 * w)
            val im = -(c1 * sin(w) + c2 * sin(2 * w))
            return sqrt(re * re + im * im)
        }
        return 20 * log10(mag(b0, b1, b2) / mag(1.0, a1, a2))
    }

    companion object {
        fun peaking(sampleRate: Int, frequency: Double, gainDb: Double, q: Double): Biquad {
            val a = 10.0.pow(gainDb / 40)
            val w = 2 * PI * frequency.coerceIn(10.0, sampleRate * 0.45) / sampleRate
            val alpha = sin(w) / (2 * q.coerceAtLeast(0.1))
            val a0 = 1 + alpha / a
            return Biquad((1 + alpha * a) / a0, -2 * cos(w) / a0, (1 - alpha * a) / a0, -2 * cos(w) / a0, (1 - alpha / a) / a0)
        }

        fun lowShelf(sampleRate: Int, frequency: Double, gainDb: Double): Biquad {
            val a = 10.0.pow(gainDb / 40)
            val w = 2 * PI * frequency / sampleRate
            val c = cos(w)
            val beta = 2 * sqrt(a) * sin(w) / 2 * sqrt(2.0)
            val a0 = (a + 1) + (a - 1) * c + beta
            return Biquad(
                a * ((a + 1) - (a - 1) * c + beta) / a0,
                2 * a * ((a - 1) - (a + 1) * c) / a0,
                a * ((a + 1) - (a - 1) * c - beta) / a0,
                -2 * ((a - 1) + (a + 1) * c) / a0,
                ((a + 1) + (a - 1) * c - beta) / a0,
            )
        }
    }
}

object EqPresets {
    val frequencies = floatArrayOf(60f, 170f, 310f, 600f, 1000f, 3000f, 6000f, 12000f, 16000f)
    val labels = listOf("60", "170", "310", "600", "1k", "3k", "6k", "12k", "16k")

    val builtIn: Map<String, List<Float>> = linkedMapOf(
        "Flat" to listOf(0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f),
        "Bass Lift" to listOf(6f, 5f, 3f, 1f, 0f, 0f, 0f, 0f, 0f),
        "Treble Lift" to listOf(0f, 0f, 0f, 0f, 0f, 2f, 4f, 5f, 6f),
        "Vocal" to listOf(-3f, -2f, 0f, 2f, 4f, 4f, 2f, 0f, -1f),
        "Rock" to listOf(5f, 3f, 1f, -1f, -2f, 1f, 3f, 4f, 4f),
        "Pop" to listOf(-1f, 1f, 3f, 4f, 3f, 0f, -1f, -1f, -1f),
        "Jazz" to listOf(3f, 2f, 1f, 2f, -1f, -1f, 0f, 2f, 3f),
        "Classical" to listOf(4f, 3f, 2f, 0f, -1f, -1f, 0f, 2f, 3f),
        "Electronic" to listOf(5f, 4f, 1f, 0f, -2f, 1f, 1f, 4f, 5f),
        "Hip-Hop" to listOf(6f, 5f, 2f, 1f, -1f, -1f, 1f, 2f, 3f),
        "Acoustic" to listOf(4f, 3f, 2f, 1f, 2f, 2f, 3f, 3f, 2f),
        "Late Night" to listOf(-4f, -2f, 0f, 2f, 3f, 2f, 0f, -2f, -3f),
        "Small Speaker" to listOf(-6f, 2f, 4f, 2f, 1f, 2f, 3f, 1f, 0f),
    )
}

/** Everything the processor needs, rebuilt whenever settings or the track change. */
data class DspConfig(
    val bands: List<Float> = emptyList(),
    val parametric: List<ParametricBand> = emptyList(),
    val bassDb: Float = 0f,
    val gainDb: Float = 0f,
    val balance: Float = 0f,
    val mono: Boolean = false,
) {
    val isNeutral: Boolean
        get() = bands.all { it == 0f } && parametric.isEmpty() && bassDb == 0f && gainDb == 0f && balance == 0f && !mono

    fun filters(sampleRate: Int): List<Biquad> = buildList {
        bands.forEachIndexed { i, gain ->
            val f = EqPresets.frequencies.getOrNull(i) ?: return@forEachIndexed
            if (gain != 0f && f < sampleRate * 0.45f) add(Biquad.peaking(sampleRate, f.toDouble(), gain.toDouble(), 1.2))
        }
        parametric.forEach { add(Biquad.peaking(sampleRate, it.frequency.toDouble(), it.gainDb.toDouble(), it.q.toDouble())) }
        if (bassDb != 0f) add(Biquad.lowShelf(sampleRate, 110.0, bassDb.toDouble()))
    }
}

fun dbToLinear(db: Float): Float = 10f.pow(db / 20f)

/** Soft knee above -1 dBFS so boosts never wrap around or hard clip. */
fun softClip(x: Double): Double {
    val knee = 0.89
    val magnitude = kotlin.math.abs(x)
    if (magnitude <= knee) return x
    val over = (magnitude - knee) / (1 - knee)
    return Math.copySign(knee + (1 - knee) * (over / (1 + over)), x)
}

/** Parses ReplayGain values such as "-6.48 dB". */
fun parseReplayGain(value: String): Float? =
    value.trim().removeSuffix("dB").removeSuffix("db").trim().toFloatOrNull()?.takeIf { it in -30f..30f }
