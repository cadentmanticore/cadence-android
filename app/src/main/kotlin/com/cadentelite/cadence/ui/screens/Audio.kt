package com.cadentelite.cadence.ui.screens

import android.content.Context
import android.content.Intent
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.media.Spatializer
import android.media.audiofx.AudioEffect
import android.os.Build
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.Switch
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size as GeometrySize
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.unit.dp
import com.cadentelite.cadence.audio.DspConfig
import com.cadentelite.cadence.audio.EqPresets
import com.cadentelite.cadence.settings.Audio
import com.cadentelite.cadence.settings.ParametricBand
import com.cadentelite.cadence.settings.ReplayGainMode
import com.cadentelite.cadence.ui.*

@Composable
private fun BandSlider(value: Float, label: String, modifier: Modifier, onChange: (Float) -> Unit) {
    val ui = LocalUi.current
    val change by rememberUpdatedState(onChange)
    fun fromY(y: Float, height: Int) = ((0.5f - y / height) * 24f).coerceIn(-12f, 12f).let { (it * 2).toInt() / 2f }
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Canvas(
            Modifier.fillMaxWidth().height(170.dp)
                .semantics {
                    contentDescription = "$label hertz band"
                    progressBarRangeInfo = ProgressBarRangeInfo(value, -12f..12f, 47)
                    setProgress { change(it.coerceIn(-12f, 12f)); true }
                }
                .pointerInput(Unit) { detectTapGestures { change(fromY(it.y, size.height)) } }
                .pointerInput(Unit) { detectVerticalDragGestures { event, _ -> change(fromY(event.position.y, size.height)) } },
        ) {
            val x = size.width / 2
            val y = size.height * (0.5f - value / 24f)
            drawRoundRect(ui.text.copy(0.2f), Offset(x - 2.dp.toPx(), 0f), GeometrySize(4.dp.toPx(), size.height), CornerRadius(4f))
            drawRoundRect(ui.accent, Offset(x - 2.dp.toPx(), y), GeometrySize(4.dp.toPx(), size.height - y), CornerRadius(4f))
            drawCircle(ui.accent, 9.dp.toPx(), Offset(x, y))
            drawCircle(ui.onAccent, 4.dp.toPx(), Offset(x, y))
        }
        T(label, Size.CAPTION, lines = 1)
    }
}

/** The actual frequency response of the filters currently configured. */
@Composable
private fun ResponseCurve(config: DspConfig) {
    val ui = LocalUi.current
    Canvas(Modifier.fillMaxWidth().height(70.dp).semantics { contentDescription = "Frequency response curve" }) {
        val filters = config.filters(48000)
        drawLine(ui.text.copy(0.15f), Offset(0f, size.height / 2), Offset(size.width, size.height / 2))
        val path = Path()
        for (i in 0..120) {
            val f = 20.0 * Math.pow(1000.0, i / 120.0)
            val db = filters.sumOf { it.responseDb(f, 48000) }.coerceIn(-18.0, 18.0)
            val x = size.width * i / 120f
            val y = (size.height / 2 - db / 18 * size.height / 2).toFloat()
            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        drawPath(path, ui.accent, style = Stroke(2.dp.toPx()))
    }
}

@Composable
fun EqualizerScreen() {
    val app = LocalApp.current
    val nav = LocalNav.current
    val ui = LocalUi.current
    val audio = ui.s.audio
    val output by app.output.collectAsState()
    val profile = app.profileFor(ui.s, output)
    var presets by remember { mutableStateOf(false) }
    var naming by remember { mutableStateOf(false) }
    var band by remember { mutableStateOf<Int?>(null) }
    val allPresets = EqPresets.builtIn + audio.customPresets
    fun setAudio(change: (Audio) -> Audio) = app.settings.update { it.copy(audio = change(it.audio)) }
    val virtualizerAvailable = remember { runCatching { AudioEffect.queryEffects().any { it.type == AudioEffect.EFFECT_TYPE_VIRTUALIZER } }.getOrDefault(false) }
    val loudnessAvailable = remember { runCatching { AudioEffect.queryEffects().any { it.type == AudioEffect.EFFECT_TYPE_LOUDNESS_ENHANCER } }.getOrDefault(false) }

    Page("Equalizer", actions = {
        Switch(profile.eqEnabled, { on -> app.updateProfile { it.copy(eqEnabled = on) } }, Modifier.semantics { contentDescription = "Equalizer" })
    }) {
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Chip("${profile.preset}  ▾", false) { presets = true }
                Chip("Save preset", false) { naming = true }
            }
            T(if (audio.perOutput) "Editing the profile for: $output" else "Output: $output", Size.CAPTION, Modifier.padding(top = 6.dp), color = ui.muted)
        }
        item {
            Panel {
                Row(Modifier.fillMaxWidth()) {
                    profile.bands.forEachIndexed { i, value ->
                        BandSlider(value, EqPresets.labels[i], Modifier.weight(1f)) { v ->
                            app.updateProfile { p -> p.copy(eqEnabled = true, preset = "Custom", bands = p.bands.toMutableList().also { it[i] = v }) }
                        }
                    }
                }
                ResponseCurve(
                    DspConfig(
                        bands = if (profile.eqEnabled) profile.bands else emptyList(),
                        parametric = if (profile.eqEnabled) profile.parametric else emptyList(),
                        bassDb = if (profile.bassBoost) profile.bassDb else 0f,
                    ),
                )
                SliderRow("Preamp", profile.preampDb, -12f..6f, { "%+.1f dB".format(it) }) { v -> app.updateProfile { it.copy(preampDb = v) } }
            }
        }
        item {
            Panel {
                SwitchRow("Bass Boost", profile.bassBoost, "Low shelf at 110 Hz") { on -> app.updateProfile { it.copy(bassBoost = on) } }
                if (profile.bassBoost) SliderRow("Bass amount", profile.bassDb, 1f..12f, { "%.0f dB".format(it) }) { v -> app.updateProfile { it.copy(bassDb = v) } }
                SwitchRow("Virtualizer", profile.virtualizer, if (virtualizerAvailable) "Device effect, mainly audible on headphones" else "Not provided by this device") { on -> app.updateProfile { it.copy(virtualizer = on) } }
                if (profile.virtualizer) SliderRow("Width", profile.virtualizerStrength.toFloat(), 0f..1000f, { "${(it / 10).toInt()}%" }) { v -> app.updateProfile { it.copy(virtualizerStrength = v.toInt()) } }
                SwitchRow("Loudness", profile.loudness, if (loudnessAvailable) "Device loudness enhancer" else "Not provided by this device") { on -> app.updateProfile { it.copy(loudness = on) } }
                if (profile.loudness) SliderRow("Loudness gain", profile.loudnessDb, 1f..10f, { "%.0f dB".format(it) }) { v -> app.updateProfile { it.copy(loudnessDb = v) } }
                SwitchRow("ReplayGain", audio.replayGain != ReplayGainMode.OFF, "Uses gain tags stored in your files") { on -> setAudio { it.copy(replayGain = if (on) ReplayGainMode.TRACK else ReplayGainMode.OFF) } }
                if (audio.replayGain != ReplayGainMode.OFF) ChoiceRow("ReplayGain mode", listOf(ReplayGainMode.TRACK, ReplayGainMode.ALBUM), audio.replayGain) { m -> setAudio { it.copy(replayGain = m) } }
                SwitchRow("Crossfade", audio.crossfade, "Overlaps the end of one track with the next") { on -> setAudio { it.copy(crossfade = on) } }
                if (audio.crossfade) SliderRow("Crossfade length", audio.crossfadeSeconds.toFloat(), 1f..12f, { "${it.toInt()} s" }) { v -> setAudio { it.copy(crossfadeSeconds = v.toInt()) } }
                SwitchRow("Gapless Playback", !audio.crossfade, "On whenever crossfade is off") { on -> setAudio { it.copy(crossfade = !on) } }
            }
        }
        item { SectionHeader("Parametric bands", if (profile.parametric.size < 8) "Add" else null) { app.updateProfile { it.copy(eqEnabled = true, parametric = it.parametric + ParametricBand()) } } }
        itemsIndexed(profile.parametric) { i, p ->
            Row2("${p.frequency.toInt()} Hz · %+.1f dB · Q %.1f".format(p.gainDb, p.q), "Tap to edit", onClick = { band = i }, trailing = {
                CircleButton(Glyph.Close, "Delete band", size = 32) { app.updateProfile { it.copy(parametric = it.parametric.filterIndexed { n, _ -> n != i }) } }
            })
        }
        item { Row2("More playback settings", "Speed, pitch, balance, focus, per-output profiles", leading = { IconTile(Glyph.Speed, 34) }, onClick = { nav.go("playback") }) }
    }

    if (presets) ChooseDialog(
        "Presets",
        allPresets.map { (name, values) -> name to { app.updateProfile { it.copy(eqEnabled = true, preset = name, bands = values) } } } +
            audio.customPresets.keys.map { name -> "Delete “$name”" to { setAudio { it.copy(customPresets = it.customPresets - name) } } },
    ) { presets = false }
    if (naming) FormDialog("Save preset", listOf(Field("Name")), "Save", onDismiss = { naming = false }) { v ->
        val name = v[0].trim()
        if (name.isNotEmpty() && name !in EqPresets.builtIn) {
            setAudio { it.copy(customPresets = it.customPresets + (name to profile.bands)) }
            app.updateProfile { it.copy(preset = name) }
        }
    }
    band?.let { index ->
        val p = profile.parametric.getOrNull(index) ?: return@let
        FormDialog(
            "Parametric band",
            listOf(Field("Frequency (20–20000 Hz)", p.frequency.toInt().toString()), Field("Gain (-12 to 12 dB)", p.gainDb.toString()), Field("Q (0.2–10)", p.q.toString())),
            "Apply", onDismiss = { band = null },
        ) { v ->
            val next = ParametricBand(
                (v[0].toFloatOrNull() ?: p.frequency).coerceIn(20f, 20000f),
                (v[1].toFloatOrNull() ?: p.gainDb).coerceIn(-12f, 12f),
                (v[2].toFloatOrNull() ?: p.q).coerceIn(0.2f, 10f),
            )
            app.updateProfile { it.copy(parametric = it.parametric.toMutableList().also { list -> list[index] = next }) }
        }
    }
}

@Composable
fun PlaybackScreen() {
    val app = LocalApp.current
    val nav = LocalNav.current
    val ui = LocalUi.current
    val context = LocalContext.current
    val audio = ui.s.audio
    var sleep by remember { mutableStateOf(false) }
    val sleepAt by app.sleepAt.collectAsState()
    val manager = context.getSystemService(AudioManager::class.java)
    var volume by remember { mutableStateOf(manager.getStreamVolume(AudioManager.STREAM_MUSIC).toFloat()) }
    fun set(change: (Audio) -> Audio) = app.settings.update { it.copy(audio = change(it.audio)) }

    Page("Playback & Audio") {
        item { Row2("Equalizer & effects", "EQ, bass, virtualizer, ReplayGain, crossfade", leading = { IconTile(Glyph.Equalizer) }, onClick = { nav.go("equalizer") }) }
        item { Row2("Audio output & diagnostics", "Devices, sample rates, spatial audio", leading = { IconTile(Glyph.Output) }, onClick = { nav.go("output") }) }
        item {
            Row2(
                "Sleep timer", when { sleepAt == null -> "Off"; sleepAt == -1L -> "Pauses after this track"; else -> "Pauses in ${((sleepAt!! - android.os.SystemClock.elapsedRealtime()) / 60_000 + 1)} min" },
                leading = { IconTile(Glyph.Timer) }, onClick = { sleep = true },
            )
        }
        item {
            Panel {
                SliderRow("Media volume", volume, 0f..manager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).toFloat(), { "${it.toInt()}" }) {
                    volume = it
                    manager.setStreamVolume(AudioManager.STREAM_MUSIC, it.toInt(), 0)
                }
                SliderRow("Playback speed", audio.speed, 0.5f..2f, { "%.2f×".format(it) }) { v -> set { it.copy(speed = (v * 20).toInt() / 20f) } }
                SliderRow("Pitch", audio.pitch, 0.5f..1.5f, { "%.2f×".format(it) }) { v -> set { it.copy(pitch = (v * 20).toInt() / 20f) } }
                SliderRow("Balance", audio.balance, -1f..1f, { if (it == 0f) "Centre" else "${(kotlin.math.abs(it) * 100).toInt()}% ${if (it < 0) "L" else "R"}" }) { v ->
                    set { it.copy(balance = if (kotlin.math.abs(v) < 0.06f) 0f else v) }
                }
                Chip("Reset speed, pitch and balance", false) { set { it.copy(speed = 1f, pitch = 1f, balance = 0f) } }
            }
        }
        item {
            Panel {
                SwitchRow("Mono audio", audio.mono) { v -> set { it.copy(mono = v) } }
                SwitchRow("Skip silence", audio.skipSilence) { v -> set { it.copy(skipSilence = v) } }
                SwitchRow("Pause when headphones disconnect", audio.pauseOnUnplug) { v -> set { it.copy(pauseOnUnplug = v) } }
                SwitchRow("Respect audio focus", audio.handleFocus, "Pause or duck for calls and other apps") { v -> set { it.copy(handleFocus = v) } }
                SwitchRow("Separate sound per output", audio.perOutput, "Speaker, wired, Bluetooth and USB keep their own EQ") { v -> set { it.copy(perOutput = v) } }
            }
        }
        item { T("Headset and Bluetooth buttons control playback through the media session. Streaming quality is set by each provider; Cadence plays the source stream without re-encoding.", Size.CAPTION, color = ui.muted) }
    }
    if (sleep) SleepDialog { sleep = false }
}

private fun deviceName(type: Int) = when (type) {
    AudioDeviceInfo.TYPE_BUILTIN_SPEAKER -> "Built-in speaker"
    AudioDeviceInfo.TYPE_BUILTIN_EARPIECE -> "Earpiece"
    AudioDeviceInfo.TYPE_WIRED_HEADPHONES, AudioDeviceInfo.TYPE_WIRED_HEADSET -> "Wired headphones"
    AudioDeviceInfo.TYPE_BLUETOOTH_A2DP -> "Bluetooth"
    AudioDeviceInfo.TYPE_USB_DEVICE, AudioDeviceInfo.TYPE_USB_HEADSET -> "USB audio"
    AudioDeviceInfo.TYPE_HDMI -> "HDMI"
    else -> null
}

/** Opens the system's output picker, falling back to Bluetooth settings. */
fun openOutputSwitcher(context: Context) {
    if (Build.VERSION.SDK_INT >= 31) {
        val panel = Intent("com.android.systemui.action.LAUNCH_MEDIA_OUTPUT_DIALOG")
            .setPackage("com.android.systemui").putExtra("package_name", context.packageName)
        context.sendBroadcast(panel)
    } else if (Build.VERSION.SDK_INT >= 29) {
        runCatching { context.startActivity(Intent("com.android.settings.panel.action.MEDIA_OUTPUT").putExtra("com.android.settings.panel.extra.PACKAGE_NAME", context.packageName)) }
    } else {
        context.startActivity(Intent(android.provider.Settings.ACTION_BLUETOOTH_SETTINGS))
    }
}

@Composable
fun OutputScreen() {
    val app = LocalApp.current
    val context = LocalContext.current
    val output by app.output.collectAsState()
    val now by app.player.state.collectAsState()
    val manager = context.getSystemService(AudioManager::class.java)
    val devices = manager.getDevices(AudioManager.GET_DEVICES_OUTPUTS).filter { deviceName(it.type) != null }
    val spatial = if (Build.VERSION.SDK_INT >= 32) {
        val s: Spatializer = manager.spatializer
        when {
            s.immersiveAudioLevel == Spatializer.SPATIALIZER_IMMERSIVE_LEVEL_NONE -> "Not supported by this device"
            s.isEnabled && s.isAvailable -> "Active for compatible multichannel audio"
            else -> "Supported; turn it on in system sound settings"
        }
    } else "Requires Android 12L or newer"

    Page("Audio Output") {
        item { Chip("Choose output device", true, glyph = Glyph.Output) { openOutputSwitcher(context) } }
        item { SectionHeader("Connected · active route: $output") }
        itemsIndexed(devices) { _, d ->
            Row2(deviceName(d.type)!!, "${d.productName} · ${d.sampleRates.maxOrNull()?.let { "up to ${it / 1000} kHz" } ?: "rate not reported"}", leading = { IconTile(Glyph.Output, 34) })
        }
        item {
            Panel {
                T("Diagnostics", Size.HEADING)
                val info = listOf(
                    "Native sample rate" to "${manager.getProperty(AudioManager.PROPERTY_OUTPUT_SAMPLE_RATE)} Hz",
                    "Frames per buffer" to "${manager.getProperty(AudioManager.PROPERTY_OUTPUT_FRAMES_PER_BUFFER)}",
                    "Spatial audio" to spatial,
                    "Current source" to (now.track?.source ?: "none"),
                    "Android" to "${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})",
                )
                info.forEach { (k, v) -> Row2(k, v, card = false) }
            }
        }
        item { T("Casting: use the system output picker for Bluetooth and system-supported speakers. Google Cast is not built in.", Size.CAPTION, color = LocalUi.current.muted) }
    }
}
