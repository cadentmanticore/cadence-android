package com.cadentelite.cadence

import android.content.Intent
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.hasScrollAction
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import com.cadentelite.cadence.settings.HomeSection
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Boots the real activity on the JVM and opens each screen. This catches composition and
 * navigation crashes; it is not a substitute for a device (no audio, launcher or system UI).
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w393dp-h851dp-xhdpi")
class ScreenTest {
    @get:Rule val compose = createEmptyComposeRule()

    private val app get() = ApplicationProvider.getApplicationContext<CadenceApp>()

    // Robolectric cannot host a Media3 session, so the player controller is left unconnected.
    @org.junit.Before fun noPlaybackService() {
        System.setProperty("roborazzi.test.record", "true")
        org.robolectric.Shadows.shadowOf(app as android.app.Application)
            .declareComponentUnbindable(android.content.ComponentName(app, com.cadentelite.cadence.playback.CadencePlaybackService::class.java))
    }

    private fun open(route: String, themeId: String? = null, block: () -> Unit = {}) {
        app.container.settings.update { it.copy(onboarded = true, themeId = themeId ?: it.themeId) }
        val intent = Intent(app, MainActivity::class.java).putExtra("open", route)
        ActivityScenario.launch<MainActivity>(intent).use {
            compose.waitForIdle()
            block()
        }
    }

    private fun shot(name: String) = compose.onRoot().captureRoboImage("build/screens/$name.png")

    @Test fun mainScreens() {
        listOf("home", "search", "library", "settings", "homeEditor", "recognize", "resonance", "account", "lyrics", "player", "queue").forEach { route ->
            open(route) { shot(route) }
        }
    }

    @Test fun everyOtherRouteComposes() {
        listOf(
            "equalizer", "stats", "cleanup", "themes", "themeEditor/liquid_silver", "glass", "background", "animation", "gestures",
            "modes", "tiles", "features", "gestureCatalog", "actionWidgets", "typography", "geometry", "icons", "playerStyle",
            "appearance", "playback", "output", "sources", "server/jellyfin", "widgets", "notifications", "ambient", "privacy",
            "storage", "backup", "about", "advanced", "collection/favorites/%20", "collection/downloads/%20",
        ).forEach { open(it) }
    }

    @Test fun pureThemes() {
        open("homeEditor", "pure_white") { shot("homeEditor-white") }
        open("home", "pure_black") { shot("home-black") }
    }

    @Test fun draggingAHandleReordersHome() {
        app.container.settings.update { it.copy(home = com.cadentelite.cadence.settings.HomeLayout()) }
        open("homeEditor") {
            compose.onNode(hasTestTag("drag-NOW_PLAYING")).performTouchInput {
                down(center)
                repeat(12) { moveBy(androidx.compose.ui.geometry.Offset(0f, height * 0.25f)) }
                up()
            }
            compose.waitForIdle()
            shot("homeEditor-after-drag")
        }
        val order = app.container.settings.value.home.order
        assertEquals("order after drag was $order", true, order.indexOf(HomeSection.NOW_PLAYING) > 0)
    }
}
