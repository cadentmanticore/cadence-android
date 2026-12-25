package com.cadentelite.cadence

import com.cadentelite.cadence.artwork.Palettes
import com.cadentelite.cadence.audio.Biquad
import com.cadentelite.cadence.audio.DspConfig
import com.cadentelite.cadence.audio.EqPresets
import com.cadentelite.cadence.audio.parseReplayGain
import com.cadentelite.cadence.audio.softClip
import com.cadentelite.cadence.domain.model.Track
import com.cadentelite.cadence.domain.model.TrackSourceIds
import com.cadentelite.cadence.domain.model.persistentId
import com.cadentelite.cadence.intelligence.SmartMusic
import com.cadentelite.cadence.lyrics.Lrc
import com.cadentelite.cadence.settings.CadenceJson
import com.cadentelite.cadence.settings.Settings
import com.cadentelite.cadence.settings.Themes
import kotlinx.serialization.encodeToString
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

private fun track(id: Long, title: String, artist: String = "A", genre: String = "", ms: Long = 200_000, added: Long = 0, source: String = "local") =
    Track(id, "content://$id", title, artist, "Album", 1, ms, 1, added, "/music/$id.mp3", null, source, if (source == "local") null else "$id", genre)

class CoreTest {
    @Test fun lrcParsesStampsRepeatsAndOffset() {
        val lines = Lrc.parse("[ti:x]\n[00:10.50]Hello\n[00:05.00][01:00.00]Chorus\nplain text")
        assertEquals(listOf(5000L, 10500L, 60000L), lines.map { it.timeMs })
        assertEquals("Chorus", lines.last().text)
        assertEquals(-1, Lrc.activeIndex(lines, 4999))
        assertEquals(1, Lrc.activeIndex(lines, 10500))
        assertEquals(2, Lrc.activeIndex(lines, 999_999))
        assertEquals(500L, Lrc.parse("[offset:500]\n[00:01.00]a").single().timeMs)
        assertEquals(lines, Lrc.parse(Lrc.format(lines)))
        assertTrue(Lrc.parse("no timestamps here").isEmpty())
    }

    @Test fun peakingFilterBoostsItsCentreFrequencyOnly() {
        val filter = Biquad.peaking(48000, 1000.0, 6.0, 1.2)
        assertEquals(6.0, filter.responseDb(1000.0, 48000), 0.05)
        assertEquals(0.0, filter.responseDb(40.0, 48000), 0.2)
        assertEquals(0.0, filter.responseDb(16000.0, 48000), 0.3)
    }

    @Test fun lowShelfRaisesBass() {
        val filter = Biquad.lowShelf(48000, 110.0, 8.0)
        assertEquals(8.0, filter.responseDb(20.0, 48000), 0.3)
        assertEquals(0.0, filter.responseDb(8000.0, 48000), 0.1)
    }

    @Test fun dspIsNeutralOnlyWhenNothingIsSet() {
        assertTrue(DspConfig(bands = EqPresets.builtIn.getValue("Flat")).isNeutral)
        assertTrue(!DspConfig(mono = true).isNeutral)
        assertEquals(1, DspConfig(bands = listOf(3f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f)).filters(44100).size)
        EqPresets.builtIn.values.forEach { assertEquals(EqPresets.frequencies.size, it.size) }
    }

    @Test fun softClipNeverExceedsFullScale() {
        assertEquals(0.5, softClip(0.5), 0.0)
        assertTrue(softClip(4.0) < 1.0)
        assertTrue(softClip(-4.0) > -1.0)
    }

    @Test fun replayGainParsing() {
        assertEquals(-6.48f, parseReplayGain("-6.48 dB")!!, 0.001f)
        assertNull(parseReplayGain("loud"))
        assertNull(parseReplayGain("900 dB"))
    }

    @Test fun naturalLanguageSearch() {
        val query = SmartMusic.parse("favorite songs by Nova under 4 minutes added this week")
        assertTrue(query.favoritesOnly)
        assertEquals("nova", query.artist)
        assertEquals(240_000L, query.maxMs)
        assertEquals(7, query.addedWithinDays)
        assertEquals("", query.text)
        assertEquals("midnight echoes", SmartMusic.parse("Midnight Echoes").text)
        val library = listOf(track(1, "Short", "Nova", ms = 100_000, added = 1000), track(2, "Long", "Nova", ms = 500_000, added = 1000))
        assertEquals(listOf("Short"), SmartMusic.search(query, library, setOf("1", "2"), emptyList(), 2000).map { it.title })
    }

    @Test fun moodMatchingUsesWholeWords() {
        assertTrue(SmartMusic.matches(track(1, "Rain", genre = "Ambient"), SmartMusic.Mood.CALM))
        assertTrue(!SmartMusic.matches(track(2, "Running Late"), SmartMusic.Mood.ENERGY))
    }

    @Test fun tagCleanup() {
        assertEquals("Song" to "Band", SmartMusic.cleanTags("01 - Band - Song (Official Video).mp3", "<unknown>"))
        assertNull(SmartMusic.cleanTags("Clean Title", "Artist"))
    }

    @Test fun onlineTracksGetStableNonCollidingIds() {
        val local = track(7, "a")
        val online = track(7, "a", source = TrackSourceIds.AUDIUS)
        assertEquals(7L, local.persistentId)
        assertTrue(online.persistentId < 0)
        assertEquals(online.persistentId, online.copy(title = "renamed").persistentId)
        assertNotEquals(online.persistentId, track(8, "a", source = TrackSourceIds.AUDIUS).persistentId)
    }

    @Test fun thereAreAtLeastTwentyTwoAdvancedThemesWithUniqueIds() {
        val advanced = Themes.builtIn.filter { it.id != "pure_white" && it.id != "pure_black" }
        assertTrue(advanced.size >= 22)
        assertEquals(Themes.builtIn.size, Themes.builtIn.map { it.id }.toSet().size)
    }

    @Test fun themeApplyRespectsScope() {
        val base = Settings()
        val locked = base.copy(scope = base.scope.copy(player = false, widgets = false))
        val next = Themes.apply(locked, "carbon", false)
        assertEquals(base.player, next.player)
        assertEquals("liquid_silver", next.widgetThemeId)
        assertNotEquals(base.player.layout, Themes.apply(base, "carbon", false).player.layout)
    }

    @Test fun settingsSurviveSerialization() {
        val settings = Themes.apply(Settings(), "aurora", true).copy(recentSearches = listOf("x"), customThemes = listOf(Themes.pureBlack.copy(id = "custom_1")))
        assertEquals(settings, CadenceJson.decodeFromString<Settings>(CadenceJson.encodeToString(settings)))
    }

    @Test fun paletteFindsDominantColor() {
        val pixels = IntArray(100) { if (it < 70) 0xFF200000.toInt() else 0xFF00F000.toInt() }
        assertEquals(0xFF200000.toInt(), Palettes.dominant(pixels).first())
    }
}
