package com.cadentelite.cadence.ui.screens

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.cadentelite.cadence.settings.*
import com.cadentelite.cadence.ui.*
import java.io.File
import kotlinx.serialization.encodeToString

private val percent = { v: Float -> "${(v * 100).toInt()}%" }
private val dp = { v: Float -> "${v.toInt()} dp" }

@Composable
private fun edit(): ((Settings) -> Settings) -> Unit {
    val app = LocalApp.current
    return { change -> app.settings.update(change) }
}

/** A miniature of a theme: backdrop, a glass card, accent control and navigation pill. */
@Composable
private fun ThemePreview(theme: ThemeSpec, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val ui = LocalUi.current
    Column(modifier.tap("Apply ${theme.name}", onClick = onClick), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            Modifier.fillMaxWidth().aspectRatio(0.78f).clip(RoundedCornerShape((theme.corner * 0.8f).dp))
                .background(Brush.linearGradient(listOf(Color(theme.bg3), Color(theme.bg1), Color(theme.bg2))))
                .then(if (selected) Modifier.glass(Kind.CHIP, 0.8f, tinted = false) else Modifier),
        ) {
            val card = RoundedCornerShape((theme.corner * 0.45f).dp)
            Column(Modifier.padding(8.dp)) {
                Box(Modifier.fillMaxWidth().aspectRatio(1.5f).clip(card).background(Color(theme.ink)), contentAlignment = Alignment.Center) {
                    Box(Modifier.size(22.dp).clip(CircleShape).background(Brush.verticalGradient(listOf(Color(theme.bg3), Color(theme.ink)))))
                }
                Spacer(Modifier.height(5.dp))
                repeat(2) {
                    Box(Modifier.padding(bottom = 4.dp).fillMaxWidth().height(10.dp).clip(card).background(Color(theme.surface).copy(if (theme.dark) 0.3f else 0.75f)))
                }
                Box(Modifier.size(28.dp, 8.dp).clip(CircleShape).background(Color(theme.accent)))
            }
            if (selected) Box(Modifier.align(Alignment.BottomEnd).padding(6.dp).size(22.dp).clip(CircleShape).background(Color.Black), contentAlignment = Alignment.Center) {
                Ic(Glyph.Check, "Selected", size = 14, tint = Color.White)
            }
        }
        T(theme.name, Size.CAPTION, lines = 1, color = ui.text, weight = if (selected) 800 else 500)
    }
}

@Composable
fun ThemeGalleryScreen() {
    val app = LocalApp.current
    val nav = LocalNav.current
    val ui = LocalUi.current
    val context = LocalContext.current
    val systemDark = isSystemInDarkTheme()
    val update = edit()
    val scope = ui.s.scope
    val themes = Themes.all(ui.s)
    fun apply(id: String) {
        update { Themes.apply(it, id, systemDark) }
        if (app.settings.value.scope.appIcon) setAppIcon(context, iconFor(Themes.resolve(app.settings.value, systemDark)))
        com.cadentelite.cadence.widgets.Widgets.refresh(context)
    }
    val import = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) {
            val theme = runCatching {
                val text = context.contentResolver.openInputStream(uri)!!.use { it.readBytes().take(20_000).toByteArray().decodeToString() }
                CadenceJson.decodeFromString<ThemeSpec>(text)
            }.getOrNull()
            if (theme == null) app.message.value = "That file is not a Cadence theme" else {
                val safe = theme.copy(id = "custom_${System.currentTimeMillis()}", name = theme.name.take(40), corner = theme.corner.coerceIn(0f, 40f))
                update { it.copy(customThemes = it.customThemes + safe) }
                app.message.value = "Imported ${safe.name}"
            }
        }
    }

    Page("Theme Gallery") {
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Chip("System", ui.s.themeId == Themes.SYSTEM_ID) { apply(Themes.SYSTEM_ID) }
                Chip("Import", false) { import.launch(arrayOf("*/*")) }
                Chip("Edit current", false, glyph = Glyph.Edit) { nav.go("themeEditor/${ui.theme.id}") }
                Chip("Reset", false) { apply("liquid_silver") }
            }
        }
        items(themes.chunked(3)) { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                row.forEach { t -> ThemePreview(t, t.id == ui.s.themeId, Modifier.weight(1f)) { apply(t.id) } }
                repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
        item {
            Panel {
                T("Applying a theme also changes", Size.HEADING)
                fun set(change: (ApplyScope) -> ApplyScope) = update { it.copy(scope = change(it.scope)) }
                SwitchRow("App icon", scope.appIcon) { v -> set { it.copy(appIcon = v) } }
                SwitchRow("Player", scope.player) { v -> set { it.copy(player = v) } }
                SwitchRow("Widgets", scope.widgets) { v -> set { it.copy(widgets = v) } }
                SwitchRow("Notification accent", scope.notification, "Android colors media notifications from the artwork") { v -> set { it.copy(notification = v) } }
                SwitchRow("Lyrics", scope.lyrics) { v -> set { it.copy(lyrics = v) } }
                SwitchRow("Navigation style", scope.navigation) { v -> set { it.copy(navigation = v) } }
                SwitchRow("System bars", scope.systemBars) { v -> set { it.copy(systemBars = v) } }
            }
        }
    }
}

@Composable
fun ThemeEditorScreen(sourceId: String) {
    val app = LocalApp.current
    val nav = LocalNav.current
    val context = LocalContext.current
    val ui = LocalUi.current
    val update = edit()
    val systemDark = isSystemInDarkTheme()
    val source = remember(sourceId) { Themes.resolve(app.settings.value, systemDark, sourceId) }
    val isCustom = ui.s.customThemes.any { it.id == source.id }
    var draft by remember { mutableStateOf(if (isCustom) source else source.copy(id = "custom_${System.currentTimeMillis()}", name = "${source.name} copy")) }
    var renaming by remember { mutableStateOf(false) }
    val export = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri: Uri? ->
        uri?.let {
            app.message.value = runCatching { app.writeText(it, CadenceJson.encodeToString(draft)) }.fold({ "Theme exported" }, { "Export failed" })
        }
    }
    fun save() {
        update { s -> s.copy(customThemes = s.customThemes.filterNot { it.id == draft.id } + draft) }
        update { Themes.apply(it, draft.id, systemDark) }
    }

    Page("Theme Editor") {
        item { Row2(draft.name, "Tap to rename", onClick = { renaming = true }) }
        item { Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) { ThemePreview(draft, false, Modifier.size(150.dp, 215.dp)) {} } }
        item {
            Panel {
                SwitchRow("Dark theme", draft.dark) { draft = draft.copy(dark = it) }
                ColorControl("Background", draft.bg1) { draft = draft.copy(bg1 = it) }
                ColorControl("Background shade", draft.bg2) { draft = draft.copy(bg2 = it) }
                ColorControl("Background light", draft.bg3) { draft = draft.copy(bg3 = it) }
                ColorControl("Glass surface", draft.surface) { draft = draft.copy(surface = it) }
                ColorControl("Text", draft.text) { draft = draft.copy(text = it) }
                ColorControl("Secondary text", draft.muted) { draft = draft.copy(muted = it) }
                ColorControl("Accent", draft.accent) { draft = draft.copy(accent = it) }
                ColorControl("Text on accent", draft.onAccent) { draft = draft.copy(onAccent = it) }
                ColorControl("Feature cards", draft.ink) { draft = draft.copy(ink = it) }
            }
        }
        item {
            Panel {
                ChoiceRow("Material", Material.entries, draft.material) { draft = draft.copy(material = it) }
                ChoiceRow("Font", FontChoice.entries - FontChoice.CUSTOM, draft.font) { draft = draft.copy(font = it) }
                ChoiceRow("Player layout", PlayerLayout.entries, draft.player) { draft = draft.copy(player = it) }
                ChoiceRow("Progress bar", ProgressStyle.entries, draft.progress) { draft = draft.copy(progress = it) }
                ChoiceRow("Navigation", NavStyle.entries, draft.nav) { draft = draft.copy(nav = it) }
                ChoiceRow("Icon tiles", TileStyle.entries, draft.tile) { draft = draft.copy(tile = it) }
                SliderRow("Corner radius", draft.corner, 0f..36f, dp) { draft = draft.copy(corner = it) }
                SliderRow("Reflections", draft.reflection, 0f..1f) { draft = draft.copy(reflection = it) }
                SliderRow("Artwork atmosphere", draft.artOpacity, 0f..1f) { draft = draft.copy(artOpacity = it) }
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Chip("Save & apply", true) { save() }
                Chip("Export", false) { save(); export.launch("${draft.name}.cadence-theme.json") }
                Chip("Duplicate", false) {
                    draft = draft.copy(id = "custom_${System.currentTimeMillis()}", name = "${draft.name} copy")
                    save()
                }
                if (isCustom) Chip("Delete", false, glyph = Glyph.Delete) {
                    update { s -> s.copy(customThemes = s.customThemes.filterNot { it.id == draft.id }, themeId = if (s.themeId == draft.id) "liquid_silver" else s.themeId) }
                    nav.back()
                }
            }
        }
    }
    if (renaming) FormDialog("Theme name", listOf(Field("Name", draft.name)), "Rename", onDismiss = { renaming = false }) { v ->
        if (v[0].isNotBlank()) draft = draft.copy(name = v[0].take(40))
    }
}

@Composable
fun GlassStudioScreen() {
    val ui = LocalUi.current
    val update = edit()
    val g = ui.s.glass
    fun set(change: (Glass) -> Glass) = update { it.copy(glass = change(it.glass)) }
    Page("Glass Studio") {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row2("Panel material", "Lists and settings", leading = { IconTile(Glyph.Glass) })
                Panel(kind = Kind.FEATURE) { T("Feature material", Size.HEADING, color = OnFeature); T("Now playing and hero cards", Size.CAPTION, color = OnFeatureMuted) }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { Chip("Chip", false) {}; Chip("Selected", true) {} }
            }
        }
        item {
            Panel {
                ChoiceRow("Surface style", Material.entries, g.material) { v -> set { it.copy(material = v) } }
                SliderRow("Blur (navigation, Android 12+)", g.blur, 0f..1f) { v -> set { it.copy(blur = v) } }
                SliderRow("Opacity", g.opacity, 0f..1f) { v -> set { it.copy(opacity = v) } }
                SliderRow("Reflections", g.reflection, 0f..1f) { v -> set { it.copy(reflection = v) } }
                SliderRow("Soft highlights", g.highlight, 0f..1f) { v -> set { it.copy(highlight = v) } }
                SliderRow("Inner borders", g.border, 0f..1f) { v -> set { it.copy(border = v) } }
                SliderRow("Depth", g.depth, 0f..1f) { v -> set { it.copy(depth = v) } }
                Chip("Reset glass", false) { set { Glass() } }
            }
        }
    }
}

@Composable
fun BackgroundStudioScreen() {
    val ui = LocalUi.current
    val context = LocalContext.current
    val update = edit()
    val b = ui.s.backdrop
    var naming by remember { mutableStateOf(false) }
    fun set(change: (Backdrop) -> Backdrop) = update { it.copy(backdrop = change(it.backdrop)) }
    val pick = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        uri?.let {
            // Keep a private copy so the background survives the source being moved or revoked.
            runCatching {
                val target = File(context.filesDir, "background_${System.currentTimeMillis()}.img")
                context.contentResolver.openInputStream(it)!!.use { input -> target.outputStream().use(input::copyTo) }
                set { s -> s.copy(mode = BgMode.IMAGE, imageUri = target.absolutePath) }
            }
        }
    }
    Page("Background Studio") {
        item {
            Panel {
                ChoiceRow("Source", BgMode.entries, b.mode) { v -> if (v == BgMode.IMAGE && b.imageUri.isEmpty()) pick.launch(arrayOf("image/*")) else set { it.copy(mode = v) } }
                T("Artwork mode follows the track that is playing.", Size.CAPTION, color = ui.muted)
                Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Chip("Choose image", false, glyph = Glyph.Image) { pick.launch(arrayOf("image/*")) }
                    Chip("Automatic", b.mode == BgMode.ARTWORK) { set { it.copy(mode = BgMode.ARTWORK) } }
                }
                ColorControl("Gradient top", b.color1) { v -> set { it.copy(color1 = v) } }
                ColorControl("Gradient bottom", b.color2) { v -> set { it.copy(color2 = v) } }
                ColorControl("Tint", b.tint) { v -> set { it.copy(tint = v) } }
            }
        }
        item {
            Panel {
                SliderRow("Artwork opacity", b.opacity, 0f..1f) { v -> set { it.copy(opacity = v) } }
                SliderRow("Blur", b.blur, 0f..1f) { v -> set { it.copy(blur = v) } }
                SliderRow("Saturation", b.saturation, 0f..2f) { v -> set { it.copy(saturation = v) } }
                SliderRow("Contrast", b.contrast, 0.5f..1.8f) { v -> set { it.copy(contrast = v) } }
                SliderRow("Darkness", b.darkness, 0f..0.85f) { v -> set { it.copy(darkness = v) } }
                SliderRow("Tint strength", b.tintStrength, 0f..0.6f) { v -> set { it.copy(tintStrength = v) } }
                SliderRow("Gradient overlay", b.gradient, 0f..1f) { v -> set { it.copy(gradient = v) } }
                SliderRow("Vignette", b.vignette, 0f..1f) { v -> set { it.copy(vignette = v) } }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Chip("Save preset", false) { naming = true }
                    Chip("Reset", false) { set { Backdrop() } }
                    Chip("Clear colors", false) { set { it.copy(color1 = 0, color2 = 0) } }
                }
            }
        }
        items(ui.s.backgroundPresets.entries.toList(), key = { it.key }) { (name, preset) ->
            Row2(name, "Tap to apply", onClick = { set { preset } }, trailing = {
                CircleButton(Glyph.Delete, "Delete preset", size = 32) { update { it.copy(backgroundPresets = it.backgroundPresets - name) } }
            })
        }
    }
    if (naming) FormDialog("Background preset", listOf(Field("Name")), "Save", onDismiss = { naming = false }) { v ->
        if (v[0].isNotBlank()) update { it.copy(backgroundPresets = it.backgroundPresets + (v[0].trim() to it.backdrop)) }
    }
}

@Composable
fun AnimationStudioScreen() {
    val ui = LocalUi.current
    val update = edit()
    val m = ui.s.motion
    fun set(change: (Motion) -> Motion) = update { it.copy(motion = change(it.motion)) }
    Page("Animation Studio") {
        item {
            Panel {
                SwitchRow("Reduce motion", m.reduce, "Turns every animation off") { v -> set { it.copy(reduce = v) } }
                SliderRow("Speed", m.speed, 0.5f..2f, { "%.1f×".format(it) }) { v -> set { it.copy(speed = v) } }
                SliderRow("Intensity", m.intensity, 0.2f..1.5f) { v -> set { it.copy(intensity = v) } }
                ChoiceRow("Easing", Ease.entries, m.ease) { v -> set { it.copy(ease = v) } }
            }
        }
        item {
            Panel {
                SwitchRow("Screen transitions", m.screenTransitions) { v -> set { it.copy(screenTransitions = v) } }
                SwitchRow("Artwork cross-fade", m.artworkFade) { v -> set { it.copy(artworkFade = v) } }
                SwitchRow("Drifting background", m.backgroundDrift, "Uses more battery") { v -> set { it.copy(backgroundDrift = v) } }
                SwitchRow("Live waveform", m.waveform) { v -> set { it.copy(waveform = v) } }
                SwitchRow("Press feedback", m.pressScale) { v -> set { it.copy(pressScale = v) } }
                SwitchRow("Spinning vinyl", m.vinylSpin) { v -> set { it.copy(vinylSpin = v) } }
                Chip("Reset motion", false) { set { Motion() } }
            }
        }
    }
}

@Composable
fun GestureStudioScreen() {
    val ui = LocalUi.current
    val update = edit()
    val g = ui.s.gestures
    var choosing by remember { mutableStateOf<Pair<String, (Gestures, GestureAction) -> Gestures>?>(null) }
    val rows: List<Triple<String, GestureAction, (Gestures, GestureAction) -> Gestures>> = listOf(
        Triple("Swipe artwork left", g.swipeLeft) { s, a -> s.copy(swipeLeft = a) },
        Triple("Swipe artwork right", g.swipeRight) { s, a -> s.copy(swipeRight = a) },
        Triple("Swipe artwork up", g.swipeUp) { s, a -> s.copy(swipeUp = a) },
        Triple("Swipe artwork down", g.swipeDown) { s, a -> s.copy(swipeDown = a) },
        Triple("Double tap artwork", g.doubleTap) { s, a -> s.copy(doubleTap = a) },
        Triple("Long press artwork", g.longPress) { s, a -> s.copy(longPress = a) },
    )
    Page("Gesture Studio") {
        items(rows) { (title, action, setter) -> Row2(title, pretty(action), leading = { IconTile(Glyph.Gesture, 34) }, onClick = { choosing = title to setter }) }
        item { T("Swiping the mini player left or right always changes track. Long-press any track for its menu.", Size.CAPTION, color = ui.muted) }
        item { Chip("Reset gestures", false) { update { it.copy(gestures = Gestures()) } } }
    }
    choosing?.let { (title, setter) ->
        ChooseDialog(title, GestureAction.entries.map { a -> pretty(a) to { update { it.copy(gestures = setter(it.gestures, a)) } } }) { choosing = null }
    }
}

@Composable
fun TypographyScreen() {
    val app = LocalApp.current
    val ui = LocalUi.current
    val context = LocalContext.current
    val update = edit()
    val t = ui.s.typo
    fun set(change: (Typo) -> Typo) = update { it.copy(typo = change(it.typo)) }
    val pick = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        uri?.let {
            runCatching {
                val target = File(context.filesDir, "font_${System.currentTimeMillis()}.ttf")
                context.contentResolver.openInputStream(it)!!.use { input -> target.outputStream().use(input::copyTo) }
                android.graphics.Typeface.Builder(target).build() ?: error("not a font")
                set { s -> s.copy(font = FontChoice.CUSTOM, customFontPath = target.absolutePath) }
            }.onFailure { app.message.value = "That file is not a usable font" }
        }
    }
    Page("Typography") {
        item { Panel { T("Midnight Echoes", Size.DISPLAY); T("The quick brown fox jumps over the lazy dog. Feel the music flow…", Size.BODY) } }
        item {
            Panel {
                ChoiceRow("Font", FontChoice.entries, t.font) { v -> if (v == FontChoice.CUSTOM && t.customFontPath.isEmpty()) pick.launch(arrayOf("*/*")) else set { it.copy(font = v) } }
                Chip("Import TTF / OTF font", false) { pick.launch(arrayOf("*/*")) }
                SliderRow("Text size", t.scale, 0.8f..1.4f) { v -> set { it.copy(scale = v) } }
                SliderRow("Weight", t.weight.toFloat(), -200f..200f, { "%+d".format(it.toInt()) }) { v -> set { it.copy(weight = (v / 100).toInt() * 100) } }
                SliderRow("Line spacing", t.lineSpacing, 0.9f..1.5f) { v -> set { it.copy(lineSpacing = v) } }
                SwitchRow("Centre screen titles", t.centerHeadings) { v -> set { it.copy(centerHeadings = v) } }
                Chip("Reset typography", false) { set { Typo() } }
            }
        }
    }
}

@Composable
fun GeometryScreen() {
    val ui = LocalUi.current
    val update = edit()
    val g = ui.s.geometry
    fun set(change: (Geometry) -> Geometry) = update { it.copy(geometry = change(it.geometry)) }
    Page("Layout & Geometry") {
        item { Row2("Preview row", "Corner radius and density apply everywhere", leading = { IconTile(Glyph.Shape) }) }
        item {
            Panel {
                SliderRow("Corner radius", g.corner, 0f..36f, dp) { v -> set { it.copy(corner = v) } }
                SliderRow("Spacing", g.spacing, 0.5f..1.6f) { v -> set { it.copy(spacing = v) } }
                SliderRow("Row height / density", g.rowHeight, 0.8f..1.4f) { v -> set { it.copy(rowHeight = v) } }
                SliderRow("Card width", g.cardWidth, 80f..180f, dp) { v -> set { it.copy(cardWidth = v) } }
                SliderRow("Card proportion", g.cardAspect, 0.75f..1.8f, { "%.2f : 1".format(it) }) { v -> set { it.copy(cardAspect = v) } }
                ChoiceRow("Navigation bar", NavStyle.entries, g.nav) { v -> set { it.copy(nav = v) } }
                Chip("Reset layout", false) { set { Geometry() } }
            }
        }
    }
}

private val aliases = listOf("default", "white", "silver", "graphite")

fun iconFor(theme: ThemeSpec) = when {
    theme.id == "graphite" || theme.id == "carbon" || theme.id == "titanium" -> "graphite"
    theme.id == "pure_white" -> "white"
    !theme.dark -> "silver"
    else -> "default"
}

/** Switches the launcher icon by enabling exactly one activity-alias. */
fun setAppIcon(context: Context, name: String) {
    val manager = context.packageManager
    // Enable the new alias before disabling the others so a launcher entry always exists.
    (listOf(name) + (aliases - name)).forEach { alias ->
        val component = ComponentName(context.packageName, "com.cadentelite.cadence.Launcher_$alias")
        val state = if (alias == name) PackageManager.COMPONENT_ENABLED_STATE_ENABLED else PackageManager.COMPONENT_ENABLED_STATE_DISABLED
        manager.setComponentEnabledSetting(component, state, PackageManager.DONT_KILL_APP)
    }
    (context.applicationContext as com.cadentelite.cadence.CadenceApp).container.settings.update { it.copy(appIcon = name) }
}

@Composable
fun IconScreen() {
    val ui = LocalUi.current
    val context = LocalContext.current
    val update = edit()
    val i = ui.s.icons
    fun set(change: (Icons_) -> Icons_) = update { it.copy(icons = change(it.icons)) }
    Page("Icons") {
        item {
            Panel {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    listOf(Glyph.Home, Glyph.Heart, Glyph.Play, Glyph.Settings, Glyph.Download).forEach { IconTile(it) }
                }
                ChoiceRow("Icon style", IconSet.entries, i.set) { v -> set { it.copy(set = v) } }
                SliderRow("Icon size", i.size, 0.8f..1.3f) { v -> set { it.copy(size = v) } }
                ChoiceRow("Icon tiles", TileStyle.entries, i.tile) { v -> set { it.copy(tile = v) } }
                T("Line weight comes with the style: Outlined is lightest, Filled heaviest.", Size.CAPTION, color = ui.muted)
            }
        }
        item { SectionHeader("App icon") }
        items(aliases) { name ->
            val colors = mapOf("default" to (0xFF07080D to 0xFFFFFFFF), "white" to (0xFFFFFFFF to 0xFF07080D), "silver" to (0xFFAEB2C8 to 0xFF07080D), "graphite" to (0xFF3A3D46 to 0xFFFFFFFF))
            val (bg, fg) = colors.getValue(name)
            Row2(
                if (name == "default") "Onyx" else pretty(name), if (ui.s.appIcon == name) "In use" else "Your launcher may take a moment to update",
                leading = { Box(Modifier.size(48.dp).clip(RoundedCornerShape(14.dp)).background(Color(bg)), contentAlignment = Alignment.Center) { CadenceMark(Modifier.size(32.dp), Color(fg)) } },
                onClick = { setAppIcon(context, name) },
            )
        }
    }
}

@Composable
fun PlayerStudioScreen() {
    val ui = LocalUi.current
    val update = edit()
    val nav = LocalNav.current
    val p = ui.s.player
    fun set(change: (PlayerStyle) -> PlayerStyle) = update { it.copy(player = change(it.player)) }
    Page("Player Customization") {
        item { Chip("Open player to preview", true, glyph = Glyph.Play) { nav.go("player") } }
        item {
            Panel {
                ChoiceRow("Layout", PlayerLayout.entries, p.layout) { v -> set { it.copy(layout = v) } }
                ChoiceRow("Artwork shape", ArtShape.entries, p.artShape) { v -> set { it.copy(artShape = v) } }
                SliderRow("Artwork size", p.artSize, 0.6f..1.15f) { v -> set { it.copy(artSize = v) } }
                ChoiceRow("Progress bar", ProgressStyle.entries, p.progress) { v -> set { it.copy(progress = v) } }
                SliderRow("Button size", p.buttonScale, 0.8f..1.25f) { v -> set { it.copy(buttonScale = v) } }
            }
        }
        item {
            Panel {
                SwitchRow("Album name", p.showAlbum) { v -> set { it.copy(showAlbum = v) } }
                SwitchRow("Source provider", p.showSource) { v -> set { it.copy(showSource = v) } }
                SwitchRow("Waveform", p.showWaveform) { v -> set { it.copy(showWaveform = v) } }
                SwitchRow("Shuffle and repeat", p.showShuffleRepeat) { v -> set { it.copy(showShuffleRepeat = v) } }
                SwitchRow("Lyrics button", p.showLyricsButton) { v -> set { it.copy(showLyricsButton = v) } }
                SwitchRow("Favorite button", p.showFavorite) { v -> set { it.copy(showFavorite = v) } }
                Chip("Reset player", false) { set { PlayerStyle() } }
            }
        }
    }
}
