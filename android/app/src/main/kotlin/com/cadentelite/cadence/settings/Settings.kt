package com.cadentelite.cadence.settings

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

@Serializable enum class Material { FROST, CLEAR, SOLID, METAL, CERAMIC }
@Serializable enum class BgMode { ARTWORK, IMAGE, GRADIENT, SOLID }
@Serializable enum class FontChoice { SANS, LIGHT, CONDENSED, SERIF, MONO, CUSTOM }
@Serializable enum class NavStyle { FLOATING, DOCKED, MINIMAL }
@Serializable enum class PlayerLayout { IMMERSIVE, CARD, VINYL, MINIMAL, SPLIT }
@Serializable enum class ArtShape { ROUNDED, CIRCLE, SQUARE }
@Serializable enum class ProgressStyle { LINE, THICK, WAVE }
@Serializable enum class Ease { SMOOTH, LINEAR, SPRING, SNAPPY }
@Serializable enum class IconSet { ROUNDED, OUTLINED, SHARP, FILLED }
@Serializable enum class TileStyle { INK, GLASS, BARE }
@Serializable enum class GestureAction { NONE, PLAY_PAUSE, NEXT, PREVIOUS, FAVORITE, QUEUE, LYRICS, EQUALIZER, SHUFFLE, SEEK_FORWARD, SEEK_BACK, CLOSE, SLEEP_TIMER }
@Serializable enum class LyricsLayout { CENTER, LEFT, SPOTLIGHT, KARAOKE }
@Serializable enum class AmbientDesign { CLOCK, ARTWORK, TRACK, MARK, MONOLITH, ORBIT }
@Serializable enum class ReplayGainMode { OFF, TRACK, ALBUM }

@Serializable
data class Glass(
    val blur: Float = 0.6f,
    val opacity: Float = 0.55f,
    val reflection: Float = 0.5f,
    val border: Float = 0.7f,
    val highlight: Float = 0.5f,
    val depth: Float = 0.5f,
    val material: Material = Material.FROST,
)

@Serializable
data class Backdrop(
    val mode: BgMode = BgMode.ARTWORK,
    val imageUri: String = "",
    val color1: Long = 0, // 0 = take from theme
    val color2: Long = 0,
    val blur: Float = 0.7f,
    val saturation: Float = 1f,
    val contrast: Float = 1f,
    val darkness: Float = 0f,
    val opacity: Float = 0.55f,
    val tint: Long = 0xFF8E92B8,
    val tintStrength: Float = 0.08f,
    val vignette: Float = 0.25f,
    val gradient: Float = 0.5f,
)

@Serializable
data class Typo(
    val font: FontChoice = FontChoice.SANS,
    val customFontPath: String = "",
    val scale: Float = 1f,
    val weight: Int = 0, // -200..200 offset
    val lineSpacing: Float = 1f,
    val centerHeadings: Boolean = false,
)

@Serializable
data class Geometry(
    val corner: Float = 18f,
    val spacing: Float = 1f,
    val rowHeight: Float = 1f,
    val cardAspect: Float = 1.4f,
    val cardWidth: Float = 108f,
    val nav: NavStyle = NavStyle.FLOATING,
)

@Serializable
data class PlayerStyle(
    val layout: PlayerLayout = PlayerLayout.IMMERSIVE,
    val artShape: ArtShape = ArtShape.ROUNDED,
    val artSize: Float = 1f,
    val showAlbum: Boolean = false,
    val showSource: Boolean = false,
    val showWaveform: Boolean = true,
    val showShuffleRepeat: Boolean = true,
    val showLyricsButton: Boolean = true,
    val showFavorite: Boolean = true,
    val buttonScale: Float = 1f,
    val progress: ProgressStyle = ProgressStyle.LINE,
)

@Serializable
data class Motion(
    val reduce: Boolean = false,
    val speed: Float = 1f,
    val intensity: Float = 1f,
    val ease: Ease = Ease.SMOOTH,
    val screenTransitions: Boolean = true,
    val artworkFade: Boolean = true,
    val backgroundDrift: Boolean = false,
    val waveform: Boolean = true,
    val pressScale: Boolean = true,
    val vinylSpin: Boolean = true,
)

@Serializable
data class Gestures(
    val swipeLeft: GestureAction = GestureAction.NEXT,
    val swipeRight: GestureAction = GestureAction.PREVIOUS,
    val swipeUp: GestureAction = GestureAction.QUEUE,
    val swipeDown: GestureAction = GestureAction.CLOSE,
    val doubleTap: GestureAction = GestureAction.FAVORITE,
    val longPress: GestureAction = GestureAction.LYRICS,
)

@Serializable
data class Icons_(
    val set: IconSet = IconSet.ROUNDED,
    val size: Float = 1f,
    val tile: TileStyle = TileStyle.INK,
)

/** Which surfaces follow the theme when a new theme is applied. */
@Serializable
data class ApplyScope(
    val appIcon: Boolean = false,
    val player: Boolean = true,
    val widgets: Boolean = true,
    val notification: Boolean = true,
    val lyrics: Boolean = true,
    val navigation: Boolean = true,
    val systemBars: Boolean = true,
)

@Serializable
data class LyricsStyle(
    val layout: LyricsLayout = LyricsLayout.CENTER,
    val size: Float = 22f,
    val blackBackground: Boolean = false,
    val autoScroll: Boolean = true,
)

@Serializable
data class Ambient(
    val design: AmbientDesign = AmbientDesign.CLOCK,
    val showDate: Boolean = true,
    val showTrack: Boolean = true,
    val showArtist: Boolean = true,
    val showArtwork: Boolean = true,
    val showBattery: Boolean = true,
    val showProgress: Boolean = false,
    val monochrome: Boolean = true,
    val brightness: Float = 0.25f,
    val burnInShift: Boolean = true,
    val glow: Float = 0.4f,
    val overLockScreen: Boolean = false,
)

@Serializable
data class NotificationStyle(
    val favorite: Boolean = true,
    val shuffle: Boolean = true,
    val repeat: Boolean = false,
    val showAlbum: Boolean = true,
    val artwork: Boolean = true,
)

@Serializable
data class ParametricBand(val frequency: Float = 1000f, val gainDb: Float = 0f, val q: Float = 1f)

/** Everything that changes the sound. Saved per output device when [Audio.perOutput] is on. */
@Serializable
data class SoundProfile(
    val eqEnabled: Boolean = false,
    val preset: String = "Flat",
    val bands: List<Float> = List(9) { 0f },
    val parametric: List<ParametricBand> = emptyList(),
    val preampDb: Float = 0f,
    val bassBoost: Boolean = false,
    val bassDb: Float = 6f,
    val virtualizer: Boolean = false,
    val virtualizerStrength: Int = 600,
    val loudness: Boolean = false,
    val loudnessDb: Float = 4f,
)

@Serializable
data class Audio(
    val profile: SoundProfile = SoundProfile(),
    val perOutput: Boolean = false,
    val outputProfiles: Map<String, SoundProfile> = emptyMap(),
    val customPresets: Map<String, List<Float>> = emptyMap(),
    val replayGain: ReplayGainMode = ReplayGainMode.OFF,
    val crossfade: Boolean = false,
    val crossfadeSeconds: Int = 4,
    val speed: Float = 1f,
    val pitch: Float = 1f,
    val skipSilence: Boolean = false,
    val mono: Boolean = false,
    val balance: Float = 0f,
    val pauseOnUnplug: Boolean = true,
    val handleFocus: Boolean = true,
)

@Serializable
data class Privacy(
    val appLock: Boolean = false,
    val secureScreen: Boolean = false,
    val allowHttpServers: Boolean = false,
    val keepHistory: Boolean = true,
    val keepSearches: Boolean = true,
)

@Serializable enum class NetworkPolicy { NORMAL, SAVER, OFFLINE }

/**
 * A listening mode: only the non-null fields are applied, and the values they replace are
 * captured so that turning the mode off restores exactly what the user had.
 */
@Serializable
data class ModeSpec(
    val id: String,
    val name: String,
    val description: String = "",
    val themeId: String? = null,
    val playerLayout: PlayerLayout? = null,
    val navStyle: NavStyle? = null,
    val textScale: Float? = null,
    val buttonScale: Float? = null,
    val reduceMotion: Boolean? = null,
    val waveform: Boolean? = null,
    val blur: Float? = null,
    val background: BgMode? = null,
    val lyricsLayout: LyricsLayout? = null,
    val lyricsSize: Float? = null,
    val crossfade: Boolean? = null,
    val crossfadeSeconds: Int? = null,
    val speed: Float? = null,
    val skipSilence: Boolean? = null,
    val replayGain: ReplayGainMode? = null,
    val eqPreset: String? = null,
    val loudness: Boolean? = null,
    val network: NetworkPolicy? = null,
    val keepScreenOn: Boolean? = null,
    val keepHistory: Boolean? = null,
    /** One-shot behaviour when the user turns the mode on. */
    val sleepMinutes: Int? = null,
    val openRoute: String? = null,
    val playback: String? = null,
    /** Exact sound settings, so turning a mode off restores custom equalizer curves too. */
    val savedProfile: SoundProfile? = null,
)

/** Switches to [modeId] between two hours of the day. Only used when the user enables automatic modes. */
@Serializable
data class AutoRule(val modeId: String, val fromHour: Int, val toHour: Int)

@Serializable
data class Settings(
    val themeId: String = "liquid_silver",
    val glass: Glass = Glass(),
    val backdrop: Backdrop = Backdrop(),
    val typo: Typo = Typo(),
    val geometry: Geometry = Geometry(),
    val player: PlayerStyle = PlayerStyle(),
    val motion: Motion = Motion(),
    val gestures: Gestures = Gestures(),
    val icons: Icons_ = Icons_(),
    val scope: ApplyScope = ApplyScope(),
    val lyrics: LyricsStyle = LyricsStyle(),
    val ambient: Ambient = Ambient(),
    val notification: NotificationStyle = NotificationStyle(),
    val audio: Audio = Audio(),
    val privacy: Privacy = Privacy(),
    val customThemes: List<ThemeSpec> = emptyList(),
    /** Theme id used by surfaces that did not follow the last theme change. */
    val widgetThemeId: String = "",
    val lyricsOffsets: Map<String, Long> = emptyMap(),
    val recentSearches: List<String> = emptyList(),
    val backgroundPresets: Map<String, Backdrop> = emptyMap(),
    val appIcon: String = "default",
    val onboarded: Boolean = false,
    /** Non-destructive metadata corrections: mediaId -> [title, artist]. */
    val tagFixes: Map<String, List<String>> = emptyMap(),
    /** "target:gesture" -> action id. Missing keys use the engine defaults. */
    val gestureMap: Map<String, String> = emptyMap(),
    val modeId: String = "",
    val modeBase: ModeSpec? = null,
    val customModes: List<ModeSpec> = emptyList(),
    val autoModes: Boolean = false,
    val autoRules: List<AutoRule> = emptyList(),
    val network: NetworkPolicy = NetworkPolicy.NORMAL,
    val keepScreenOn: Boolean = false,
    val cloudUrl: String = "",
    val allowDeviceCommands: Boolean = false,
    val home: HomeLayout = HomeLayout(),
    val savedHomeLayouts: Map<String, HomeLayout> = emptyMap(),
    /** Newest first. Only title and artist are kept; recorded audio is never stored. */
    val recognitions: List<Recognized> = emptyList(),
)

@Serializable
data class Recognized(val title: String, val artist: String, val album: String = "", val link: String = "", val at: Long = 0)

val CadenceJson = Json { ignoreUnknownKeys = true; encodeDefaults = true; coerceInputValues = true }

/** Single source of truth for customization. Synchronous so services and widgets can read it. */
class SettingsStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("cadence_look", Context.MODE_PRIVATE)
    private val state = MutableStateFlow(load())
    val flow: StateFlow<Settings> = state
    val value: Settings get() = state.value

    private fun load(): Settings = prefs.getString(KEY, null)?.let { decode(it) } ?: Settings()

    @Synchronized
    fun update(change: (Settings) -> Settings) {
        val next = change(state.value)
        if (next == state.value) return
        state.value = next
        prefs.edit().putString(KEY, CadenceJson.encodeToString(next)).apply()
    }

    fun reset() = update { Settings(onboarded = it.onboarded, customThemes = it.customThemes) }

    fun export(): String = CadenceJson.encodeToString(state.value)

    fun decode(raw: String): Settings? = runCatching { CadenceJson.decodeFromString<Settings>(raw) }.getOrNull()

    private companion object { const val KEY = "settings" }
}
