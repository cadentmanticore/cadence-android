package com.cadentelite.cadence.features.studio

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Album
import androidx.compose.material.icons.outlined.AudioFile
import androidx.compose.material.icons.outlined.Bluetooth
import androidx.compose.material.icons.outlined.Cloud
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Equalizer
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.Smartphone
import androidx.compose.material.icons.outlined.Widgets
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cadentelite.cadence.core.designsystem.CadenceArtwork
import com.cadentelite.cadence.core.designsystem.CadenceMetaLabel
import com.cadentelite.cadence.core.designsystem.CadencePageHeader
import com.cadentelite.cadence.core.designsystem.CadenceSectionHeading
import com.cadentelite.cadence.core.designsystem.GlassCard
import com.cadentelite.cadence.navigation.LocalBottomChromeInset

/** UI-first destination surfaces. Backend wiring is intentionally deferred to the behavior pass. */
@Composable
fun CadenceStudioScreen(page: String, onBack: () -> Unit) {
    val title = when (page) {
        "theme_studio" -> "Appearance Studio"
        "equalizer" -> "Audio & Equalizer"
        "sources" -> "Sources & Accounts"
        "downloads" -> "Downloads"
        "privacy" -> "Privacy & Security"
        "widgets" -> "Widget Gallery"
        "editor" -> "Track Editor"
        else -> "Cadence Studio"
    }
    Column(Modifier.fillMaxSize().padding(bottom = LocalBottomChromeInset.current)) {
        CadencePageHeader(title = title, subtitle = "Cadence studio", onBack = onBack)
        when (page) {
            "theme_studio" -> ThemeStudioContent()
            "equalizer" -> EqualizerContent()
            "sources" -> SourcesContent()
            "downloads" -> DownloadsContent()
            "privacy" -> PrivacyContent()
            "widgets" -> WidgetsContent()
            "editor" -> TrackEditorContent()
            else -> ThemeStudioContent()
        }
    }
}

@Composable
private fun PreviewNote(text: String = "Interface preview · behavior wiring follows after UI approval") {
    Text(text, modifier = Modifier.fillMaxWidth().padding(horizontal = 22.dp, vertical = 12.dp),
        style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
private fun ThemeStudioContent() {
    val names = listOf("System", "Pure White", "Pure Black", "Pearl", "Silver Mist", "Liquid Silver", "Arctic Glass", "Frost", "Graphite", "Obsidian", "Midnight Glass", "Deep Ocean", "Aurora", "Emerald Glass", "Rose Quartz", "Champagne", "Violet Haze", "Crimson Noir", "Solar Gold", "Monochrome Studio", "Ceramic", "Carbon")
    LazyColumn(contentPadding = PaddingValues(bottom = 28.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            GlassCard(Modifier.fillMaxWidth().padding(horizontal = 18.dp), contentPadding = 18.dp) {
                CadenceMetaLabel("Live appearance preview")
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    Box(Modifier.weight(1f).height(138.dp).clip(RoundedCornerShape(22.dp)).background(Brush.linearGradient(listOf(Color(0xFFF7F8FA), Color(0xFFC7CBD4), Color(0xFF20232A))))) {
                        Box(Modifier.align(Alignment.TopEnd).padding(12.dp).size(74.dp).clip(CircleShape).background(Color(0xFF08090C)))
                        Column(Modifier.align(Alignment.BottomStart).padding(14.dp)) {
                            Text("CADENCE", color = Color(0xFF15171B), style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, letterSpacing = 2.sp)
                            Text("Liquid / Silver", color = Color(0xFF15171B), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                        }
                    }
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("One visual language.", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                        Text("The selected system will carry across playback, library, dialogs, lyrics and widgets.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
        item { CadenceSectionHeading("Core themes") }
        items(names.take(3)) { name -> ThemePresetCard(name, selected = name == "Pure White") }
        item { CadenceSectionHeading("Advanced collection") }
        items(names.drop(3)) { name -> ThemePresetCard(name, selected = name == "Liquid Silver") }
        item {
            GlassCard(Modifier.fillMaxWidth().padding(horizontal = 18.dp), contentPadding = 18.dp) {
                CadenceMetaLabel("Surface tuning")
                PreviewSlider("Glass intensity", 0.72f)
                PreviewSlider("Highlight strength", 0.58f)
                PreviewSlider("Ambient blur", 0.66f)
                PreviewSlider("Artwork radius", 0.80f)
            }
        }
        item {
            GlassCard(Modifier.fillMaxWidth().padding(horizontal = 18.dp), contentPadding = 18.dp) {
                CadenceMetaLabel("Artwork atmosphere")
                Text("Let the current track set the room.", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Text("Album artwork, extracted palette, custom image and manual color controls share one background system.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(Color(0xFF0A0B0F), Color(0xFF555C68), Color(0xFFBEC4CE), Color(0xFFF4F5F7)).forEach {
                        Box(Modifier.weight(1f).height(42.dp).clip(RoundedCornerShape(12.dp)).background(it))
                    }
                }
                SettingPreviewRow("Use current artwork", "Create an ambient backdrop from the playing track", Icons.Outlined.Album)
                SettingPreviewRow("Choose background image", "Select an image stored on this device", Icons.Outlined.Smartphone)
                SettingPreviewRow("Pick a color", "Set a custom accent or ambient tint", Icons.Outlined.Palette)
            }
        }
        item {
            GlassCard(Modifier.fillMaxWidth().padding(horizontal = 18.dp), contentPadding = 18.dp) {
                CadenceMetaLabel("Motion & effects")
                PreviewSlider("Animation intensity", 0.72f)
                PreviewSlider("Transition duration", 0.56f)
                PreviewSlider("Artwork parallax", 0.44f)
                PreviewSlider("Lyrics emphasis", 0.82f)
                PreviewSlider("Glow and reflection", 0.62f)
                PreviewSlider("Particle atmosphere", 0.20f)
                SettingPreviewRow("Reduced motion", "Respect system accessibility preferences", Icons.Outlined.Security)
            }
        }
        item { PreviewNote() }
    }
}

@Composable
private fun ThemePresetCard(name: String, selected: Boolean) {
    val colorSet = when (name) {
        "Pure Black", "Obsidian", "Carbon", "Midnight Glass" -> listOf(Color(0xFF050505), Color(0xFF242832), Color(0xFF7A8290))
        "Rose Quartz", "Violet Haze" -> listOf(Color(0xFF2E2330), Color(0xFFB9A5C5), Color(0xFFF2E8F4))
        "Deep Ocean", "Aurora" -> listOf(Color(0xFF071A24), Color(0xFF3C7B88), Color(0xFFB7D4D8))
        else -> listOf(Color(0xFFEEF0F4), Color(0xFFBFC4CE), Color(0xFF252932))
    }
    GlassCard(Modifier.fillMaxWidth().padding(horizontal = 18.dp), contentPadding = 13.dp) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                colorSet.forEach { Box(Modifier.size(width = 22.dp, height = 42.dp).clip(RoundedCornerShape(7.dp)).background(it)) }
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                Text(if (selected) "Selected preview" else "Theme preset", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (selected) Text("ACTIVE", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun EqualizerContent() {
    LazyColumn(contentPadding = PaddingValues(bottom = 28.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            GlassCard(Modifier.fillMaxWidth().padding(horizontal = 18.dp), contentPadding = 18.dp) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        CadenceMetaLabel("Playback processing")
                        Text("Sound profile", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
                        Text("A clean control surface for output tuning.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Icon(Icons.Outlined.Equalizer, contentDescription = null, modifier = Modifier.size(36.dp))
                }
                Spacer(Modifier.height(14.dp))
                EqualizerCurve()
            }
        }
        item { CadenceSectionHeading("Presets") }
        item {
            Row(Modifier.fillMaxWidth().padding(horizontal = 18.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("Flat", "Warm", "Vocal").forEach { label -> Box(Modifier.weight(1f)) { GlassCard(contentPadding = 12.dp) { Text(label, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Medium) } } }
            }
        }
        item {
            GlassCard(Modifier.fillMaxWidth().padding(horizontal = 18.dp), contentPadding = 18.dp) {
                CadenceMetaLabel("10-band equalizer")
                listOf("31 Hz", "62 Hz", "125 Hz", "250 Hz", "500 Hz", "1 kHz", "2 kHz", "4 kHz", "8 kHz", "16 kHz").forEachIndexed { index, name ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(name, modifier = Modifier.width(52.dp), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Slider(value = (listOf(0.46f, 0.55f, 0.60f, 0.48f, 0.50f, 0.58f, 0.55f, 0.52f, 0.47f, 0.50f)[index]), onValueChange = {}, enabled = false, modifier = Modifier.weight(1f))
                    }
                }
            }
        }
        item {
            GlassCard(Modifier.fillMaxWidth().padding(horizontal = 18.dp), contentPadding = 18.dp) {
                CadenceMetaLabel("Spatial & dynamics")
                listOf("Bass enhancement", "Stereo width", "Loudness normalization", "ReplayGain", "Crossfade", "Gapless playback", "Playback speed").forEach { SettingPreviewRow(it, "Playback engine integration") }
            }
        }
        item { PreviewNote("Audio controls shown as UI preview · audio session integration follows") }
    }
}

@Composable
private fun EqualizerCurve() {
    Canvas(Modifier.fillMaxWidth().height(122.dp).clip(RoundedCornerShape(16.dp)).background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)).padding(12.dp)) {
        val p = Path().apply {
            moveTo(0f, size.height * 0.68f)
            cubicTo(size.width * 0.12f, size.height * 0.30f, size.width * 0.20f, size.height * 0.32f, size.width * 0.30f, size.height * 0.51f)
            cubicTo(size.width * 0.43f, size.height * 0.70f, size.width * 0.52f, size.height * 0.29f, size.width * 0.64f, size.height * 0.40f)
            cubicTo(size.width * 0.76f, size.height * 0.52f, size.width * 0.83f, size.height * 0.64f, size.width, size.height * 0.31f)
        }
        drawPath(p, Color.White.copy(alpha = 0.9f), style = Stroke(width = 3.dp.toPx()))
    }
}

@Composable
private fun SourcesContent() {
    val providers = listOf(
        Triple("Device library", "MediaStore · local audio", "READY"),
        Triple("Internet Archive", "Open audio archive", "FOUNDATION"),
        Triple("Audius", "Independent music catalog", "FOUNDATION"),
        Triple("Jamendo", "Licensed music catalog", "FOUNDATION"),
        Triple("Radio Browser", "Internet radio directory", "FOUNDATION"),
        Triple("Subsonic", "Your personal music server", "FOUNDATION"),
        Triple("iTunes previews", "Short catalog previews", "PREVIEWS"),
        Triple("Deezer previews", "Short catalog previews", "PREVIEWS"),
        Triple("YouTube Music", "Planned provider · legitimate integration only", "PLANNED")
    )
    LazyColumn(contentPadding = PaddingValues(bottom = 28.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            GlassCard(Modifier.fillMaxWidth().padding(horizontal = 18.dp), contentPadding = 18.dp) {
                CadenceMetaLabel("Discovery network")
                Text("Choose where Cadence looks.", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
                Text("Keep sources independent, prioritize trusted catalogs and see where each result comes from.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        items(providers) { (title, subtitle, status) ->
            GlassCard(Modifier.fillMaxWidth().padding(horizontal = 18.dp), contentPadding = 14.dp) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(if (title == "Device library") Icons.Outlined.AudioFile else if (title == "YouTube Music") Icons.Outlined.Cloud else Icons.Outlined.Album, contentDescription = null, modifier = Modifier.size(24.dp))
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                        Text(subtitle, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Text(status, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        item { PreviewNote("Provider discovery and credentials remain governed by existing Settings and source contracts") }
    }
}

@Composable
private fun DownloadsContent() {
    Column(Modifier.fillMaxSize().padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        GlassCard(Modifier.fillMaxWidth(), contentPadding = 20.dp) {
            Icon(Icons.Outlined.Download, contentDescription = null, modifier = Modifier.size(34.dp))
            Spacer(Modifier.height(12.dp))
            Text("Your offline shelf", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
            Text("Keep albums, playlists and mixes close when you're away from a connection.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        GlassCard(Modifier.fillMaxWidth(), contentPadding = 28.dp) {
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Outlined.Download, contentDescription = null, modifier = Modifier.size(36.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text("Nothing downloaded", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    Text("Offline downloads will appear here.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        PreviewNote("Download management UI preview")
    }
}

@Composable
private fun PrivacyContent() {
    LazyColumn(contentPadding = PaddingValues(bottom = 28.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            GlassCard(Modifier.fillMaxWidth().padding(horizontal = 18.dp), contentPadding = 18.dp) {
                Icon(Icons.Outlined.Shield, contentDescription = null, modifier = Modifier.size(34.dp))
                Spacer(Modifier.height(10.dp))
                Text("Private by design.", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
                Text("Keep credentials protected, permissions deliberate and personal listening data under your control.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        item {
            GlassCard(Modifier.fillMaxWidth().padding(horizontal = 18.dp), contentPadding = 16.dp) {
                listOf(
                    Triple("Encrypted credentials", "Protect provider secrets with Android Keystore-backed storage.", Icons.Outlined.Lock),
                    Triple("App lock", "Optional biometric or device credential gate.", Icons.Outlined.Security),
                    Triple("Permission dashboard", "Review audio, notification and network access.", Icons.Outlined.Shield),
                    Triple("Private listening", "Choose what stays local and what is shared with providers.", Icons.Outlined.Smartphone),
                    Triple("Secure connections", "Use encrypted network transport for online services.", Icons.Outlined.Bluetooth)
                ).forEach { SettingPreviewRow(it.first, it.second, it.third) }
            }
        }
        item { PreviewNote("Security surfaces are design previews; don't interpret them as implemented protections yet") }
    }
}

@Composable
private fun WidgetsContent() {
    val widgets = listOf("Mini Player" to "Compact playback and progress", "Artwork Player" to "Large album cover with controls", "Lyrics" to "Current line and synchronized lyrics", "Playlist" to "One-tap playlist access", "Favorites" to "Your saved tracks", "Listening Stats" to "A quiet glance at your listening")
    LazyColumn(contentPadding = PaddingValues(bottom = 28.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            GlassCard(Modifier.fillMaxWidth().padding(horizontal = 18.dp), contentPadding = 18.dp) {
                CadenceMetaLabel("Home screen collection")
                Text("Widgets with purpose.", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
                Text("Soft corners, real artwork, readable controls and a consistent liquid-glass identity.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        items(widgets) { (name, description) ->
            GlassCard(Modifier.fillMaxWidth().padding(horizontal = 18.dp), contentPadding = 14.dp) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(82.dp).clip(RoundedCornerShape(19.dp)).background(Brush.linearGradient(listOf(Color(0xFF101116), Color(0xFF555C69))))) {
                        Icon(Icons.Outlined.GraphicEq, contentDescription = null, tint = Color.White, modifier = Modifier.align(Alignment.Center).size(30.dp))
                    }
                    Spacer(Modifier.width(14.dp))
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text(name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                        Text(description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
        item { PreviewNote("Widget layouts shown here · Android AppWidget integration follows in the logic pass") }
    }
}

@Composable
private fun TrackEditorContent() {
    LazyColumn(contentPadding = PaddingValues(bottom = 28.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            GlassCard(Modifier.fillMaxWidth().padding(horizontal = 18.dp), contentPadding = 18.dp) {
                CadenceMetaLabel("Metadata workspace")
                Text("Track editor", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
                Text("A focused workspace for correcting tags, artwork and library details.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(14.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    CadenceArtwork(null, Modifier.size(112.dp), radius = 20)
                    Spacer(Modifier.width(14.dp))
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("Selected track", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                        Text("Choose a song from your library to begin.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
        item {
            GlassCard(Modifier.fillMaxWidth().padding(horizontal = 18.dp), contentPadding = 16.dp) {
                CadenceMetaLabel("Track information")
                listOf("Title", "Artist", "Album", "Album artist", "Genre", "Year", "Track number", "Disc number", "Composer", "Comment").forEach { SettingPreviewRow(it, "Metadata field") }
            }
        }
        item {
            GlassCard(Modifier.fillMaxWidth().padding(horizontal = 18.dp), contentPadding = 16.dp) {
                CadenceMetaLabel("Artwork & file")
                SettingPreviewRow("Cover artwork", "Replace, crop or remove artwork", Icons.Outlined.Album)
                SettingPreviewRow("File details", "Format, bitrate, sample rate and size", Icons.Outlined.AudioFile)
                SettingPreviewRow("Waveform", "Preview audio shape and duration", Icons.Outlined.GraphicEq)
            }
        }
        item { PreviewNote("Track editor is a UI concept; metadata write permissions and save operations come later") }
    }
}

@Composable
private fun PreviewSlider(label: String, value: Float) {
    Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(label, modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodySmall)
            Text("${(value * 100).toInt()}%", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Slider(value = value, onValueChange = {}, enabled = false)
    }
}

@Composable
private fun SettingPreviewRow(title: String, subtitle: String, icon: androidx.compose.ui.graphics.vector.ImageVector? = null) {
    Row(Modifier.fillMaxWidth().padding(vertical = 9.dp), verticalAlignment = Alignment.CenterVertically) {
        if (icon != null) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(21.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.width(11.dp))
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
            Text(subtitle, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
