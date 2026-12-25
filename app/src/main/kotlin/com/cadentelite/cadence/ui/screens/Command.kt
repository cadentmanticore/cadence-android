package com.cadentelite.cadence.ui.screens

import android.app.StatusBarManager
import android.content.ComponentName
import android.content.Intent
import android.graphics.drawable.Icon
import android.os.Build
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.OutlinedTextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.cadentelite.cadence.command.Actions
import com.cadentelite.cadence.gestures.GestureEngine
import com.cadentelite.cadence.gestures.GestureKind
import com.cadentelite.cadence.gestures.GestureTarget
import com.cadentelite.cadence.gestures.cadenceGestures
import com.cadentelite.cadence.modes.ListeningModes
import com.cadentelite.cadence.settings.AutoRule
import com.cadentelite.cadence.settings.CadenceJson
import com.cadentelite.cadence.settings.ModeSpec
import com.cadentelite.cadence.tiles.TileKind
import com.cadentelite.cadence.ui.*
import com.cadentelite.cadence.widgets.ActionWidget
import kotlinx.serialization.encodeToString

private fun share(context: android.content.Context, text: String) = context.startActivity(
    Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text), "Export"),
)

@Composable
fun ModesScreen() {
    val app = LocalApp.current
    val ui = LocalUi.current
    val nav = LocalNav.current
    val context = LocalContext.current
    var saving by remember { mutableStateOf(false) }
    var importing by remember { mutableStateOf(false) }
    var rule by remember { mutableStateOf<ModeSpec?>(null) }
    val s = ui.s

    Page("Listening Modes") {
        item {
            SwitchRow("Automatic modes", s.autoModes, "Applies your time rules when you open Cadence. Off unless you turn it on.") { on ->
                app.settings.update { it.copy(autoModes = on) }
            }
        }
        items(s.autoRules, key = { "rule-${it.modeId}" }) { r ->
            Row2("${ListeningModes.all(s).firstOrNull { it.id == r.modeId }?.name ?: r.modeId} · ${r.fromHour}:00–${r.toHour}:00", "Tap to remove this rule",
                onClick = { app.settings.update { it.copy(autoRules = it.autoRules - r) } })
        }
        if (s.modeId.isNotEmpty()) item { Chip("Turn mode off and restore", true) { app.settings.update(ListeningModes::clear) } }
        items(ListeningModes.all(s), key = { it.id }) { mode ->
            val active = s.modeId == mode.id
            Row2(
                mode.name + if (active) "  ·  On" else "", mode.description,
                leading = { IconTile(if (active) Glyph.Check else Glyph.Spark, 34) },
                onClick = { Actions.run(if (active) "mode_off" else "mode_${mode.id}", context, app, nav::go).also {
                    // Custom ids are not fixed actions, so apply them directly.
                    if (!active && s.customModes.any { it.id == mode.id }) app.settings.update { ListeningModes.activate(it, mode.id) }
                } },
                onLong = { rule = mode },
            )
        }
        item { T("Long-press a mode to schedule, export or delete it.", Size.CAPTION, color = ui.muted) }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Chip("Save current as mode", false) { saving = true }
                Chip("Import", false) { importing = true }
            }
        }
    }
    if (saving) FormDialog("New mode", listOf(Field("Name")), "Save", onDismiss = { saving = false }) { v ->
        val name = v[0].trim().ifEmpty { "My mode" }
        app.settings.update { it.copy(customModes = it.customModes + ListeningModes.snapshot(it, "c${System.currentTimeMillis()}", name)) }
    }
    if (importing) FormDialog("Import mode", listOf(Field("Mode JSON")), "Import", onDismiss = { importing = false }) { v ->
        runCatching { CadenceJson.decodeFromString<ModeSpec>(v[0]) }
            .onSuccess { m -> app.settings.update { it.copy(customModes = it.customModes + m.copy(id = "c${System.currentTimeMillis()}")) } }
            .onFailure { app.message.value = "That is not a Cadence mode" }
    }
    rule?.let { mode ->
        val windows = listOf("Morning 6–12" to (6 to 12), "Afternoon 12–18" to (12 to 18), "Evening 18–22" to (18 to 22), "Night 22–6" to (22 to 6))
        val options = windows.map { (label, hours) ->
            "Schedule: $label" to { app.settings.update { st -> st.copy(autoRules = st.autoRules.filter { it.modeId != mode.id } + AutoRule(mode.id, hours.first, hours.second)) } }
        } + ("Export" to { share(context, CadenceJson.encodeToString(mode)) }) +
            if (s.customModes.any { it.id == mode.id }) listOf("Delete" to { app.settings.update { st -> ListeningModes.clear(st).let { c -> c.copy(customModes = c.customModes.filter { it.id != mode.id }) } } }) else emptyList()
        ChooseDialog(mode.name, options) { rule = null }
    }
}

@Composable
fun GestureStudioScreen() {
    val app = LocalApp.current
    val ui = LocalUi.current
    val nav = LocalNav.current
    var target by rememberSaveable { mutableStateOf(GestureTarget.PILL) }
    var choosing by remember { mutableStateOf<GestureKind?>(null) }
    var group by remember { mutableStateOf<String?>(null) }
    var importing by remember { mutableStateOf(false) }
    val context = LocalContext.current

    Page("Gesture editor") {
        item { Chips(GestureTarget.entries, target, { it.title }) { target = it } }
        item {
            Panel(Modifier.cadenceGestures(target), padding = 28) {
                T("Test pad · ${target.title}", Size.HEADING)
                T("Gestures here run the real action.", Size.CAPTION, color = ui.muted)
            }
        }
        items(GestureEngine.conflicts(ui.s, target)) { T("⚠ $it", Size.CAPTION, color = ui.muted) }
        items(GestureKind.entries, key = { it.id }) { kind ->
            Row2(kind.title, Actions.get(GestureEngine.action(ui.s, target, kind)).label, onClick = { choosing = kind })
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Chip("Defaults", false) { app.settings.update { it.copy(gestureMap = emptyMap(), gestures = com.cadentelite.cadence.settings.Gestures()) } }
                Chip("Export", false) { share(context, CadenceJson.encodeToString(ui.s.gestureMap)) }
                Chip("Import", false) { importing = true }
                Chip("Catalogue", false) { nav.go("gestureCatalog") }
            }
        }
    }
    choosing?.let { kind ->
        val chosen = group
        if (chosen == null) {
            ChooseDialogKeep("Action type", Actions.all.map { it.group }.distinct(), { group = it }) { choosing = null }
        } else {
            val actions = Actions.all.filter { it.group == chosen }
            ChooseDialogKeep(chosen, actions.map { it.label }, { label ->
                val id = actions.first { it.label == label }.id
                app.settings.update { it.copy(gestureMap = it.gestureMap + (GestureEngine.key(target, kind) to id)) }
                choosing = null
                group = null
            }) { choosing = null; group = null }
        }
    }
    if (importing) FormDialog("Import gestures", listOf(Field("Gesture JSON")), "Import", onDismiss = { importing = false }) { v ->
        runCatching { CadenceJson.decodeFromString<Map<String, String>>(v[0]) }
            .onSuccess { map -> app.settings.update { it.copy(gestureMap = map) } }
            .onFailure { app.message.value = "That is not a gesture profile" }
    }
}

/** A chooser that stays open so the caller can show a second level. */
@Composable
private fun ChooseDialogKeep(title: String, options: List<String>, onPick: (String) -> Unit, onDismiss: () -> Unit) {
    androidx.compose.material3.AlertDialog(
        onDismissRequest = onDismiss,
        title = { T(title, Size.HEADING) },
        text = {
            androidx.compose.foundation.lazy.LazyColumn {
                items(options) { o -> T(o, Size.BODY, Modifier.fillMaxWidth().tap(o) { onPick(o) }.then(Modifier), lines = 1) }
            }
        },
        confirmButton = { androidx.compose.material3.TextButton(onDismiss) { T("Close", Size.LABEL) } },
    )
}

@Composable
fun GestureCatalogScreen() {
    val ui = LocalUi.current
    var query by rememberSaveable { mutableStateOf("") }
    val actions = remember { Actions.all.filter { it.id != "none" } }
    val rows = remember(query) {
        val all = GestureTarget.entries.flatMap { t -> GestureKind.entries.flatMap { k -> actions.map { a -> Triple(t, k, a) } } }
        val words = query.lowercase().split(' ').filter { it.isNotBlank() }
        if (words.isEmpty()) all else all.filter { (t, k, a) -> "${t.title} ${k.title} ${a.label}".lowercase().let { text -> words.all { it in text } } }
    }
    Page("Gesture catalogue") {
        item { OutlinedTextField(query, { query = it }, Modifier.fillMaxWidth(), singleLine = true, label = { T("Search surface, gesture or action", Size.LABEL) }) }
        item { T("${rows.size} of ${GestureEngine.combinationCount(Actions.all.size)} assignable combinations", Size.CAPTION, color = ui.muted) }
        items(rows.size) { i ->
            val (t, k, a) = rows[i]
            T("${t.title} · ${k.title} → ${a.label}", Size.LABEL, lines = 2)
        }
    }
}

@Composable
fun TilesScreen() {
    val context = LocalContext.current
    val app = LocalApp.current
    Page("Quick Settings tiles") {
        item {
            T(
                if (Build.VERSION.SDK_INT >= 33) "Tap a tile to ask Android to add it. You can rearrange tiles in the system editor."
                else "Swipe down twice, tap the pencil, then drag Cadence tiles into the panel.",
                Size.LABEL,
            )
        }
        items(TileKind.entries, key = { it.name }) { tile ->
            Row2(tile.label, tile.description, leading = { IconTile(Glyph.Widgets, 34) }, onClick = {
                if (Build.VERSION.SDK_INT >= 33) {
                    context.getSystemService(StatusBarManager::class.java).requestAddTileService(
                        ComponentName(context, tile.service), tile.label, Icon.createWithResource(context, tile.icon), context.mainExecutor,
                    ) { result -> if (result == StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_ALREADY_ADDED) app.message.value = "Already added" }
                } else {
                    app.message.value = "Add it from the Quick Settings editor"
                }
            })
        }
    }
}

@Composable
fun ActionWidgetsScreen() {
    val context = LocalContext.current
    val app = LocalApp.current
    var query by rememberSaveable { mutableStateOf("") }
    val list = ActionWidget.variants().filter { "${it.group} ${it.label}".contains(query.trim(), true) }
    Page("Action widgets") {
        item { OutlinedTextField(query, { query = it }, Modifier.fillMaxWidth(), singleLine = true, label = { T("Search ${ActionWidget.variants().size} actions", Size.LABEL) }) }
        items(list, key = { it.id }) { a ->
            Row2(a.label, a.group, onClick = {
                if (!ActionWidget.requestPin(context, a.id)) app.message.value = "Your launcher cannot pin widgets. Add “Cadence action” from its widget list."
            })
        }
    }
}
