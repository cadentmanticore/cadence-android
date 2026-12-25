package com.cadentelite.cadence.modes

import com.cadentelite.cadence.audio.EqPresets
import com.cadentelite.cadence.settings.*

/** Twenty built-in modes plus user-created ones. Pure functions so they can be unit tested. */
object ListeningModes {
    val builtIn: List<ModeSpec> = listOf(
        ModeSpec("focus", "Focus", "Minimal player, no motion, vocals sit back.", playerLayout = PlayerLayout.MINIMAL, reduceMotion = true, waveform = false, eqPreset = "Flat", crossfade = true, crossfadeSeconds = 3),
        ModeSpec("study", "Study", "Long gentle transitions and a 45 minute session timer.", playerLayout = PlayerLayout.CARD, reduceMotion = true, eqPreset = "Classical", crossfade = true, crossfadeSeconds = 6, sleepMinutes = 45),
        ModeSpec("relax", "Relax", "Soft sound, wave progress, slow blends.", themeId = "aurora", crossfade = true, crossfadeSeconds = 8, eqPreset = "Acoustic", blur = 0.8f),
        ModeSpec("sleep", "Sleep", "Pure black, quieter treble, stops after 30 minutes.", themeId = "pure_black", eqPreset = "Late Night", reduceMotion = true, waveform = false, sleepMinutes = 30, crossfade = true, crossfadeSeconds = 10),
        ModeSpec("work", "Work", "Docked navigation and even loudness between tracks.", navStyle = NavStyle.DOCKED, replayGain = ReplayGainMode.TRACK, playerLayout = PlayerLayout.CARD, eqPreset = "Flat"),
        ModeSpec("workout", "Workout", "Bass forward, loud, large controls, shuffled.", themeId = "carbon", eqPreset = "Hip-Hop", loudness = true, buttonScale = 1.3f, skipSilence = true, playback = "shuffle"),
        ModeSpec("travel", "Travel", "Saves data and battery while you move.", network = NetworkPolicy.SAVER, blur = 0f, reduceMotion = true, loudness = true),
        ModeSpec("ambient", "Ambient", "Artwork floods the screen and tracks melt together.", background = BgMode.ARTWORK, blur = 1f, crossfade = true, crossfadeSeconds = 12, playerLayout = PlayerLayout.IMMERSIVE, waveform = true),
        ModeSpec("minimal", "Minimal", "Flat background, minimal player and navigation.", background = BgMode.SOLID, playerLayout = PlayerLayout.MINIMAL, navStyle = NavStyle.MINIMAL, blur = 0f, waveform = false),
        ModeSpec("immersive", "Immersive", "Full-screen player, screen stays awake.", playerLayout = PlayerLayout.IMMERSIVE, background = BgMode.ARTWORK, keepScreenOn = true, openRoute = "player"),
        ModeSpec("party", "Party", "Loud, bright, shuffled, screen awake.", themeId = "violet_haze", eqPreset = "Electronic", loudness = true, crossfade = true, crossfadeSeconds = 5, keepScreenOn = true, playback = "shuffle"),
        ModeSpec("discovery", "Discovery", "Opens search and goes fully online.", network = NetworkPolicy.NORMAL, openRoute = "search", playback = "shuffle"),
        ModeSpec("lyrics", "Lyrics first", "Opens large spotlight lyrics and keeps the screen on.", lyricsLayout = LyricsLayout.SPOTLIGHT, lyricsSize = 30f, keepScreenOn = true, openRoute = "lyrics"),
        ModeSpec("artwork", "Artwork first", "Turntable presentation of the cover.", playerLayout = PlayerLayout.VINYL, background = BgMode.ARTWORK, waveform = false, openRoute = "player"),
        ModeSpec("audiophile", "Audiophile", "No EQ, crossfade or speed change; album gain only.", eqPreset = "", loudness = false, crossfade = false, speed = 1f, skipSilence = false, replayGain = ReplayGainMode.ALBUM),
        ModeSpec("offline", "Offline", "Blocks search, lyrics and artwork requests; use local files and downloads.", network = NetworkPolicy.OFFLINE, openRoute = "library"),
        ModeSpec("lowdata", "Low data", "Skips lyrics, preview and artwork lookups.", network = NetworkPolicy.SAVER),
        ModeSpec("battery", "Battery saver", "No blur, motion or waveform; screen may sleep.", themeId = "pure_black", blur = 0f, reduceMotion = true, waveform = false, background = BgMode.SOLID, keepScreenOn = false),
        ModeSpec("driving", "Driving", "Very large controls and text, no motion.", buttonScale = 1.45f, textScale = 1.2f, reduceMotion = true, playerLayout = PlayerLayout.CARD, keepScreenOn = true, openRoute = "player"),
        ModeSpec("night", "Night", "Dark theme and softened extremes.", themeId = "midnight_glass", eqPreset = "Late Night", waveform = false),
        ModeSpec("podcast", "Spoken word", "Faster speech, silence trimmed, vocal EQ.", speed = 1.25f, skipSilence = true, eqPreset = "Vocal", crossfade = false, keepHistory = false),
    )

    fun all(s: Settings): List<ModeSpec> = builtIn + s.customModes

    /** Current values of exactly the fields that [mask] would change. */
    fun capture(s: Settings, mask: ModeSpec, id: String = "base", name: String = "Base"): ModeSpec {
        fun <T> keep(wanted: Any?, value: T): T? = if (wanted != null) value else null
        return ModeSpec(
            id = id, name = name,
            themeId = keep(mask.themeId, s.themeId),
            playerLayout = keep(mask.playerLayout, s.player.layout),
            navStyle = keep(mask.navStyle, s.geometry.nav),
            textScale = keep(mask.textScale, s.typo.scale),
            buttonScale = keep(mask.buttonScale, s.player.buttonScale),
            reduceMotion = keep(mask.reduceMotion, s.motion.reduce),
            waveform = keep(mask.waveform, s.motion.waveform),
            blur = keep(mask.blur, s.glass.blur),
            background = keep(mask.background, s.backdrop.mode),
            lyricsLayout = keep(mask.lyricsLayout, s.lyrics.layout),
            lyricsSize = keep(mask.lyricsSize, s.lyrics.size),
            crossfade = keep(mask.crossfade, s.audio.crossfade),
            crossfadeSeconds = keep(mask.crossfadeSeconds, s.audio.crossfadeSeconds),
            speed = keep(mask.speed, s.audio.speed),
            skipSilence = keep(mask.skipSilence, s.audio.skipSilence),
            replayGain = keep(mask.replayGain, s.audio.replayGain),
            savedProfile = if (mask.eqPreset != null || mask.loudness != null || mask.savedProfile != null) s.audio.profile else null,
            network = keep(mask.network, s.network),
            keepScreenOn = keep(mask.keepScreenOn, s.keepScreenOn),
            keepHistory = keep(mask.keepHistory, s.privacy.keepHistory),
        )
    }

    /** Snapshot of the whole current look and sound, for "save as my mode". */
    fun snapshot(s: Settings, id: String, name: String): ModeSpec =
        capture(s, builtIn.fold(ModeSpec("m", "m")) { mask, m -> overlay(mask, m) }, id, name)
            .copy(description = "Saved from your current settings.")

    private fun overlay(a: ModeSpec, b: ModeSpec) = ModeSpec(
        "m", "m", "", b.themeId ?: a.themeId, b.playerLayout ?: a.playerLayout, b.navStyle ?: a.navStyle,
        b.textScale ?: a.textScale, b.buttonScale ?: a.buttonScale, b.reduceMotion ?: a.reduceMotion,
        b.waveform ?: a.waveform, b.blur ?: a.blur, b.background ?: a.background, b.lyricsLayout ?: a.lyricsLayout,
        b.lyricsSize ?: a.lyricsSize, b.crossfade ?: a.crossfade, b.crossfadeSeconds ?: a.crossfadeSeconds,
        b.speed ?: a.speed, b.skipSilence ?: a.skipSilence, b.replayGain ?: a.replayGain, b.eqPreset ?: a.eqPreset,
        b.loudness ?: a.loudness, b.network ?: a.network, b.keepScreenOn ?: a.keepScreenOn, b.keepHistory ?: a.keepHistory,
        savedProfile = b.savedProfile ?: a.savedProfile,
    )

    /** Writes the non-null fields of [m] into [s]. An empty [ModeSpec.eqPreset] switches the EQ off. */
    fun write(s: Settings, m: ModeSpec): Settings {
        // A mode changes the palette only, so the user's geometry and type survive.
        var out = if (m.themeId != null) s.copy(themeId = m.themeId) else s
        val profile = out.audio.profile
        val bands = m.eqPreset?.let { EqPresets.builtIn[it] ?: out.audio.customPresets[it] }
        out = out.copy(
            player = out.player.copy(layout = m.playerLayout ?: out.player.layout, buttonScale = m.buttonScale ?: out.player.buttonScale),
            geometry = out.geometry.copy(nav = m.navStyle ?: out.geometry.nav),
            typo = out.typo.copy(scale = m.textScale ?: out.typo.scale),
            motion = out.motion.copy(reduce = m.reduceMotion ?: out.motion.reduce, waveform = m.waveform ?: out.motion.waveform),
            glass = out.glass.copy(blur = m.blur ?: out.glass.blur),
            backdrop = out.backdrop.copy(mode = m.background ?: out.backdrop.mode),
            lyrics = out.lyrics.copy(layout = m.lyricsLayout ?: out.lyrics.layout, size = m.lyricsSize ?: out.lyrics.size),
            audio = out.audio.copy(
                crossfade = m.crossfade ?: out.audio.crossfade,
                crossfadeSeconds = m.crossfadeSeconds ?: out.audio.crossfadeSeconds,
                speed = m.speed ?: out.audio.speed,
                skipSilence = m.skipSilence ?: out.audio.skipSilence,
                replayGain = m.replayGain ?: out.audio.replayGain,
                profile = m.savedProfile ?: profile.copy(
                    eqEnabled = if (m.eqPreset == null) profile.eqEnabled else bands != null,
                    preset = if (bands != null) m.eqPreset!! else profile.preset,
                    bands = bands ?: profile.bands,
                    loudness = m.loudness ?: profile.loudness,
                ),
            ),
            network = m.network ?: out.network,
            keepScreenOn = m.keepScreenOn ?: out.keepScreenOn,
            privacy = out.privacy.copy(keepHistory = m.keepHistory ?: out.privacy.keepHistory),
        )
        return out
    }

    /** Turns the active mode off, restoring what it replaced. */
    fun clear(s: Settings): Settings {
        val base = s.modeBase ?: return s.copy(modeId = "")
        return write(s, base).copy(modeId = "", modeBase = null)
    }

    fun activate(s: Settings, id: String): Settings {
        val mode = all(s).firstOrNull { it.id == id } ?: return s
        val restored = clear(s)
        val base = capture(restored, mode)
        return write(restored, mode).copy(modeId = id, modeBase = base)
    }

    /** The mode an automatic rule asks for at [hour], or null. Windows may wrap past midnight. */
    fun ruleAt(rules: List<AutoRule>, hour: Int): String? = rules.firstOrNull {
        if (it.fromHour <= it.toHour) hour >= it.fromHour && hour < it.toHour else hour >= it.fromHour || hour < it.toHour
    }?.modeId
}
