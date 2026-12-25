package com.cadentelite.cadence.ui.screens

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.media.MediaRecorder
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.cadentelite.cadence.domain.model.Track
import com.cadentelite.cadence.recognition.AudD
import com.cadentelite.cadence.settings.Recognized
import com.cadentelite.cadence.social.matchTrack
import com.cadentelite.cadence.ui.*
import java.io.File
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val TOKEN = "audd_token"
private const val SECONDS = 9

private sealed interface Phase {
    data object Idle : Phase
    data class Listening(val elapsed: Int) : Phase
    data object Identifying : Phase
    data object NoMatch : Phase
    data class Found(val song: Recognized) : Phase
    data class Failed(val reason: String) : Phase
}

/** Records a short clip to the app cache. The recorder is always released, including on cancel. */
private suspend fun record(context: Context, file: File, tick: (Int) -> Unit) {
    @Suppress("DEPRECATION")
    val recorder = if (Build.VERSION.SDK_INT >= 31) MediaRecorder(context) else MediaRecorder()
    try {
        recorder.setAudioSource(MediaRecorder.AudioSource.MIC)
        recorder.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
        recorder.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
        recorder.setAudioSamplingRate(44_100)
        recorder.setAudioEncodingBitRate(128_000)
        recorder.setOutputFile(file.absolutePath)
        recorder.prepare()
        recorder.start()
        repeat(SECONDS) { tick(it); delay(1000) }
        recorder.stop()
    } finally {
        recorder.release()
    }
}

@Composable
fun RecognizeScreen() {
    val app = LocalApp.current
    val ui = LocalUi.current
    val nav = LocalNav.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var configured by remember { mutableStateOf(!app.secrets.get(TOKEN).isNullOrEmpty()) }
    var editing by remember { mutableStateOf(false) }
    var phase by remember { mutableStateOf<Phase>(Phase.Idle) }
    var picked by remember { mutableStateOf<Recognized?>(null) }
    var addTo by remember { mutableStateOf<Track?>(null) }
    val library = rememberLibrary()
    val playlists by app.music.playlists.collectAsState(emptyList())

    fun listen() {
        val token = app.secrets.get(TOKEN).orEmpty()
        app.player.pause()
        scope.launch {
            val clip = File(context.cacheDir, "recognize.m4a")
            phase = try {
                record(context, clip) { phase = Phase.Listening(it) }
                phase = Phase.Identifying
                val song = withContext(Dispatchers.IO) { AudD(app.http).identify(clip, token) }
                if (song == null) {
                    Phase.NoMatch
                } else {
                    app.settings.update { s -> s.copy(recognitions = (listOf(song) + s.recognitions).take(50)) }
                    Phase.Found(song)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Phase.Failed(e.message ?: "The microphone is not available")
            } finally {
                clip.delete()
            }
        }
    }

    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) listen() else phase = Phase.Failed("Microphone permission is needed to listen. Nothing was recorded.")
    }
    fun start() {
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) listen()
        else permission.launch(Manifest.permission.RECORD_AUDIO)
    }

    Page("Recognition") {
        item {
            Panel(padding = 16) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (!configured) {
                        T("Not set up", Size.HEADING)
                        T(
                            "Recognition uses AudD, a paid third-party service with a free allowance. Create a token at dashboard.audd.io and add it here. It is stored encrypted on this device.",
                            Size.LABEL, color = ui.muted,
                        )
                        Chip("Add API token", true, glyph = Glyph.Lock) { editing = true }
                    } else {
                        when (val p = phase) {
                            Phase.Idle -> T("Hold the phone near the music", Size.HEADING)
                            is Phase.Listening -> {
                                T("Listening… ${SECONDS - p.elapsed} s", Size.HEADING)
                                LinearProgressIndicator(progress = { (p.elapsed + 1f) / SECONDS }, color = ui.accent)
                            }
                            Phase.Identifying -> { T("Identifying…", Size.HEADING); LinearProgressIndicator(color = ui.accent) }
                            Phase.NoMatch -> T("No match found. Try again closer to the speaker.", Size.BODY)
                            is Phase.Found -> {
                                T(p.song.title, Size.TITLE)
                                T(listOf(p.song.artist, p.song.album).filter { it.isNotEmpty() }.joinToString(" · "), Size.LABEL, color = ui.muted)
                                Chip("Play or save", true, glyph = Glyph.Play) { picked = p.song }
                            }
                            is Phase.Failed -> T(p.reason, Size.BODY)
                        }
                        val busy = phase is Phase.Listening || phase is Phase.Identifying
                        if (!busy) Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Chip("Listen", true, glyph = Glyph.Radio) { start() }
                            Chip("Change token", false, Modifier) { editing = true }
                        }
                        T("A $SECONDS-second clip is sent to AudD, then deleted from this device.", Size.CAPTION, color = ui.muted)
                    }
                }
            }
        }
        item { SectionHeader("History", if (ui.s.recognitions.isEmpty()) null else "Clear") { app.settings.update { it.copy(recognitions = emptyList()) } } }
        if (ui.s.recognitions.isEmpty()) item { T("Songs you identify appear here.", Size.LABEL, color = ui.muted) }
        ui.s.recognitions.forEachIndexed { i, song ->
            item(key = "r:$i:${song.at}") {
                Row2(song.title, song.artist, leading = { IconTile(Glyph.Music, 34) }, onClick = { picked = song })
            }
        }
    }

    if (editing) FormDialog("AudD API token", listOf(Field("Token (leave empty to remove)", secret = true)), "Save", onDismiss = { editing = false }) { v ->
        app.secrets.put(TOKEN, v[0].trim())
        configured = v[0].isNotBlank()
        phase = Phase.Idle
    }
    picked?.let { song ->
        val match = matchTrack(library, song.title, song.artist)
        ChooseDialog(
            "${song.title} — ${song.artist}",
            buildList {
                if (match != null) {
                    add("Play from your library" to { app.player.play(listOf(match)) })
                    add("Add to a playlist" to { addTo = match })
                } else {
                    add("Not in your library — open Search" to { nav.go("search") })
                }
            },
            onDismiss = { picked = null },
        )
    }
    addTo?.let { track ->
        ChooseDialog(
            if (playlists.isEmpty()) "Create a playlist first" else "Add to playlist",
            playlists.map { list -> list.name to { scope.launch { app.music.addToPlaylist(list.id, track) }; Unit } },
            onDismiss = { addTo = null },
        )
    }
}
