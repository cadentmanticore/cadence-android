package com.cadentelite.cadence

import android.content.Intent
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.lifecycleScope
import com.cadentelite.cadence.core.permissions.hasAudioPermission
import com.cadentelite.cadence.modes.ListeningModes
import com.cadentelite.cadence.settings.Themes
import com.cadentelite.cadence.ui.CadenceRoot
import kotlinx.coroutines.launch

class MainActivity : FragmentActivity() {
    private val locked = mutableStateOf(false)
    private val route = mutableStateOf<String?>(null)
    private var leftAt = 0L
    private val container get() = (application as CadenceApp).container

    override fun onCreate(savedInstanceState: Bundle?) {
        setTheme(R.style.Theme_Cadence)
        super.onCreate(savedInstanceState)
        route.value = intent?.getStringExtra("open")
        locked.value = container.settings.value.privacy.appLock
        container.player.connect()
        setContent {
            val settings by container.settings.flow.collectAsState()
            val systemDark = isSystemInDarkTheme()
            val theme = Themes.resolve(settings, systemDark)
            LaunchedEffect(theme.dark, systemDark, settings.scope.systemBars) {
                val dark = if (settings.scope.systemBars) theme.dark else systemDark
                val clear = android.graphics.Color.TRANSPARENT
                val style = if (dark) SystemBarStyle.dark(clear) else SystemBarStyle.light(clear, clear)
                enableEdgeToEdge(style, style)
            }
            LaunchedEffect(settings.privacy.secureScreen) {
                if (settings.privacy.secureScreen) window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
                else window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
            }
            LaunchedEffect(settings.keepScreenOn) {
                if (settings.keepScreenOn) window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                else window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            }
            CadenceRoot(container, settings, theme, locked.value, ::unlock, route)
        }
        if (locked.value) unlock()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        route.value = intent.getStringExtra("open")
    }

    override fun onStart() {
        super.onStart()
        if (container.settings.value.privacy.appLock && leftAt > 0 && android.os.SystemClock.elapsedRealtime() - leftAt > 30_000) {
            locked.value = true
            unlock()
        }
        syncLibrary()
        applyAutomaticMode()
    }

    /** Only runs when the user opted in to automatic modes. */
    private fun applyAutomaticMode() {
        val s = container.settings.value
        if (!s.autoModes) return
        val wanted = ListeningModes.ruleAt(s.autoRules, java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY))
        if (wanted != null && wanted != s.modeId) container.settings.update { ListeningModes.activate(it, wanted) }
        // Leave a scheduled mode once its window has passed.
        else if (wanted == null && s.autoRules.any { it.modeId == s.modeId }) container.settings.update(ListeningModes::clear)
    }

    override fun onStop() {
        super.onStop()
        if (!isChangingConfigurations) leftAt = android.os.SystemClock.elapsedRealtime()
    }

    fun syncLibrary() {
        if (hasAudioPermission(this)) lifecycleScope.launch { container.libraryRepository.syncLibrary() }
    }

    /** Biometric or device PIN. If the device has neither, the lock cannot protect anything, so let the user in. */
    private fun unlock() {
        val manager = BiometricManager.from(this)
        val strong = BiometricManager.Authenticators.BIOMETRIC_WEAK
        val keyguard = getSystemService(android.app.KeyguardManager::class.java)
        if (!keyguard.isDeviceSecure) {
            locked.value = false
            return
        }
        val prompt = BiometricPrompt(
            this, ContextCompat.getMainExecutor(this),
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    locked.value = false
                }
            },
        )
        val info = BiometricPrompt.PromptInfo.Builder().setTitle("Unlock Cadence")
        if (android.os.Build.VERSION.SDK_INT >= 30) {
            info.setAllowedAuthenticators(strong or BiometricManager.Authenticators.DEVICE_CREDENTIAL)
        } else if (manager.canAuthenticate(strong) == BiometricManager.BIOMETRIC_SUCCESS) {
            @Suppress("DEPRECATION")
            info.setDeviceCredentialAllowed(true)
        } else {
            @Suppress("DEPRECATION")
            info.setDeviceCredentialAllowed(true)
        }
        prompt.authenticate(info.build())
    }
}
