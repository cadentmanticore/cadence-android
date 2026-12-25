package com.cadentelite.cadence.audio

import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.BaseAudioProcessor
import androidx.media3.common.util.UnstableApi
import java.nio.ByteBuffer
import kotlin.math.sqrt
import kotlinx.coroutines.flow.MutableStateFlow

/** Recent loudness samples (0..1) of what is actually being played, for the waveform display. */
object AudioLevels {
    val levels = MutableStateFlow(FloatArray(48))

    fun push(value: Float) {
        val previous = levels.value
        val next = FloatArray(previous.size)
        previous.copyInto(next, 0, 1)
        next[next.lastIndex] = value
        levels.value = next
    }
}

@UnstableApi
class CadenceAudioProcessor(private val publishLevels: Boolean = true) : BaseAudioProcessor() {
    @Volatile private var config = DspConfig()
    @Volatile private var dirty = true
    private var filters: Array<Biquad> = emptyArray()
    private var framesSinceLevel = 0
    private var sum = 0.0

    fun apply(next: DspConfig) {
        if (next != config) {
            config = next
            dirty = true
        }
    }

    override fun onConfigure(inputAudioFormat: AudioProcessor.AudioFormat): AudioProcessor.AudioFormat {
        if (inputAudioFormat.encoding != C.ENCODING_PCM_16BIT || inputAudioFormat.channelCount > 8) {
            return AudioProcessor.AudioFormat.NOT_SET // passthrough for formats we don't process
        }
        dirty = true
        return inputAudioFormat
    }

    override fun queueInput(inputBuffer: ByteBuffer) {
        val size = inputBuffer.remaining()
        if (size == 0) return
        val output = replaceOutputBuffer(size)
        val channels = inputAudioFormat.channelCount
        val rate = inputAudioFormat.sampleRate
        val current = config
        if (dirty) {
            filters = current.filters(rate).toTypedArray()
            dirty = false
        }
        val neutral = current.isNeutral
        val gain = dbToLinear(current.gainDb).toDouble()
        val left = gain * (1.0 - current.balance.coerceAtLeast(0f))
        val right = gain * (1.0 + current.balance.coerceAtMost(0f))
        val frame = DoubleArray(channels)
        val window = rate / 20
        while (inputBuffer.remaining() >= 2 * channels) {
            for (c in 0 until channels) frame[c] = inputBuffer.short / 32768.0
            if (!neutral) {
                if (current.mono && channels == 2) {
                    val mid = (frame[0] + frame[1]) / 2
                    frame[0] = mid
                    frame[1] = mid
                }
                for (c in 0 until channels) {
                    var x = frame[c]
                    for (filter in filters) x = filter.process(x, c)
                    x *= if (channels == 2) (if (c == 0) left else right) else gain
                    frame[c] = softClip(x)
                }
            }
            for (c in 0 until channels) output.putShort((frame[c] * 32767.0).toInt().coerceIn(-32768, 32767).toShort())
            if (publishLevels) {
                sum += frame[0] * frame[0]
                if (++framesSinceLevel >= window) {
                    AudioLevels.push((sqrt(sum / framesSinceLevel) * 3.2).toFloat().coerceIn(0f, 1f))
                    framesSinceLevel = 0
                    sum = 0.0
                }
            }
        }
        output.flip()
    }

    override fun onFlush() {
        dirty = true // drop filter state on seek
    }
}
