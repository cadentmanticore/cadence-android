package com.cadentelite.cadence.ui.screens

import android.content.Intent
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
import com.cadentelite.cadence.ui.*
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

@Serializable
data class CatalogEntry(
    val id: String, val name: String, val description: String, val category: String, val subcategory: String = "",
    val platforms: String = "", val minApi: Int = 26, val permissions: List<String> = emptyList(),
    val dependencies: List<String> = emptyList(), val options: String = "", val default: String = "",
    val availability: String = "", val status: String, val test: String, val limitations: String = "", val route: String = "",
)

@Composable
fun FeatureExplorerScreen() {
    val context = LocalContext.current
    val ui = LocalUi.current
    val nav = LocalNav.current
    val entries = remember {
        runCatching {
            Json { ignoreUnknownKeys = true }.decodeFromString<List<CatalogEntry>>(context.assets.open("catalog.json").bufferedReader().readText())
        }.getOrDefault(emptyList())
    }
    var query by rememberSaveable { mutableStateOf("") }
    var status by rememberSaveable { mutableStateOf("All") }
    var category by rememberSaveable { mutableStateOf("All") }
    var open by remember { mutableStateOf<CatalogEntry?>(null) }
    val shown = remember(query, status, category, entries) {
        entries.filter {
            (status == "All" || it.status == status) && (category == "All" || it.category == category) &&
                (query.isBlank() || "${it.name} ${it.description} ${it.id}".contains(query.trim(), true))
        }
    }
    Page("Feature Explorer") {
        item { OutlinedTextField(query, { query = it }, Modifier.fillMaxWidth(), singleLine = true, label = { T("Search name or description", Size.LABEL) }) }
        item { Chips(listOf("All") + entries.map { it.status }.distinct(), status, { it }) { status = it } }
        item { Chips(listOf("All") + entries.map { it.category }.distinct(), category, { it }) { category = it } }
        item { T("${shown.size} of ${entries.size} entries", Size.CAPTION, color = ui.muted) }
        items(shown, key = { it.id }) { e -> Row2(e.name, "${e.status} · ${e.category}", onClick = { open = e }) }
    }
    open?.let { e ->
        val details = listOf(
            e.description, "ID: ${e.id}", "Status: ${e.status}", "Testing: ${e.test}", "Platforms: ${e.platforms} (API ${e.minApi}+)",
            "Permissions: ${e.permissions.joinToString().ifEmpty { "none" }}", "Depends on: ${e.dependencies.joinToString().ifEmpty { "nothing" }}",
            "Options: ${e.options.ifEmpty { "none" }}", "Default: ${e.default.ifEmpty { "-" }}", "Limitations: ${e.limitations.ifEmpty { "none recorded" }}",
        ).joinToString("\n\n")
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { open = null },
            title = { T(e.name, Size.HEADING) },
            text = { androidx.compose.foundation.lazy.LazyColumn { item { T(details, Size.LABEL) } } },
            confirmButton = {
                if (e.route.isNotEmpty()) androidx.compose.material3.TextButton({ open = null; nav.go(e.route) }) { T("Open", Size.LABEL) }
            },
            dismissButton = {
                androidx.compose.material3.TextButton({
                    context.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, "${e.name}\n\n$details"), "Export"))
                }) { T("Share", Size.LABEL) }
            },
        )
    }
}
