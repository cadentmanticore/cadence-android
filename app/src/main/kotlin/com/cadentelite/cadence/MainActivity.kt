// FILE: app/src/main/kotlin/com/cadentelite/cadence/MainActivity.kt
// PURPOSE: Creates the application container and launches the app navigation host with that container.

package com.cadentelite.cadence

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.SideEffect
import androidx.core.view.WindowCompat
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import com.cadentelite.cadence.core.designsystem.CadenceTheme
import com.cadentelite.cadence.data.local.datastore.ThemeSettings
import com.cadentelite.cadence.navigation.CadenceNavHost

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        setTheme(R.style.Theme_Cadence)
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val container = (application as CadenceApp).container

        setContent {
            val settings by container.settingsDataStore.settings.collectAsState(
                initial = ThemeSettings()
            )

            val systemDark = isSystemInDarkTheme()
            val dark = when (settings.themeMode) {
                com.cadentelite.cadence.data.local.datastore.ThemeMode.SYSTEM -> systemDark
                com.cadentelite.cadence.data.local.datastore.ThemeMode.LIGHT -> false
                com.cadentelite.cadence.data.local.datastore.ThemeMode.DARK -> true
            }
            SideEffect {
                WindowCompat.getInsetsController(window, window.decorView).apply {
                    isAppearanceLightStatusBars = !dark
                    isAppearanceLightNavigationBars = !dark
                }
            }
            CadenceTheme(settings = settings) {
                CadenceNavHost(container)
            }
        }
    }
}
