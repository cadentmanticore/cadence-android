// FILE: app/src/main/kotlin/com/cadentelite/cadence/data/local/datastore/SettingsDataStore.kt
// PURPOSE: Persists Cadence appearance preferences and opt-in Discovery & Sources settings without changing existing C10 keys or defaults.

package com.cadentelite.cadence.data.local.datastore

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

enum class ThemeMode { SYSTEM, LIGHT, DARK }
enum class AccentPreset { MONOCHROME, GOLD, ICE, VIOLET, DANGER, SUCCESS, CUSTOM }
enum class ToneMatchIntensity { OFF, SUBTLE, NORMAL }
enum class DensityOption { COMFORTABLE, COMPACT }
enum class AnimationIntensity { NORMAL, SUBTLE, NONE }
enum class GlassIntensity { OFF, SUBTLE, BALANCED, EXPRESSIVE }
enum class LogoVariant { HYBRID, GEOMETRIC, CELESTIAL }

data class GlassSettings(
    val enabled: Boolean = true,
    val adaptive: Boolean = true,
    val intensity: GlassIntensity = GlassIntensity.BALANCED
)

/** All online sources are disabled by default; local MediaStore playback is not controlled here. */
data class DiscoverySourceSettings(
    val audiusEnabled: Boolean = false,
    val subsonicEnabled: Boolean = false,
    val bandcampEnabled: Boolean = false,
    val radioBrowserEnabled: Boolean = false,
    val internetArchiveEnabled: Boolean = false,
    val jamendoEnabled: Boolean = false,
    val deezerEnabled: Boolean = false,
    val itunesEnabled: Boolean = false,
    val youtubeMusicEnabled: Boolean = false,
    val musicBrainzEnabled: Boolean = false,
    val coverArtArchiveEnabled: Boolean = false,
    val lrclibEnabled: Boolean = false,
    val listenBrainzEnabled: Boolean = false,
    val lastFmEnabled: Boolean = false,
    val youtubeMusicAccountState: String = ACCOUNT_DISCONNECTED,
    val onlineCacheEnabled: Boolean = false,
    val onlineCacheMaxSizeMb: Int = DEFAULT_CACHE_SIZE_MB,
    val onlineCacheTtlHours: Int = DEFAULT_CACHE_TTL_HOURS,
    val onlineCacheWifiOnly: Boolean = false,
    val metadataCacheEnabled: Boolean = false,
    val artworkCacheEnabled: Boolean = false,
    val lyricsCacheEnabled: Boolean = false,
    val cacheAutoCleanupEnabled: Boolean = true,
    val scrobbleEnabled: Boolean = false,
    val listenBrainzScrobbleEnabled: Boolean = false,
    val lastFmScrobbleEnabled: Boolean = false,
    val scrobbleMinimumPercent: Int = DEFAULT_SCROBBLE_PERCENT
) {
    companion object {
        const val ACCOUNT_DISCONNECTED = "DISCONNECTED"
        const val ACCOUNT_CONNECTED = "CONNECTED"
        const val ACCOUNT_EXPIRED = "EXPIRED"
        const val ACCOUNT_ERROR = "ERROR"

        const val DEFAULT_CACHE_SIZE_MB = 256
        const val DEFAULT_CACHE_TTL_HOURS = 168
        const val DEFAULT_SCROBBLE_PERCENT = 50
    }
}

data class ThemeSettings(
    val themeMode: ThemeMode = ThemeMode.LIGHT,
    val amoledBlack: Boolean = false,
    val accentPreset: AccentPreset = AccentPreset.MONOCHROME,
    val customAccentHex: String = "#D9C489",
    val toneMatchIntensity: ToneMatchIntensity = ToneMatchIntensity.SUBTLE,
    val fontScale: Float = 1f,
    val density: DensityOption = DensityOption.COMFORTABLE,
    val artworkCornerRadiusDp: Int = 0,
    val animationIntensity: AnimationIntensity = AnimationIntensity.NORMAL,
    val glass: GlassSettings = GlassSettings(),
    val logoVariant: LogoVariant = LogoVariant.HYBRID,
    val discoverySources: DiscoverySourceSettings = DiscoverySourceSettings()
)

private val Context.cadenceDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "cadence_settings"
)

class SettingsDataStore(private val context: Context) {
    private object Keys {
        // Existing C10 appearance keys. Do not rename or remove these.
        val themeMode = stringPreferencesKey("theme_mode")
        val amoledBlack = booleanPreferencesKey("amoled_black")
        val accentPreset = stringPreferencesKey("accent_preset")
        val customAccentHex = stringPreferencesKey("custom_accent_hex")
        val toneMatchIntensity = stringPreferencesKey("tone_match_intensity")
        val fontScale = floatPreferencesKey("font_scale")
        val density = stringPreferencesKey("density")
        val artworkCornerRadius = intPreferencesKey("artwork_corner_radius")
        val animationIntensity = stringPreferencesKey("animation_intensity")
        val glassEnabled = booleanPreferencesKey("glass_enabled")
        val glassAdaptive = booleanPreferencesKey("glass_adaptive")
        val glassIntensity = stringPreferencesKey("glass_intensity")
        val logoVariant = stringPreferencesKey("logo_variant")

        // Discovery & Sources keys. Every online provider is opt-in and OFF by default.
        val audiusEnabled = booleanPreferencesKey("source_audius_enabled")
        val subsonicEnabled = booleanPreferencesKey("source_subsonic_enabled")
        val bandcampEnabled = booleanPreferencesKey("source_bandcamp_enabled")
        val radioBrowserEnabled = booleanPreferencesKey("source_radio_browser_enabled")
        val internetArchiveEnabled = booleanPreferencesKey("source_internet_archive_enabled")
        val jamendoEnabled = booleanPreferencesKey("source_jamendo_enabled")
        val deezerEnabled = booleanPreferencesKey("source_deezer_enabled")
        val itunesEnabled = booleanPreferencesKey("source_itunes_enabled")
        val youtubeMusicEnabled = booleanPreferencesKey("source_ytmusic_enabled")
        val musicBrainzEnabled = booleanPreferencesKey("source_musicbrainz_enabled")
        val coverArtArchiveEnabled = booleanPreferencesKey("source_coverartarchive_enabled")
        val lrclibEnabled = booleanPreferencesKey("source_lrclib_enabled")
        val listenBrainzEnabled = booleanPreferencesKey("source_listenbrainz_enabled")
        val lastFmEnabled = booleanPreferencesKey("source_lastfm_enabled")

        val youtubeMusicAccountState = stringPreferencesKey("ytmusic_account_state")

        val onlineCacheEnabled = booleanPreferencesKey("online_cache_enabled")
        val onlineCacheMaxSizeMb = intPreferencesKey("online_cache_max_size_mb")
        val onlineCacheTtlHours = intPreferencesKey("online_cache_ttl_hours")
        val onlineCacheWifiOnly = booleanPreferencesKey("online_cache_wifi_only")
        val metadataCacheEnabled = booleanPreferencesKey("metadata_cache_enabled")
        val artworkCacheEnabled = booleanPreferencesKey("artwork_cache_enabled")
        val lyricsCacheEnabled = booleanPreferencesKey("lyrics_cache_enabled")
        val cacheAutoCleanupEnabled = booleanPreferencesKey("cache_auto_cleanup_enabled")

        val scrobbleEnabled = booleanPreferencesKey("scrobble_enabled")
        val listenBrainzScrobbleEnabled = booleanPreferencesKey("listenbrainz_scrobble_enabled")
        val lastFmScrobbleEnabled = booleanPreferencesKey("lastfm_scrobble_enabled")
        val scrobbleMinimumPercent = intPreferencesKey("scrobble_minimum_percent")
    }

    val settings: Flow<ThemeSettings> =
        context.cadenceDataStore.data.map { prefs ->
            ThemeSettings(
                themeMode = prefs[Keys.themeMode]
                    ?.let { runCatching { ThemeMode.valueOf(it) }.getOrNull() }
                    ?: ThemeMode.LIGHT,
                amoledBlack = prefs[Keys.amoledBlack] ?: false,
                accentPreset = prefs[Keys.accentPreset]
                    ?.let { runCatching { AccentPreset.valueOf(it) }.getOrNull() }
                    ?: AccentPreset.MONOCHROME,
                customAccentHex = prefs[Keys.customAccentHex] ?: "#D9C489",
                toneMatchIntensity = prefs[Keys.toneMatchIntensity]
                    ?.let { runCatching { ToneMatchIntensity.valueOf(it) }.getOrNull() }
                    ?: ToneMatchIntensity.SUBTLE,
                fontScale = prefs[Keys.fontScale] ?: 1f,
                density = prefs[Keys.density]
                    ?.let { runCatching { DensityOption.valueOf(it) }.getOrNull() }
                    ?: DensityOption.COMFORTABLE,
                artworkCornerRadiusDp = prefs[Keys.artworkCornerRadius] ?: 0,
                animationIntensity = prefs[Keys.animationIntensity]
                    ?.let { runCatching { AnimationIntensity.valueOf(it) }.getOrNull() }
                    ?: AnimationIntensity.NORMAL,
                glass = GlassSettings(
                    enabled = prefs[Keys.glassEnabled] ?: true,
                    adaptive = prefs[Keys.glassAdaptive] ?: true,
                    intensity = prefs[Keys.glassIntensity]
                        ?.let { runCatching { GlassIntensity.valueOf(it) }.getOrNull() }
                        ?: GlassIntensity.BALANCED
                ),
                logoVariant = prefs[Keys.logoVariant]
                    ?.let { runCatching { LogoVariant.valueOf(it) }.getOrNull() }
                    ?: LogoVariant.HYBRID,
                discoverySources = DiscoverySourceSettings(
                    audiusEnabled = prefs[Keys.audiusEnabled] ?: false,
                    subsonicEnabled = prefs[Keys.subsonicEnabled] ?: false,
                    bandcampEnabled = prefs[Keys.bandcampEnabled] ?: false,
                    radioBrowserEnabled = prefs[Keys.radioBrowserEnabled] ?: false,
                    internetArchiveEnabled = prefs[Keys.internetArchiveEnabled] ?: false,
                    jamendoEnabled = prefs[Keys.jamendoEnabled] ?: false,
                    deezerEnabled = prefs[Keys.deezerEnabled] ?: false,
                    itunesEnabled = prefs[Keys.itunesEnabled] ?: false,
                    youtubeMusicEnabled = prefs[Keys.youtubeMusicEnabled] ?: false,
                    musicBrainzEnabled = prefs[Keys.musicBrainzEnabled] ?: false,
                    coverArtArchiveEnabled = prefs[Keys.coverArtArchiveEnabled] ?: false,
                    lrclibEnabled = prefs[Keys.lrclibEnabled] ?: false,
                    listenBrainzEnabled = prefs[Keys.listenBrainzEnabled] ?: false,
                    lastFmEnabled = prefs[Keys.lastFmEnabled] ?: false,
                    youtubeMusicAccountState = prefs[Keys.youtubeMusicAccountState]
                        ?: DiscoverySourceSettings.ACCOUNT_DISCONNECTED,
                    onlineCacheEnabled = prefs[Keys.onlineCacheEnabled] ?: false,
                    onlineCacheMaxSizeMb = (
                        prefs[Keys.onlineCacheMaxSizeMb]
                            ?: DiscoverySourceSettings.DEFAULT_CACHE_SIZE_MB
                    ).coerceIn(16, 4096),
                    onlineCacheTtlHours = (
                        prefs[Keys.onlineCacheTtlHours]
                            ?: DiscoverySourceSettings.DEFAULT_CACHE_TTL_HOURS
                    ).coerceIn(1, 8760),
                    onlineCacheWifiOnly = prefs[Keys.onlineCacheWifiOnly] ?: false,
                    metadataCacheEnabled = prefs[Keys.metadataCacheEnabled] ?: false,
                    artworkCacheEnabled = prefs[Keys.artworkCacheEnabled] ?: false,
                    lyricsCacheEnabled = prefs[Keys.lyricsCacheEnabled] ?: false,
                    cacheAutoCleanupEnabled = prefs[Keys.cacheAutoCleanupEnabled] ?: true,
                    scrobbleEnabled = prefs[Keys.scrobbleEnabled] ?: false,
                    listenBrainzScrobbleEnabled =
                        prefs[Keys.listenBrainzScrobbleEnabled] ?: false,
                    lastFmScrobbleEnabled = prefs[Keys.lastFmScrobbleEnabled] ?: false,
                    scrobbleMinimumPercent = (
                        prefs[Keys.scrobbleMinimumPercent]
                            ?: DiscoverySourceSettings.DEFAULT_SCROBBLE_PERCENT
                    ).coerceIn(1, 100)
                )
            )
        }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.cadenceDataStore.edit { it[Keys.themeMode] = mode.name }
    }

    suspend fun setAmoledBlack(enabled: Boolean) {
        context.cadenceDataStore.edit { it[Keys.amoledBlack] = enabled }
    }

    suspend fun setAccentPreset(preset: AccentPreset) {
        context.cadenceDataStore.edit { it[Keys.accentPreset] = preset.name }
    }

    suspend fun setCustomAccentHex(hex: String) {
        context.cadenceDataStore.edit { it[Keys.customAccentHex] = hex }
    }

    suspend fun setToneMatchIntensity(intensity: ToneMatchIntensity) {
        context.cadenceDataStore.edit { it[Keys.toneMatchIntensity] = intensity.name }
    }

    suspend fun setFontScale(scale: Float) {
        context.cadenceDataStore.edit {
            it[Keys.fontScale] = scale.coerceIn(0.85f, 1.25f)
        }
    }

    suspend fun setDensity(density: DensityOption) {
        context.cadenceDataStore.edit { it[Keys.density] = density.name }
    }

    suspend fun setArtworkCornerRadius(dp: Int) {
        context.cadenceDataStore.edit {
            it[Keys.artworkCornerRadius] = dp.coerceIn(0, 24)
        }
    }

    suspend fun setAnimationIntensity(intensity: AnimationIntensity) {
        context.cadenceDataStore.edit { it[Keys.animationIntensity] = intensity.name }
    }

    suspend fun setGlassEnabled(enabled: Boolean) {
        context.cadenceDataStore.edit { it[Keys.glassEnabled] = enabled }
    }

    suspend fun setGlassAdaptive(adaptive: Boolean) {
        context.cadenceDataStore.edit { it[Keys.glassAdaptive] = adaptive }
    }

    suspend fun setGlassIntensity(intensity: GlassIntensity) {
        context.cadenceDataStore.edit { it[Keys.glassIntensity] = intensity.name }
    }

    suspend fun setLogoVariant(variant: LogoVariant) {
        context.cadenceDataStore.edit { it[Keys.logoVariant] = variant.name }
    }

    suspend fun setSourceEnabled(
        sourceId: String,
        enabled: Boolean
    ) {
        val key = when (sourceId) {
            "audius" -> Keys.audiusEnabled
            "subsonic" -> Keys.subsonicEnabled
            "bandcamp" -> Keys.bandcampEnabled
            "radio_browser" -> Keys.radioBrowserEnabled
            "internet_archive" -> Keys.internetArchiveEnabled
            "jamendo" -> Keys.jamendoEnabled
            "deezer" -> Keys.deezerEnabled
            "itunes" -> Keys.itunesEnabled
            "ytmusic" -> Keys.youtubeMusicEnabled
            "musicbrainz" -> Keys.musicBrainzEnabled
            "coverartarchive" -> Keys.coverArtArchiveEnabled
            "lrclib" -> Keys.lrclibEnabled
            "listenbrainz" -> Keys.listenBrainzEnabled
            "lastfm" -> Keys.lastFmEnabled
            else -> throw IllegalArgumentException(
                "Unknown music source: $sourceId"
            )
        }

        context.cadenceDataStore.edit { it[key] = enabled }
    }

    suspend fun setYoutubeMusicAccountState(state: String) {
        val allowedStates = setOf(
            DiscoverySourceSettings.ACCOUNT_DISCONNECTED,
            DiscoverySourceSettings.ACCOUNT_CONNECTED,
            DiscoverySourceSettings.ACCOUNT_EXPIRED,
            DiscoverySourceSettings.ACCOUNT_ERROR
        )

        require(state in allowedStates) {
            "Unsupported YouTube Music account state: $state"
        }

        context.cadenceDataStore.edit {
            it[Keys.youtubeMusicAccountState] = state
        }
    }

    suspend fun setOnlineCacheEnabled(enabled: Boolean) {
        context.cadenceDataStore.edit { it[Keys.onlineCacheEnabled] = enabled }
    }

    suspend fun setOnlineCacheMaxSizeMb(sizeMb: Int) {
        context.cadenceDataStore.edit {
            it[Keys.onlineCacheMaxSizeMb] = sizeMb.coerceIn(16, 4096)
        }
    }

    suspend fun setOnlineCacheTtlHours(hours: Int) {
        context.cadenceDataStore.edit {
            it[Keys.onlineCacheTtlHours] = hours.coerceIn(1, 8760)
        }
    }

    suspend fun setOnlineCacheWifiOnly(enabled: Boolean) {
        context.cadenceDataStore.edit { it[Keys.onlineCacheWifiOnly] = enabled }
    }

    suspend fun setMetadataCacheEnabled(enabled: Boolean) {
        context.cadenceDataStore.edit { it[Keys.metadataCacheEnabled] = enabled }
    }

    suspend fun setArtworkCacheEnabled(enabled: Boolean) {
        context.cadenceDataStore.edit { it[Keys.artworkCacheEnabled] = enabled }
    }

    suspend fun setLyricsCacheEnabled(enabled: Boolean) {
        context.cadenceDataStore.edit { it[Keys.lyricsCacheEnabled] = enabled }
    }

    suspend fun setCacheAutoCleanupEnabled(enabled: Boolean) {
        context.cadenceDataStore.edit { it[Keys.cacheAutoCleanupEnabled] = enabled }
    }

    suspend fun setScrobbleEnabled(enabled: Boolean) {
        context.cadenceDataStore.edit { it[Keys.scrobbleEnabled] = enabled }
    }

    suspend fun setListenBrainzScrobbleEnabled(enabled: Boolean) {
        context.cadenceDataStore.edit {
            it[Keys.listenBrainzScrobbleEnabled] = enabled
        }
    }

    suspend fun setLastFmScrobbleEnabled(enabled: Boolean) {
        context.cadenceDataStore.edit {
            it[Keys.lastFmScrobbleEnabled] = enabled
        }
    }

    suspend fun setScrobbleMinimumPercent(percent: Int) {
        context.cadenceDataStore.edit {
            it[Keys.scrobbleMinimumPercent] = percent.coerceIn(1, 100)
        }
    }
}
