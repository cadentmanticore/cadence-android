package com.cadentelite.cadence.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import com.cadentelite.cadence.social.RoomMember
import com.cadentelite.cadence.ui.*

private val reactions = listOf("❤️", "🔥", "👏", "🎶", "😮", "😢")

@Composable
fun ResonanceScreen() {
    val app = LocalApp.current
    val ui = LocalUi.current
    val nav = LocalNav.current
    val clipboard = LocalClipboardManager.current
    val room by app.resonance.state.collectAsState()
    val now by app.player.state.collectAsState()
    var dialog by remember { mutableStateOf("") }
    var managing by remember { mutableStateOf<RoomMember?>(null) }
    val view = room.view
    val signedIn = !app.secrets.get("cloud_token").isNullOrEmpty()

    Page("Resonance") {
        if (room.code == null) {
            item {
                Panel(padding = 16) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        T("Listen in step with friends", Size.HEADING)
                        T(
                            "Everyone plays their own copy of each song, kept in time through your Cadence server. Audio is never sent; only titles, timing and chat.",
                            Size.LABEL, color = ui.muted,
                        )
                        if (signedIn) {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Chip("Start a room", true, glyph = Glyph.Add) { dialog = "create" }
                                Chip("Join with code", false, glyph = Glyph.Share) { dialog = "join" }
                            }
                        } else {
                            T("Resonance needs an account on a Cadence server.", Size.LABEL)
                            Chip("Open Account & Sync", true, glyph = Glyph.Person) { nav.go("account") }
                        }
                    }
                }
            }
            if (room.busy) item { T("Connecting…", Size.LABEL, color = ui.muted) }
            if (room.notice.isNotEmpty()) item { T(room.notice, Size.LABEL) }
        } else {
            item {
                Panel(padding = 16) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        T(view?.name ?: "Connecting…", Size.TITLE, lines = 1)
                        T("Invite code ${room.code}", Size.HEADING)
                        view?.playback?.let { T("${if (it.playing) "Playing" else "Paused"}: ${it.title} · ${it.artist}", Size.LABEL, color = ui.muted, lines = 2) }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Chip("Copy code", false, glyph = Glyph.Share) {
                                clipboard.setText(AnnotatedString(room.code.orEmpty()))
                                app.message.value = "Invite code copied"
                            }
                            Chip(if (view?.isHost == true) "End room" else "Leave", false, glyph = Glyph.Close) { app.resonance.leave() }
                        }
                    }
                }
            }
            if (room.notice.isNotEmpty()) item { T(room.notice, Size.LABEL) }
            item { SwitchRow("Follow the room", room.follow, "Turn off to listen on your own without leaving") { app.resonance.setFollow(it) } }
            item { SectionHeader("People") }
            view?.members.orEmpty().forEach { member ->
                item(key = "m:${member.id}") {
                    Row2(
                        member.name + if (member.you) " (you)" else "",
                        (if (member.online) "Online" else "Away") + if (member.canControl) " · can control playback" else "",
                        leading = { IconTile(Glyph.Person, 34) },
                        onClick = { if (view?.isHost == true && !member.you) managing = member },
                    )
                }
            }
            item { SectionHeader("Shared queue", now.track?.let { "Add current" }) { now.track?.let { t -> app.resonance.send { addSong(it, t.title, t.artist) } } } }
            if (view?.queue.isNullOrEmpty()) item { T("Songs anyone adds appear here.", Size.LABEL, color = ui.muted) }
            view?.queue.orEmpty().forEach { song ->
                item(key = "q:${song.id}") {
                    Row2(
                        song.title, "${song.artist} · added by ${song.addedBy}",
                        onClick = {},
                        trailing = {
                            if (view?.canControl == true) CircleButton(Glyph.Close, "Remove ${song.title}", size = 34) { app.resonance.send { removeSong(it, song.id) } }
                        },
                    )
                }
            }
            item { SectionHeader("Chat", "Write") { dialog = "say" } }
            item {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    reactions.forEach { emoji -> Chip(emoji, false) { app.resonance.send { say(it, "reaction", emoji) } } }
                }
            }
            room.events.takeLast(30).asReversed().forEach { e ->
                item(key = "e:${e.id}") {
                    T(if (e.kind == "system") "${e.name} ${e.body}" else "${e.name}: ${e.body}", Size.BODY, color = if (e.kind == "system") ui.muted else ui.text)
                }
            }
        }
    }

    when (dialog) {
        "create" -> FormDialog("Start a room", listOf(Field("Room name", "Listening room"), Field("Your name in the room")), "Start", onDismiss = { dialog = "" }) { v ->
            if (v[0].isNotBlank() && v[1].isNotBlank()) app.resonance.create(v[0], v[1]) else app.message.value = "Enter both names"
        }
        "join" -> FormDialog("Join a room", listOf(Field("Invite code"), Field("Your name in the room")), "Join", onDismiss = { dialog = "" }) { v ->
            if (v[0].isNotBlank() && v[1].isNotBlank()) app.resonance.join(v[0], v[1]) else app.message.value = "Enter the code and your name"
        }
        "say" -> FormDialog("Message the room", listOf(Field("Message")), "Send", onDismiss = { dialog = "" }) { v ->
            val text = v[0].trim().take(500)
            if (text.isNotEmpty()) app.resonance.send { say(it, "message", text) }
        }
    }
    managing?.let { member ->
        ChooseDialog(
            member.name,
            listOf(
                (if (member.canControl) "Remove co-host" else "Make co-host") to { app.resonance.send { manage(it, member.id, if (member.canControl) "revoke" else "grant") } },
                "Remove from room" to { app.resonance.send { manage(it, member.id, "remove") } },
            ),
            onDismiss = { managing = null },
        )
    }
}
