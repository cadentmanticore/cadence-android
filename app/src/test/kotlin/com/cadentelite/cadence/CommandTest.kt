package com.cadentelite.cadence

import com.cadentelite.cadence.cloud.CloudClient
import com.cadentelite.cadence.cloud.NetworkRules
import com.cadentelite.cadence.command.Actions
import com.cadentelite.cadence.gestures.GestureEngine
import com.cadentelite.cadence.gestures.GestureKind
import com.cadentelite.cadence.gestures.GestureTarget
import com.cadentelite.cadence.modes.ListeningModes
import com.cadentelite.cadence.settings.AutoRule
import com.cadentelite.cadence.settings.NetworkPolicy
import com.cadentelite.cadence.settings.Settings
import com.cadentelite.cadence.settings.ThemeSpec
import com.cadentelite.cadence.settings.Themes
import org.junit.Assert.*
import org.junit.Test

class CommandTest {
    @Test fun actionIdsAreUniqueAndDefaultsResolve() {
        assertEquals(Actions.all.size, Actions.all.map { it.id }.toSet().size)
        GestureEngine.defaults.values.forEach { assertNotEquals("unknown action $it", "none", Actions.get(it).id) }
        assertTrue(GestureEngine.combinationCount(Actions.all.size) >= 5000)
    }

    @Test fun pillSwipesFollowSpecification() {
        val s = Settings()
        assertEquals("previous", GestureEngine.action(s, GestureTarget.PILL, GestureKind.SWIPE_LEFT))
        assertEquals("next", GestureEngine.action(s, GestureTarget.PILL, GestureKind.SWIPE_RIGHT))
        assertEquals("open_player", GestureEngine.action(s, GestureTarget.PILL, GestureKind.TAP))
    }

    @Test fun gesturesClassify() {
        fun c(f: Int, x: Float, y: Float, held: Boolean = false, long: Boolean = false) = GestureEngine.classify(f, x, y, held, long, 20f)
        assertEquals(GestureKind.TAP, c(1, 3f, 2f))
        assertEquals(GestureKind.LONG_PRESS, c(1, 0f, 0f, long = true))
        assertEquals(GestureKind.SWIPE_LEFT, c(1, -90f, 10f))
        assertEquals(GestureKind.HOLD_UP, c(1, 4f, -80f, held = true))
        assertEquals(GestureKind.TWO_TAP, c(2, 0f, 0f))
        assertEquals(GestureKind.TWO_DOWN, c(2, 0f, 120f))
        assertNull(c(3, 0f, 0f))
    }

    @Test fun conflictsAreReported() {
        val warnings = GestureEngine.conflicts(Settings(), GestureTarget.PILL)
        assertTrue(warnings.any { "Single tap waits" in it })
    }

    @Test fun everyModeChangesSomethingDistinctAndRestores() {
        val start = Settings()
        val results = ListeningModes.builtIn.map { mode ->
            val on = ListeningModes.activate(start, mode.id)
            assertEquals(mode.id, on.modeId)
            val behaviour = listOf(mode.sleepMinutes, mode.openRoute, mode.playback)
            val off = ListeningModes.clear(on)
            assertEquals("${mode.id} restores everything", start, off)
            mode.copy(id = "", name = "", description = "") to behaviour
        }
        assertTrue(ListeningModes.builtIn.size >= 20)
        assertEquals("modes must differ", results.size, results.toSet().size)
    }

    @Test fun modesPreserveCustomLookAndEqualizer() {
        val d = Settings()
        val custom = d.copy(
            geometry = d.geometry.copy(corner = 3f),
            audio = d.audio.copy(profile = d.audio.profile.copy(eqEnabled = true, preset = "My curve", bands = List(9) { 2f })),
        )
        ListeningModes.builtIn.forEach { assertEquals(it.id, custom, ListeningModes.clear(ListeningModes.activate(custom, it.id))) }
    }

    @Test fun legacyArtworkGesturesCarryOver() {
        val s = Settings(gestures = com.cadentelite.cadence.settings.Gestures(swipeUp = com.cadentelite.cadence.settings.GestureAction.EQUALIZER))
        assertEquals("open_equalizer", GestureEngine.action(s, GestureTarget.ARTWORK, GestureKind.SWIPE_UP))
    }

    @Test fun switchingModesDoesNotStackChanges() {
        val s = ListeningModes.activate(ListeningModes.activate(Settings(), "offline"), "party")
        assertEquals(NetworkPolicy.NORMAL, s.network)
        assertEquals(NetworkPolicy.NORMAL, ListeningModes.clear(s).network)
    }

    @Test fun automaticRulesWrapMidnight() {
        val rules = listOf(AutoRule("night", 22, 6))
        assertEquals("night", ListeningModes.ruleAt(rules, 23))
        assertEquals("night", ListeningModes.ruleAt(rules, 2))
        assertNull(ListeningModes.ruleAt(rules, 12))
    }

    @Test fun themesAreUniqueAndReadable() {
        val themes = Themes.builtIn
        assertTrue("have ${themes.size}", themes.size >= 100)
        assertEquals(themes.size, themes.map { it.id }.toSet().size)
        assertEquals(themes.size, themes.map { listOf(it.bg1, it.bg2, it.bg3, it.accent, it.material, it.player) }.toSet().size)
        val failures = themes.filter { contrast(it.text, it.bg1) < 4.5 }.map { it.name }
        assertEquals("low text contrast", emptyList<String>(), failures)
        assertEquals(0xFFFFFFFF, Themes.pureWhite.bg1)
        assertEquals(0xFF000000, Themes.pureBlack.bg1)
    }

    @Test fun networkPolicyAndServerAddress() {
        assertNotNull(NetworkRules.blocked(NetworkPolicy.OFFLINE, "api.audius.co", ""))
        assertNull(NetworkRules.blocked(NetworkPolicy.OFFLINE, "my.server", "https://my.server"))
        assertNotNull(NetworkRules.blocked(NetworkPolicy.SAVER, "lrclib.net", ""))
        assertNull(NetworkRules.blocked(NetworkPolicy.SAVER, "api.audius.co", ""))
        assertTrue(CloudClient.isAllowedUrl("https://example.com"))
        assertTrue(CloudClient.isAllowedUrl("http://192.168.1.4:3000"))
        assertFalse(CloudClient.isAllowedUrl("http://example.com"))
        assertFalse(CloudClient.isAllowedUrl("http://10.evil.com"))
    }

    private fun contrast(a: Long, b: Long): Double {
        fun lum(c: Long): Double {
            fun ch(shift: Int): Double {
                val v = (c shr shift and 0xFF) / 255.0
                return if (v <= 0.03928) v / 12.92 else Math.pow((v + 0.055) / 1.055, 2.4)
            }
            return 0.2126 * ch(16) + 0.7152 * ch(8) + 0.0722 * ch(0)
        }
        val (hi, lo) = listOf(lum(a), lum(b)).sortedDescending()
        return (hi + 0.05) / (lo + 0.05)
    }
}
