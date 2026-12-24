// FILE: app/src/main/kotlin/com/cadentelite/cadence/features/settings/SettingsViewModel.kt
// PURPOSE: Preserves existing appearance settings and exposes discovery-source controls and credential status/configuration.

package com.cadentelite.cadence.features.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.cadentelite.cadence.data.local.datastore.AccentPreset
import com.cadentelite.cadence.data.local.datastore.AnimationIntensity
import com.cadentelite.cadence.data.local.datastore.DensityOption
import com.cadentelite.cadence.data.local.datastore.SettingsDataStore
import com.cadentelite.cadence.data.local.datastore.ThemeMode
import com.cadentelite.cadence.data.local.datastore.ThemeSettings
import com.cadentelite.cadence.data.local.datastore.ToneMatchIntensity
import com.cadentelite.cadence.online.jamendo.JamendoCredentialsStore
import com.cadentelite.cadence.online.subsonic.SubsonicCredentialsStore
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class SettingsViewModel(
    private val settingsDataStore: SettingsDataStore,
    private val subsonicCredentialsStore: SubsonicCredentialsStore,
    private val jamendoCredentialsStore: JamendoCredentialsStore
) : ViewModel() {

    val settings: StateFlow<ThemeSettings> = settingsDataStore.settings.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = ThemeSettings()
    )

    val discoverySources = settingsDataStore.settings
        .map { it.discoverySources }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = ThemeSettings().discoverySources
        )

    private val _subsonicConfigured = MutableStateFlow(false)
    val subsonicConfigured: StateFlow<Boolean> = _subsonicConfigured

    private val _jamendoConfigured = MutableStateFlow(false)
    val jamendoConfigured: StateFlow<Boolean> = _jamendoConfigured

    init {
        refreshCredentialStatus()
    }

    // Existing appearance settings.

    fun setThemeMode(mode: ThemeMode) = viewModelScope.launch {
        settingsDataStore.setThemeMode(mode)
    }

    fun setAmoledBlack(enabled: Boolean) = viewModelScope.launch {
        settingsDataStore.setAmoledBlack(enabled)
    }

    fun setAccentPreset(preset: AccentPreset) = viewModelScope.launch {
        settingsDataStore.setAccentPreset(preset)
    }

    fun setCustomAccentHex(hex: String) = viewModelScope.launch {
        settingsDataStore.setCustomAccentHex(hex)
    }

    fun setToneMatchIntensity(intensity: ToneMatchIntensity) = viewModelScope.launch {
        settingsDataStore.setToneMatchIntensity(intensity)
    }

    fun setFontScale(scale: Float) = viewModelScope.launch {
        settingsDataStore.setFontScale(scale)
    }

    fun setDensity(density: DensityOption) = viewModelScope.launch {
        settingsDataStore.setDensity(density)
    }

    fun setArtworkCornerRadius(dp: Int) = viewModelScope.launch {
        settingsDataStore.setArtworkCornerRadius(dp)
    }

    fun setAnimationIntensity(intensity: AnimationIntensity) = viewModelScope.launch {
        settingsDataStore.setAnimationIntensity(intensity)
    }

    // Discovery sources.

    fun setSourceEnabled(sourceId: String, enabled: Boolean) = viewModelScope.launch {
        settingsDataStore.setSourceEnabled(sourceId, enabled)
    }

    // Credential configuration.

    fun saveSubsonicConfig(
        serverUrl: String,
        username: String,
        password: String,
        apiKey: String?
    ) = viewModelScope.launch {
        subsonicCredentialsStore.save(
            serverUrl = serverUrl,
            username = username,
            password = password.takeIf { it.isNotBlank() },
            apiKey = apiKey?.takeIf { it.isNotBlank() }
        )
        refreshCredentialStatus()
    }

    fun clearSubsonicConfig() = viewModelScope.launch {
        subsonicCredentialsStore.clear()
        refreshCredentialStatus()
    }

    fun saveJamendoClientId(clientId: String) = viewModelScope.launch {
        jamendoCredentialsStore.save(clientId)
        refreshCredentialStatus()
    }

    fun clearJamendoClientId() = viewModelScope.launch {
        jamendoCredentialsStore.clear()
        refreshCredentialStatus()
    }

    fun refreshCredentialStatus() {
        viewModelScope.launch {
            _subsonicConfigured.value = runCatching {
                subsonicCredentialsStore.get() != null
            }.getOrDefault(false)

            _jamendoConfigured.value = runCatching {
                jamendoCredentialsStore.isConfigured()
            }.getOrDefault(false)
        }
    }

    class Factory(
        private val settingsDataStore: SettingsDataStore,
        private val subsonicCredentialsStore: SubsonicCredentialsStore,
        private val jamendoCredentialsStore: JamendoCredentialsStore
    ) : ViewModelProvider.Factory {

        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return SettingsViewModel(
                settingsDataStore = settingsDataStore,
                subsonicCredentialsStore = subsonicCredentialsStore,
                jamendoCredentialsStore = jamendoCredentialsStore
            ) as T
        }
    }
}
