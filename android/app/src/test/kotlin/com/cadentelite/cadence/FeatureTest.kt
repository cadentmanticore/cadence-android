package com.cadentelite.cadence

import com.cadentelite.cadence.domain.model.Track
import com.cadentelite.cadence.lyrics.Lrc
import com.cadentelite.cadence.recognition.AudD
import com.cadentelite.cadence.settings.CadenceJson
import com.cadentelite.cadence.settings.History
import com.cadentelite.cadence.settings.HomeLayout
import com.cadentelite.cadence.settings.HomeSection
import com.cadentelite.cadence.settings.Settings
import com.cadentelite.cadence.social.LocalPlayback
import com.cadentelite.cadence.social.RoomPlayback
import com.cadentelite.cadence.social.RoomView
import com.cadentelite.cadence.social.Sync
import com.cadentelite.cadence.social.matchTrack
import java.io.IOException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class HomeLayoutTest {
    @Test fun moveToggleAndRoundTrip() {
        val layout = HomeLayout().move(0, 2).toggle(HomeSection.SHORTCUTS)
        assertEquals(HomeSection.NOW_PLAYING, layout.order[2])
        assertTrue(HomeSection.SHORTCUTS !in layout.visible)
        assertEquals(layout, HomeLayout.import(layout.export()))
        assertEquals(layout, layout.move(0, 99))
    }

    @Test fun importRejectsJunkAndRepairsPartialLayouts() {
        assertNull(HomeLayout.import("hello"))
        assertNull(HomeLayout.import("{}"))
        assertNull(HomeLayout.import("""{"order":["NOPE"]}"""))
        val repaired = HomeLayout.import("""{"order":["PICKED","PICKED"],"hidden":[]}""")!!
        assertEquals(HomeSection.PICKED, repaired.order.first())
        assertEquals(HomeSection.entries.size, repaired.order.size)
    }

    @Test fun historyUndoRedo() {
        val h = History(1).push(2).push(3)
        assertEquals(2, h.undo().present)
        assertEquals(3, h.undo().redo().present)
        assertEquals(false, h.undo().push(9).canRedo)
    }

    @Test fun settingsFromBeforeThisReleaseStillLoad() {
        val old = CadenceJson.decodeFromString(Settings.serializer(), """{"themeId":"liquid_silver","onboarded":true}""")
        assertEquals(HomeLayout(), old.home)
    }
}

class WordLyricsTest {
    private val source = "[00:10.00]<00:10.00>Hello <00:10.50>wide <00:11.20>world<00:12.00>\n[00:15.00]Plain line"

    @Test fun readsRealWordTiming() {
        val lines = Lrc.parse(source)
        assertEquals("Hello wide world", lines[0].text)
        assertEquals(listOf("Hello", "wide", "world"), lines[0].words.map { lines[0].text.substring(it.start, it.end) })
        assertEquals(-1, Lrc.activeWord(lines[0], 9_999))
        assertEquals(1, Lrc.activeWord(lines[0], 10_600))
        assertTrue(lines[1].words.isEmpty())
    }

    @Test fun formatKeepsWordTiming() {
        val lines = Lrc.parse(source)
        assertEquals(lines, Lrc.parse(Lrc.format(lines)))
    }

    @Test fun repeatedLineStampsDoNotBorrowWordTiming() {
        val lines = Lrc.parse("[00:01.00][00:09.00]<00:01.00>La <00:02.00>la")
        assertEquals(2, lines.size)
        assertTrue(lines.all { it.words.isEmpty() && it.text == "La la" })
    }
}

class RecognitionParseTest {
    @Test fun match() {
        val song = AudD.parse("""{"status":"success","result":{"artist":"A","title":"T","album":"B","song_link":"https://lis.tn/x"}}""", 5)!!
        assertEquals("T", song.title)
        assertEquals(5, song.at)
    }

    @Test fun noMatchAndErrors() {
        assertNull(AudD.parse("""{"status":"success","result":null}""", 0))
        val bad = assertThrows(IOException::class.java) { AudD.parse("""{"status":"error","error":{"error_code":900,"error_message":"x"}}""", 0) }
        assertTrue(bad.message!!.contains("token"))
        assertThrows(IOException::class.java) { AudD.parse("<html>", 0) }
    }
}

class ResonanceSyncTest {
    private fun view(playing: Boolean) = RoomView(
        serverNow = 10_000, name = "r", code = "c", isHost = false, canControl = false,
        playback = RoomPlayback("T", "A", durationMs = 100_000, positionMs = 5_000, playing = playing), playbackAt = 8_000,
    )

    @Test fun compensatesForAgeAndLatency() {
        assertEquals(7_200L, Sync.expectedPosition(view(true), roundTripMs = 400))
        assertEquals(5_000L, Sync.expectedPosition(view(false), roundTripMs = 400))
    }

    @Test fun detectsOnlyRealUserChanges() {
        val before = LocalPlayback("T", "A", 1_000, 100_000, true, 0)
        assertEquals(false, Sync.userChanged(before, before.copy(positionMs = 3_000, atMs = 2_000), isHost = true))
        assertTrue(Sync.userChanged(before, before.copy(positionMs = 60_000, atMs = 2_000), isHost = true))
        assertTrue(Sync.userChanged(before, before.copy(playing = false), isHost = false))
        assertEquals(false, Sync.userChanged(before, before.copy(playing = false, positionMs = 99_900), isHost = false))
    }

    @Test fun matchesOwnCopyWithoutGuessing() {
        val track = Track(1, "u", "Night Drive!", "The Band", "", 0, 1, 0, 0, "", null)
        assertNotNull(matchTrack(listOf(track), "night drive", "Band"))
        assertNull(matchTrack(listOf(track), "Night", "The Band"))
        assertNull(matchTrack(listOf(track), "Night Drive", "Someone Else"))
    }
}
