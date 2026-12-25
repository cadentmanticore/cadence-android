package com.cadentelite.cadence.ui

import android.graphics.Bitmap
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size as GeometrySize
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.cadentelite.cadence.domain.model.Track
import com.cadentelite.cadence.settings.TileStyle

/** Real artwork for a track, or its generated art when there is none. */
@Composable
fun Artwork(track: Track?, modifier: Modifier, shape: Shape = LocalUi.current.shape(0.7f), pixels: Int = 160) {
    val app = LocalApp.current
    val key = app.artwork.key(track)
    val bitmap by produceState<Bitmap?>(app.artwork.cached(key, pixels), key) { value = app.artwork.load(track, pixels) }
    Box(modifier.clip(shape).background(Color(0xFF0A0B12))) {
        bitmap?.let { Image(it.asImageBitmap(), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop) }
    }
}

/** Click with optional long-press and the press-scale micro animation. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun Modifier.tap(label: String? = null, onLong: (() -> Unit)? = null, onClick: () -> Unit): Modifier {
    val ui = LocalUi.current
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val scale by animateFloatAsState(
        if (pressed && ui.s.motion.pressScale && ui.animated) 1f - 0.04f * ui.s.motion.intensity else 1f,
        ui.spec(150), label = "press",
    )
    return graphicsLayer {
        scaleX = scale
        scaleY = scale
    }.combinedClickable(source, androidx.compose.material3.ripple(), onClickLabel = label, onLongClick = onLong, onClick = onClick)
}

@Composable
fun CircleButton(glyph: Glyph, label: String, modifier: Modifier = Modifier, size: Int = 40, feature: Boolean = false, active: Boolean = false, onClick: () -> Unit) {
    val ui = LocalUi.current
    Box(
        modifier.size(size.dp).clip(CircleShape).glass(if (feature) Kind.FEATURE else Kind.CHIP, corner = 9f, selected = active)
            .semantics { contentDescription = label }.tap(label, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Ic(glyph, null, size = size / 2, tint = if (active) ui.onAccent else if (feature) OnFeature else ui.text)
    }
}

/** The black rounded icon square used by library and settings rows. */
@Composable
fun IconTile(glyph: Glyph, size: Int = 40) {
    val ui = LocalUi.current
    val style = ui.s.icons.tile
    var m: Modifier = Modifier.size(size.dp)
    m = when (style) {
        TileStyle.INK -> m.clip(ui.shape(0.6f)).background(Brush.linearGradient(listOf(Color(0xFF23252F), ui.ink)))
            .border(1.dp, Color.White.copy(0.18f), ui.shape(0.6f))
        TileStyle.GLASS -> m.glass(Kind.CHIP, 0.6f)
        TileStyle.BARE -> m
    }
    Box(m, contentAlignment = Alignment.Center) {
        Ic(glyph, null, size = (size * 0.55f).toInt(), tint = if (style == TileStyle.INK) Color.White else ui.text)
    }
}

@Composable
fun Panel(modifier: Modifier = Modifier, kind: Kind = Kind.PANEL, padding: Int = 12, content: @Composable ColumnScope.() -> Unit) {
    val ui = LocalUi.current
    Column(modifier.fillMaxWidth().glass(kind).padding(ui.space(padding)), content = content)
}

@Composable
fun Row2(
    title: String,
    subtitle: String? = null,
    modifier: Modifier = Modifier,
    leading: (@Composable () -> Unit)? = null,
    onClick: (() -> Unit)? = null,
    onLong: (() -> Unit)? = null,
    card: Boolean = true,
    trailing: (@Composable () -> Unit)? = null,
) {
    val ui = LocalUi.current
    var m = modifier.fillMaxWidth()
    if (card) m = m.glass(Kind.PANEL, 0.8f)
    if (onClick != null) m = m.tap(title, onLong, onClick)
    Row(
        m.heightIn(min = (54 * ui.s.geometry.rowHeight).dp).padding(horizontal = 10.dp, vertical = ui.space(6)),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (leading != null) {
            leading()
            Spacer(Modifier.width(12.dp))
        }
        Column(Modifier.weight(1f)) {
            T(title, Size.BODY, lines = 1, weight = 600)
            if (subtitle != null) T(subtitle, Size.CAPTION, color = ui.muted, lines = 2)
        }
        trailing?.invoke()
    }
}

@Composable
fun Chip(label: String, selected: Boolean, modifier: Modifier = Modifier, glyph: Glyph? = null, onClick: () -> Unit) {
    val ui = LocalUi.current
    Row(
        modifier.glass(Kind.CHIP, 9f, selected).tap(label, onClick = onClick).padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val color = if (selected) ui.onAccent else ui.text
        if (glyph != null) {
            Ic(glyph, null, size = 15, tint = color)
            Spacer(Modifier.width(6.dp))
        }
        T(label, Size.LABEL, color = color, lines = 1, weight = 600)
    }
}

@Composable
fun <V> Chips(options: List<V>, selected: V, label: (V) -> String, modifier: Modifier = Modifier, onSelect: (V) -> Unit) {
    Row(modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        options.forEach { Chip(label(it), it == selected) { onSelect(it) } }
    }
}

fun pretty(value: Any): String = value.toString().lowercase().replace('_', ' ').replaceFirstChar { it.uppercase() }

@Composable
fun <V : Enum<V>> ChoiceRow(title: String, options: List<V>, selected: V, onSelect: (V) -> Unit) {
    Column(Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
        T(title, Size.BODY, Modifier.padding(bottom = 6.dp))
        Chips(options, selected, ::pretty, onSelect = onSelect)
    }
}

@Composable
fun SwitchRow(title: String, checked: Boolean, subtitle: String? = null, glyph: Glyph? = null, onChange: (Boolean) -> Unit) {
    val ui = LocalUi.current
    Row(
        Modifier.fillMaxWidth().tap(title) { onChange(!checked) }.padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (glyph != null) {
            IconTile(glyph, 32)
            Spacer(Modifier.width(10.dp))
        }
        Column(Modifier.weight(1f)) {
            T(title, Size.BODY)
            if (subtitle != null) T(subtitle, Size.CAPTION, color = ui.muted)
        }
        Switch(
            checked, onChange,
            colors = SwitchDefaults.colors(checkedTrackColor = ui.accent, checkedThumbColor = ui.onAccent, uncheckedTrackColor = ui.text.copy(0.12f)),
        )
    }
}

@Composable
fun SliderRow(title: String, value: Float, range: ClosedFloatingPointRange<Float>, format: (Float) -> String = { "${(it * 100).toInt()}%" }, onChange: (Float) -> Unit) {
    val ui = LocalUi.current
    Column(Modifier.fillMaxWidth().padding(vertical = 2.dp)) {
        Row {
            T(title, Size.BODY, Modifier.weight(1f))
            T(format(value), Size.LABEL, color = ui.muted)
        }
        Slider(
            value.coerceIn(range.start, range.endInclusive), onChange, valueRange = range,
            modifier = Modifier.height(32.dp).semantics { contentDescription = title },
            colors = SliderDefaults.colors(thumbColor = ui.accent, activeTrackColor = ui.accent, inactiveTrackColor = ui.text.copy(0.18f)),
        )
    }
}

/** Thin seek bar matching the reference, with thick and waveform variants. */
@Composable
fun SeekBar(fraction: Float, color: Color, style: com.cadentelite.cadence.settings.ProgressStyle, modifier: Modifier = Modifier, seed: Int = 1, onSeek: (Float) -> Unit) {
    var drag by remember { mutableStateOf<Float?>(null) }
    val seek by rememberUpdatedState(onSeek)
    val shown = drag ?: fraction.coerceIn(0f, 1f)
    val bars = remember(seed) { kotlin.random.Random(seed).let { r -> FloatArray(64) { 0.2f + r.nextFloat() * 0.8f } } }
    androidx.compose.foundation.Canvas(
        modifier.fillMaxWidth().height(28.dp)
            .semantics {
                contentDescription = "Seek"
                progressBarRangeInfo = ProgressBarRangeInfo(shown, 0f..1f)
                setProgress { seek(it); true }
            }
            .pointerInput(Unit) { detectTapGestures { seek((it.x / size.width).coerceIn(0f, 1f)) } }
            .pointerInput(Unit) {
                detectDragGestures(
                    onDragStart = { drag = (it.x / size.width).coerceIn(0f, 1f) },
                    onDragEnd = { drag?.let(seek); drag = null },
                    onDragCancel = { drag = null },
                ) { change, _ -> drag = (change.position.x / size.width).coerceIn(0f, 1f) }
            },
    ) {
        val mid = size.height / 2
        if (style == com.cadentelite.cadence.settings.ProgressStyle.WAVE) {
            val step = size.width / bars.size
            bars.forEachIndexed { i, h ->
                val played = i / bars.size.toFloat() <= shown
                drawRoundRect(
                    color.copy(alpha = if (played) 1f else 0.28f), Offset(i * step, mid - h * mid * 0.8f),
                    GeometrySize(step * 0.55f, h * mid * 1.6f), CornerRadius(step),
                )
            }
        } else {
            val thick = if (style == com.cadentelite.cadence.settings.ProgressStyle.THICK) 9.dp.toPx() else 3.dp.toPx()
            drawRoundRect(color.copy(0.25f), Offset(0f, mid - thick / 2), GeometrySize(size.width, thick), CornerRadius(thick))
            drawRoundRect(color, Offset(0f, mid - thick / 2), GeometrySize(size.width * shown, thick), CornerRadius(thick))
            drawCircle(color, if (style == com.cadentelite.cadence.settings.ProgressStyle.THICK) 7.dp.toPx() else 5.dp.toPx(), Offset(size.width * shown, mid))
        }
    }
}

fun time(ms: Long): String {
    val s = (ms / 1000).coerceAtLeast(0)
    return if (s >= 3600) "%d:%02d:%02d".format(s / 3600, s / 60 % 60, s % 60) else "%02d:%02d".format(s / 60, s % 60)
}

@Composable
fun EmptyState(glyph: Glyph, title: String, message: String, action: String? = null, onAction: () -> Unit = {}) {
    val ui = LocalUi.current
    Panel(padding = 20) {
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            IconTile(glyph, 56)
            Spacer(Modifier.height(10.dp))
            T(title, Size.HEADING, align = TextAlign.Center)
            T(message, Size.LABEL, color = ui.muted, align = TextAlign.Center)
            if (action != null) {
                Spacer(Modifier.height(12.dp))
                Chip(action, true, onClick = onAction)
            }
        }
    }
}

data class Field(val label: String, val initial: String = "", val secret: Boolean = false)

@Composable
fun FormDialog(title: String, fields: List<Field>, confirm: String, message: String? = null, onDismiss: () -> Unit, onConfirm: (List<String>) -> Unit) {
    val values = remember { fields.map { mutableStateOf(it.initial) } }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { T(title, Size.HEADING) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (message != null) T(message, Size.LABEL)
                fields.forEachIndexed { i, field ->
                    var value by values[i]
                    OutlinedTextField(
                        value, { value = it }, label = { T(field.label, Size.LABEL) }, singleLine = !field.label.contains("Lyrics"), maxLines = 8,
                        visualTransformation = if (field.secret) PasswordVisualTransformation() else VisualTransformation.None,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        },
        confirmButton = { TextButton({ onConfirm(values.map { it.value }); onDismiss() }) { T(confirm, Size.LABEL) } },
        dismissButton = { TextButton(onDismiss) { T("Cancel", Size.LABEL) } },
    )
}

@Composable
fun ChooseDialog(title: String, options: List<Pair<String, () -> Unit>>, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { T(title, Size.HEADING, lines = 2) },
        text = {
            androidx.compose.foundation.lazy.LazyColumn(Modifier.heightIn(max = 420.dp)) {
                items(options.size) { i ->
                    T(options[i].first, Size.BODY, Modifier.fillMaxWidth().tap { onDismiss(); options[i].second() }.padding(vertical = 12.dp))
                }
            }
        },
        confirmButton = { TextButton(onDismiss) { T("Close", Size.LABEL) } },
    )
}

private val swatches = listOf(
    0xFF000000, 0xFF14161F, 0xFF3A3D4A, 0xFF8E92B8, 0xFFCDD0E0, 0xFFFFFFFF, 0xFFB3263B, 0xFFE8743B, 0xFFD9B44A,
    0xFF2FA57E, 0xFF1F9BB5, 0xFF2D5BD0, 0xFF6C4BC4, 0xFFB0508C, 0xFFF4C6D4, 0xFFF3E8CF,
)

/** Swatches plus hue, saturation and brightness sliders. */
@Composable
fun ColorControl(title: String, color: Long, onChange: (Long) -> Unit) {
    val ui = LocalUi.current
    var open by remember { mutableStateOf(false) }
    Column {
        Row(Modifier.fillMaxWidth().tap(title) { open = !open }.padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            T(title, Size.BODY, Modifier.weight(1f))
            if (color == 0L) T("Theme", Size.LABEL, color = ui.muted)
            else Box(Modifier.size(28.dp).clip(CircleShape).background(Color(color)).border(1.dp, ui.muted, CircleShape))
        }
        if (open) {
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                swatches.forEach { c ->
                    Box(Modifier.size(34.dp).clip(CircleShape).background(Color(c)).border(1.dp, ui.muted, CircleShape).tap("Choose color") { onChange(c) })
                }
            }
            val hsv = FloatArray(3).also { android.graphics.Color.colorToHSV(color.toInt(), it) }
            fun emit(i: Int, v: Float) {
                hsv[i] = v
                onChange(android.graphics.Color.HSVToColor(hsv).toLong() and 0xFFFFFFFF)
            }
            SliderRow("Hue", hsv[0], 0f..360f, { "${it.toInt()}°" }) { emit(0, it) }
            SliderRow("Saturation", hsv[1], 0f..1f) { emit(1, it) }
            SliderRow("Brightness", hsv[2], 0f..1f) { emit(2, it) }
        }
    }
}

fun Color.toLongArgb(): Long = toArgb().toLong() and 0xFFFFFFFF
