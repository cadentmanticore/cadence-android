// FILE: app/src/main/kotlin/com/cadentelite/cadence/features/settings/SettingsScreen.kt
// PURPOSE: Preserves existing appearance controls and adds a collapsible Discovery & Sources section with source toggles and credential dialogs.

package com.cadentelite.cadence.features.settings

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.sp
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.cadentelite.cadence.data.local.datastore.AccentPreset
import com.cadentelite.cadence.data.local.datastore.AnimationIntensity
import com.cadentelite.cadence.data.local.datastore.DensityOption
import com.cadentelite.cadence.data.local.datastore.ThemeMode
import com.cadentelite.cadence.data.local.datastore.ToneMatchIntensity
import com.cadentelite.cadence.core.designsystem.CadencePageHeader
import com.cadentelite.cadence.core.designsystem.CadenceMetaLabel
import com.cadentelite.cadence.core.designsystem.GlassCard
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Equalizer
import androidx.compose.material.icons.outlined.Cloud
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material.icons.outlined.Widgets
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.ui.Alignment
import androidx.compose.ui.text.font.FontWeight

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(viewModel: SettingsViewModel, onOpenTool: (String) -> Unit = {}) {
    val settings by viewModel.settings.collectAsState()
    val discoverySources by viewModel.discoverySources.collectAsState()
    val subsonicConfigured by viewModel.subsonicConfigured.collectAsState()
    val jamendoConfigured by viewModel.jamendoConfigured.collectAsState()

    var discoveryExpanded by rememberSaveable { mutableStateOf(false) }
    var showSubsonicDialog by remember { mutableStateOf(false) }
    var showJamendoDialog by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        contentPadding = PaddingValues(bottom = 150.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        item {
            CadencePageHeader("Settings", "A considered space for every detail")
            GlassCard(modifier = Modifier.fillMaxWidth(), contentPadding = 16.dp) {
                CadenceMetaLabel("Cadence studio")
                Text("Shape the experience", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Text("Explore appearance, sound, discovery and device experiences.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(10.dp))
                SettingsToolRow("Appearance Studio", "Themes, glass, motion and effects", Icons.Outlined.Palette) { onOpenTool("theme_studio") }
                SettingsToolRow("Audio & Equalizer", "Sound profile and playback processing", Icons.Outlined.Equalizer) { onOpenTool("equalizer") }
                SettingsToolRow("Sources & Accounts", "Catalogs and provider connections", Icons.Outlined.Cloud) { onOpenTool("sources") }
                SettingsToolRow("Downloads", "Offline music and cache", Icons.Outlined.Download) { onOpenTool("downloads") }
                SettingsToolRow("Privacy & Security", "Permissions and account protection", Icons.Outlined.Security) { onOpenTool("privacy") }
                SettingsToolRow("Widget Gallery", "Home screen player layouts", Icons.Outlined.Widgets) { onOpenTool("widgets") }
                SettingsToolRow("Track Editor", "Metadata and artwork workspace", Icons.Outlined.Edit) { onOpenTool("editor") }
            }
        }
        item {
            Spacer(Modifier.height(8.dp))
            Text("Appearance preferences", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(12.dp))
        }

        item {
            Text("Theme", style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(8.dp))
            ChipRow(
                labels = listOf("System", "White", "Black"),
                selectedIndex = ThemeMode.entries.indexOf(settings.themeMode),
                onSelect = { viewModel.setThemeMode(ThemeMode.entries[it]) }
            )
            Spacer(Modifier.height(16.dp))
        }

        item {
            Row(modifier = Modifier.fillMaxWidth()) {
                Text(
                    "AMOLED pure black",
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.bodyMedium
                )
                Switch(
                    checked = settings.amoledBlack,
                    onCheckedChange = viewModel::setAmoledBlack
                )
            }
            Spacer(Modifier.height(16.dp))
        }

        item {
            Text("Accent", style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(8.dp))
            ChipRow(
                labels = listOf("Mono", "Gold", "Ice", "Violet", "Danger", "Success", "Custom"),
                selectedIndex = AccentPreset.entries.indexOf(settings.accentPreset),
                onSelect = { viewModel.setAccentPreset(AccentPreset.entries[it]) }
            )
            if (settings.accentPreset == AccentPreset.CUSTOM) {
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = settings.customAccentHex,
                    onValueChange = viewModel::setCustomAccentHex,
                    label = { Text("Custom hex (#RRGGBB)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
            Spacer(Modifier.height(16.dp))
        }

        item {
            Text("Album-art tone match", style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(8.dp))
            ChipRow(
                labels = listOf("Off", "Subtle", "Normal"),
                selectedIndex = ToneMatchIntensity.entries.indexOf(settings.toneMatchIntensity),
                onSelect = { viewModel.setToneMatchIntensity(ToneMatchIntensity.entries[it]) }
            )
            Spacer(Modifier.height(16.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.outline)
            Spacer(Modifier.height(16.dp))
        }

        item {
            Text("Density", style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(8.dp))
            ChipRow(
                labels = listOf("Comfortable", "Compact"),
                selectedIndex = DensityOption.entries.indexOf(settings.density),
                onSelect = { viewModel.setDensity(DensityOption.entries[it]) }
            )
            Spacer(Modifier.height(16.dp))
        }

        item {
            Text("Font scale: ${"%.2f".format(settings.fontScale)}x")
            Slider(
                value = settings.fontScale,
                onValueChange = viewModel::setFontScale,
                valueRange = 0.85f..1.25f
            )
            Spacer(Modifier.height(8.dp))
            Text("Artwork corner radius: ${settings.artworkCornerRadiusDp}dp")
            Slider(
                value = settings.artworkCornerRadiusDp.toFloat(),
                onValueChange = { viewModel.setArtworkCornerRadius(it.toInt()) },
                valueRange = 0f..24f,
                steps = 23
            )
            Spacer(Modifier.height(16.dp))
        }

        item {
            Text("Animation intensity", style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(8.dp))
            ChipRow(
                labels = listOf("Normal", "Subtle", "None"),
                selectedIndex = AnimationIntensity.entries.indexOf(settings.animationIntensity),
                onSelect = { viewModel.setAnimationIntensity(AnimationIntensity.entries[it]) }
            )
            Spacer(Modifier.height(24.dp))
        }

        item {
            HorizontalDivider(color = MaterialTheme.colorScheme.outline)
            Spacer(Modifier.height(16.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        "Discovery & Sources",
                        style = MaterialTheme.typography.titleLarge
                    )
                    Text(
                        "Control online discovery providers and credentials.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                TextButton(
                    onClick = { discoveryExpanded = !discoveryExpanded }
                ) {
                    Text(if (discoveryExpanded) "Hide" else "Show")
                }
            }

            if (discoveryExpanded) {
                Spacer(Modifier.height(12.dp))

                Text("Online sources", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(8.dp))

                SourceToggle(
                    title = "Radio Browser",
                    subtitle = "Search internet radio stations.",
                    checked = discoverySources.radioBrowserEnabled,
                    onCheckedChange = {
                        viewModel.setSourceEnabled("radio_browser", it)
                    }
                )

                SourceToggle(
                    title = "Internet Archive",
                    subtitle = "Discover public archive audio.",
                    checked = discoverySources.internetArchiveEnabled,
                    onCheckedChange = {
                        viewModel.setSourceEnabled("internet_archive", it)
                    }
                )

                SourceToggle(
                    title = "Audius",
                    subtitle = "Search music from Audius.",
                    checked = discoverySources.audiusEnabled,
                    onCheckedChange = {
                        viewModel.setSourceEnabled("audius", it)
                    }
                )

                SourceToggle(
                    title = "Subsonic",
                    subtitle = "Search your configured Subsonic server.",
                    checked = discoverySources.subsonicEnabled,
                    onCheckedChange = {
                        viewModel.setSourceEnabled("subsonic", it)
                    }
                )

                SourceToggle(
                    title = "Jamendo",
                    subtitle = "Discover music through Jamendo.",
                    checked = discoverySources.jamendoEnabled,
                    onCheckedChange = {
                        viewModel.setSourceEnabled("jamendo", it)
                    }
                )

                SourceToggle(
                    title = "MusicBrainz",
                    subtitle = "Music metadata and artist information.",
                    checked = discoverySources.musicBrainzEnabled,
                    onCheckedChange = {
                        viewModel.setSourceEnabled("musicbrainz", it)
                    }
                )

                SourceToggle(
                    title = "Cover Art Archive",
                    subtitle = "Retrieve album artwork metadata.",
                    checked = discoverySources.coverArtArchiveEnabled,
                    onCheckedChange = {
                        viewModel.setSourceEnabled("coverartarchive", it)
                    }
                )

                SourceToggle(
                    title = "LRCLIB",
                    subtitle = "Search synchronized and plain lyrics.",
                    checked = discoverySources.lrclibEnabled,
                    onCheckedChange = {
                        viewModel.setSourceEnabled("lrclib", it)
                    }
                )

                SourceToggle(
                    title = "ListenBrainz",
                    subtitle = "Music listening and discovery data.",
                    checked = discoverySources.listenBrainzEnabled,
                    onCheckedChange = {
                        viewModel.setSourceEnabled("listenbrainz", it)
                    }
                )

                SourceToggle(
                    title = "Last.fm",
                    subtitle = "Artist, track, and listening information.",
                    checked = discoverySources.lastFmEnabled,
                    onCheckedChange = {
                        viewModel.setSourceEnabled("lastfm", it)
                    }
                )

                SourceToggle(
                    title = "Deezer",
                    subtitle = "Find short track previews.",
                    checked = discoverySources.deezerEnabled,
                    onCheckedChange = {
                        viewModel.setSourceEnabled("deezer", it)
                    }
                )

                SourceToggle(
                    title = "iTunes",
                    subtitle = "Find short track previews.",
                    checked = discoverySources.itunesEnabled,
                    onCheckedChange = {
                        viewModel.setSourceEnabled("itunes", it)
                    }
                )

                Spacer(Modifier.height(16.dp))
                HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                Spacer(Modifier.height(16.dp))

                Text("Subsonic credentials", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(4.dp))
                Text(
                    if (subsonicConfigured) "Configured" else "Not configured",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(8.dp))

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = { showSubsonicDialog = true }) {
                        Text("Configure Subsonic")
                    }
                    TextButton(
                        onClick = viewModel::clearSubsonicConfig,
                        enabled = subsonicConfigured
                    ) {
                        Text("Clear Subsonic")
                    }
                }

                Spacer(Modifier.height(16.dp))
                HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                Spacer(Modifier.height(16.dp))

                Text("Jamendo credentials", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(4.dp))
                Text(
                    if (jamendoConfigured) "Configured" else "Not configured",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(8.dp))

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = { showJamendoDialog = true }) {
                        Text("Set Jamendo client_id")
                    }
                    TextButton(
                        onClick = viewModel::clearJamendoClientId,
                        enabled = jamendoConfigured
                    ) {
                        Text("Clear Jamendo")
                    }
                }

                Spacer(Modifier.height(16.dp))
            }
        }

        item {
            Spacer(Modifier.height(24.dp))
        }
    }

    if (showSubsonicDialog) {
        SubsonicCredentialsDialog(
            onDismiss = { showSubsonicDialog = false },
            onSave = { serverUrl, username, password, apiKey ->
                viewModel.saveSubsonicConfig(
                    serverUrl = serverUrl,
                    username = username,
                    password = password,
                    apiKey = apiKey
                )
                showSubsonicDialog = false
            }
        )
    }

    if (showJamendoDialog) {
        JamendoCredentialsDialog(
            onDismiss = { showJamendoDialog = false },
            onSave = { clientId ->
                viewModel.saveJamendoClientId(clientId)
                showJamendoDialog = false
            }
        )
    }
}

@Composable
private fun SettingsToolRow(
    title: String,
    subtitle: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = null, modifier = Modifier.size(23.dp), tint = MaterialTheme.colorScheme.onSurface)
        Spacer(Modifier.width(13.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
            Text(subtitle, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Icon(Icons.Outlined.ChevronRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun SourceToggle(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            Text(
                subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange
        )
    }
}

@Composable
private fun SubsonicCredentialsDialog(
    onDismiss: () -> Unit,
    onSave: (String, String, String, String?) -> Unit
) {
    var serverUrl by rememberSaveable { mutableStateOf("") }
    var username by rememberSaveable { mutableStateOf("") }
    var password by rememberSaveable { mutableStateOf("") }
    var apiKey by rememberSaveable { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Configure Subsonic") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = serverUrl,
                    onValueChange = { serverUrl = it },
                    label = { Text("Server URL") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = username,
                    onValueChange = { username = it },
                    label = { Text("Username") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it },
                    label = { Text("Password") },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = apiKey,
                    onValueChange = { apiKey = it },
                    label = { Text("API key (optional)") },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    onSave(
                        serverUrl.trim(),
                        username.trim(),
                        password,
                        apiKey.takeIf { it.isNotBlank() }
                    )
                },
                enabled = serverUrl.isNotBlank() && username.isNotBlank() &&
                    (password.isNotBlank() || apiKey.isNotBlank())
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}

@Composable
private fun JamendoCredentialsDialog(
    onDismiss: () -> Unit,
    onSave: (String) -> Unit
) {
    var clientId by rememberSaveable { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Jamendo client_id") },
        text = {
            OutlinedTextField(
                value = clientId,
                onValueChange = { clientId = it },
                label = { Text("client_id") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        },
        confirmButton = {
            TextButton(
                onClick = { onSave(clientId.trim()) },
                enabled = clientId.isNotBlank()
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ChipRow(
    labels: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
    ) {
        labels.forEachIndexed { index, label ->
            FilterChip(
                selected = selectedIndex == index,
                onClick = { onSelect(index) },
                label = { Text(label) },
                modifier = Modifier.padding(end = 8.dp)
            )
        }
    }
}
