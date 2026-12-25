package com.cadentelite.cadence.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.cadentelite.cadence.settings.History
import com.cadentelite.cadence.settings.HomeLayout
import com.cadentelite.cadence.ui.*
import kotlin.math.roundToInt

@Composable
fun HomeEditorScreen() {
    val app = LocalApp.current
    val ui = LocalUi.current
    val clipboard = LocalClipboardManager.current
    var history by remember { mutableStateOf(History(app.settings.value.home.normalized())) }
    var dragging by remember { mutableIntStateOf(-1) }
    var offset by remember { mutableFloatStateOf(0f) }
    var rowHeight by remember { mutableIntStateOf(0) }
    var naming by remember { mutableStateOf(false) }
    var importing by remember { mutableStateOf(false) }
    val gap = with(LocalDensity.current) { 6.dp.toPx() }

    fun persist() = app.settings.update { it.copy(home = history.present) }
    fun apply(next: HomeLayout) { history = history.push(next.normalized()); persist() }

    val layout = history.present
    val step = rowHeight + gap
    val target = if (dragging < 0 || rowHeight == 0) -1 else (dragging + (offset / step).roundToInt()).coerceIn(0, layout.order.lastIndex)
    val saved = ui.s.savedHomeLayouts

    Page("Home Screen") {
        item { T("Drag the handle to reorder. Changes apply to Home immediately.", Size.LABEL, color = ui.muted) }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Chip("Undo", false, Modifier.alpha(if (history.canUndo) 1f else 0.4f)) { history = history.undo(); persist() }
                Chip("Redo", false, Modifier.alpha(if (history.canRedo) 1f else 0.4f)) { history = history.redo(); persist() }
                Chip("Reset", false, glyph = Glyph.Refresh) { apply(HomeLayout()) }
            }
        }
        // A plain Column keeps every row composed, so a dragged row is never recycled mid-gesture.
        item {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                layout.order.forEachIndexed { index, section ->
                    val current = rememberUpdatedState(index)
                    val shown = section !in layout.hidden
                    val shift = when {
                        dragging < 0 || index == dragging -> 0f
                        index in (dragging + 1)..target -> -step
                        index in target until dragging -> step
                        else -> 0f
                    }
                    androidx.compose.runtime.key(section) {
                        Column(
                            Modifier.fillMaxWidth().zIndex(if (index == dragging) 1f else 0f)
                                .graphicsLayer { translationY = if (index == dragging) offset else shift }
                                .onSizeChanged { rowHeight = it.height },
                        ) {
                            Row(
                                Modifier.fillMaxWidth().glass(if (index == dragging) Kind.FEATURE else Kind.PANEL).padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                val rowColor = if (index == dragging) OnFeature else ui.text
                                Box(
                                    Modifier.size(48.dp).testTag("drag-${section.name}")
                                        .semantics {
                                            contentDescription = "Reorder ${section.label}"
                                            customActions = listOf(
                                                CustomAccessibilityAction("Move up") { apply(history.present.move(current.value, current.value - 1)); true },
                                                CustomAccessibilityAction("Move down") { apply(history.present.move(current.value, current.value + 1)); true },
                                            )
                                        }
                                        .pointerInput(section) {
                                            detectDragGestures(
                                                onDragStart = { dragging = current.value; offset = 0f },
                                                onDragEnd = {
                                                    val size = rowHeight + gap
                                                    if (dragging >= 0 && size > 0) {
                                                        val to = (dragging + (offset / size).roundToInt()).coerceIn(0, history.present.order.lastIndex)
                                                        apply(history.present.move(dragging, to))
                                                    }
                                                    dragging = -1
                                                },
                                                onDragCancel = { dragging = -1 },
                                            ) { change, amount -> change.consume(); offset += amount.y }
                                        },
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        repeat(3) { Box(Modifier.width(18.dp).height(2.dp).background(rowColor.copy(alpha = 0.7f))) }
                                    }
                                }
                                Spacer(Modifier.width(8.dp))
                                Column(Modifier.weight(1f).alpha(if (shown) 1f else 0.45f)) {
                                    T(section.label, Size.BODY, color = rowColor, weight = 700)
                                    T(if (shown) section.detail else "Hidden", Size.CAPTION, color = rowColor.copy(alpha = 0.65f))
                                }
                                Chip(if (shown) "Hide" else "Show", false) { apply(history.present.toggle(section)) }
                            }
                        }
                    }
                }
            }
        }
        item { SectionHeader("Saved layouts") }
        saved.forEach { (name, preset) ->
            item(key = "preset:$name") {
                Row2(
                    name, "${preset.visible.size} sections shown" + if (preset == layout) " · current" else "",
                    onClick = { apply(preset) },
                    trailing = {
                        CircleButton(Glyph.Delete, "Delete layout $name", size = 34) {
                            app.settings.update { it.copy(savedHomeLayouts = it.savedHomeLayouts - name) }
                        }
                    },
                )
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Chip("Save as…", false, glyph = Glyph.Add) { naming = true }
                Chip("Copy", false, glyph = Glyph.Share) {
                    clipboard.setText(AnnotatedString(layout.export()))
                    app.message.value = "Layout copied to the clipboard"
                }
                Chip("Import", false, glyph = Glyph.Download) { importing = true }
            }
        }
    }

    if (naming) FormDialog("Save layout", listOf(Field("Name", "My layout ${saved.size + 1}")), "Save", onDismiss = { naming = false }) { v ->
        val name = v[0].trim().take(40)
        if (name.isNotEmpty()) app.settings.update { it.copy(savedHomeLayouts = it.savedHomeLayouts + (name to layout)) }
    }
    if (importing) FormDialog("Import layout", listOf(Field("Paste layout text")), "Import", onDismiss = { importing = false }) { v ->
        val imported = HomeLayout.import(v[0])
        if (imported == null) app.message.value = "That is not a Cadence home layout" else apply(imported)
    }
}
