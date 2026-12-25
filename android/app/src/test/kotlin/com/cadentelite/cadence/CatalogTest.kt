package com.cadentelite.cadence

import com.cadentelite.cadence.audio.EqPresets
import com.cadentelite.cadence.command.Actions
import com.cadentelite.cadence.gestures.GestureEngine
import com.cadentelite.cadence.gestures.GestureKind
import com.cadentelite.cadence.gestures.GestureTarget
import com.cadentelite.cadence.modes.ListeningModes
import com.cadentelite.cadence.settings.CadenceJson
import com.cadentelite.cadence.settings.Settings
import com.cadentelite.cadence.settings.Themes
import com.cadentelite.cadence.tiles.TileKind
import com.cadentelite.cadence.ui.screens.CatalogEntry
import com.cadentelite.cadence.widgets.WidgetKind
import java.io.File
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.descriptors.SerialKind
import kotlinx.serialization.descriptors.StructureKind
import kotlinx.serialization.descriptors.elementNames
import kotlinx.serialization.json.*
import org.junit.Assert.*
import org.junit.Test

/**
 * Builds the feature catalogue from the registries the app actually runs on.
 * Run with CADENCE_WRITE_CATALOG=1 to rewrite assets/catalog.json; otherwise it verifies it is current.
 */
@OptIn(ExperimentalSerializationApi::class)
class CatalogTest {
    private val out = mutableListOf<CatalogEntry>()
    private val built = "Implemented but not fully tested"
    private val tested = "Implemented and tested"
    private val compileOnly = "Compiled; not run on a device"
    private val unit = "Logic covered by JVM unit tests; UI not run on a device"

    private fun slug(s: String) = s.lowercase().replace(Regex("[^a-z0-9]+"), "-").trim('-')

    private fun add(
        id: String, name: String, description: String, category: String, status: String = built, test: String = compileOnly,
        sub: String = "", platforms: String = "Android", api: Int = 26, permissions: List<String> = emptyList(),
        depends: List<String> = emptyList(), options: String = "", default: String = "", limits: String = "", route: String = "",
        availability: String = "All supported devices",
    ) = out.add(CatalogEntry(id, name, description, category, sub, platforms, api, permissions, depends, options, default, availability, status, test, limits, route))

    private fun settings(d: SerialDescriptor, value: JsonElement?, path: String) {
        for (i in 0 until d.elementsCount) {
            val name = d.getElementName(i)
            val child = d.getElementDescriptor(i)
            val id = if (path.isEmpty()) name else "$path.$name"
            // Internal state and legacy fields are not user-facing configuration.
            if (id in setOf("gestures", "modeBase", "onboarded", "lyricsOffsets", "recentSearches", "recognitions", "savedHomeLayouts")) continue
            val v = (value as? JsonObject)?.get(name)
            if (child.kind == StructureKind.CLASS && !child.isNullable) { settings(child, v, id); continue }
            val choices = if (child.kind == SerialKind.ENUM) child.elementNames.toList() else emptyList()
            val label = id.split('.').joinToString(" › ") { part -> part.replace(Regex("([a-z])([A-Z0-9])"), "$1 $2").replaceFirstChar { c -> c.uppercase() } }
            val type = choices.joinToString().ifEmpty { child.serialName.substringAfterLast('.').trimEnd('?') }
            add("setting.$id", label, "Stored configuration value `$id`.", "Settings", test = unit, sub = id.substringBefore('.'),
                options = type, default = v?.toString()?.take(60) ?: "unset", depends = listOf("SettingsStore"), route = "settings")
            choices.forEach { c ->
                add("option.$id.${slug(c)}", "$label: ${c.lowercase().replace('_', ' ')}", "Selectable value of `$id`.", "Options", sub = id.substringBefore('.'), depends = listOf("setting.$id"), route = "settings")
            }
        }
    }

    private fun build(): List<CatalogEntry> {
        Actions.all.filter { it.id != "none" }.forEach {
            add("action.${it.id}", it.label, "Action usable from gestures, tiles and action widgets.", "Actions", sub = it.group,
                depends = listOf("Action registry"), route = it.route ?: "gestures")
        }
        Themes.builtIn.forEach {
            add("theme.${it.id}", it.name, "${if (it.dark) "Dark" else "Light"} theme, ${it.material.name.lowercase()} surfaces, ${it.player.name.lowercase()} player.",
                "Themes", test = "Text contrast unit tested; appearance not reviewed on a device", sub = if (it.dark) "Dark" else "Light",
                options = "Preview, apply, edit a copy, export, import", route = "themes")
        }
        WidgetKind.entries.forEach {
            add("widget.${it.name.lowercase()}", it.title, it.description, "Widgets", sub = "Widget type", options = "Theme, opacity, corner, font, rows", route = "widgets",
                limits = "Refresh timing is controlled by Android and the launcher.")
        }
        Actions.all.filter { it.id != "none" && it.id != "back" && it.id != "share" }.forEach {
            add("widget.action.${it.id}", "Widget: ${it.label}", "One-tap action widget bound to “${it.label}”. Shares one layout with other action widgets.",
                "Widgets", sub = "Action widget variant", depends = listOf("action.${it.id}"), route = "actionWidgets",
                limits = "Playback actions from a cold start depend on Android background rules.")
        }
        TileKind.entries.forEach {
            add("tile.${it.name.lowercase()}", "Tile: ${it.label}", it.description, "Quick Settings", depends = listOf("action.${it.action}"), route = "tiles",
                limits = "The user adds tiles in Android's editor; Android controls their styling.")
        }
        ListeningModes.builtIn.forEach {
            add("mode.${it.id}", "${it.name} mode", it.description, "Listening modes", tested.takeIf { false } ?: built, unit, route = "modes",
                options = "Schedule, export, save a custom copy")
        }
        EqPresets.builtIn.keys.forEach { add("eq.${slug(it)}", "EQ preset: $it", "Nine-band equalizer curve.", "Audio", sub = "Presets", route = "equalizer", limits = "In-app DSP processes 16-bit PCM only.") }
        GestureTarget.entries.forEach { add("gesture.surface.${it.id}", "Gesture surface: ${it.title}", "Surface with configurable gestures.", "Gestures", sub = "Surface", route = "gestures") }
        GestureKind.entries.forEach { add("gesture.kind.${it.id}", "Gesture: ${it.title}", "Recognised gesture.", "Gestures", test = unit, sub = "Gesture", route = "gestures") }
        settings(Settings.serializer().descriptor, CadenceJson.encodeToJsonElement(Settings.serializer(), Settings()), "")
        curated()
        return out
    }

    /** Capabilities that are not a registry entry. Tab separated: id, name, category, status, route, note. */
    private fun curated() {
        val text = javaClass.getResource("/capabilities.tsv")!!.readText()
        text.lines().filter { it.isNotBlank() && !it.startsWith("#") }.forEach { line ->
            val p = line.split('|')
            val status = mapOf("T" to tested, "B" to built, "P" to "Partially implemented", "N" to "Planned", "X" to "Blocked by platform limitations", "E" to "Requires an external service").getValue(p[3])
            val web = p[0].startsWith("web.")
            add(p[0], p[1], p[5], p[2], status,
                when (p[3]) { "T" -> if (web) "HTTP integration test (tests/api.test.mjs)" else "JVM unit tests"; "B" -> if (web) "Built; not exercised against the live service" else compileOnly; else -> "Not applicable" },
                platforms = if (web) "Web, mobile browser" else "Android", route = p[4], limits = if (p[3] in listOf("T", "B")) "" else p[5])
        }
    }

    @Test fun catalogueIsUniqueAndCurrent() {
        val entries = build()
        assertEquals("duplicate ids", entries.size, entries.map { it.id }.toSet().size)
        val json = Json { encodeDefaults = false; prettyPrint = false }
        val text = "[\n" + entries.joinToString(",\n") { json.encodeToString(CatalogEntry.serializer(), it) } + "\n]\n"
        val file = File("src/main/assets/catalog.json")
        if (System.getenv("CADENCE_WRITE_CATALOG") == "1") {
            file.parentFile.mkdirs()
            file.writeText(text)
            val gestures = GestureEngine.combinationCount(Actions.all.size)
            File("build/catalog-counts.txt").writeText(
                "entries=${entries.size}\ngestureCombinations=$gestures\nthemes=${Themes.builtIn.size}\nwidgetTypes=${WidgetKind.entries.size}\n" +
                    "actionWidgetVariants=${entries.count { it.subcategory == "Action widget variant" }}\nmodes=${ListeningModes.builtIn.size}\ntiles=${TileKind.entries.size}\nactions=${Actions.all.size - 1}\n" +
                    entries.groupingBy { it.status }.eachCount().entries.joinToString("\n") { "status:${it.key}=${it.value}" },
            )
        }
        assertEquals("run with CADENCE_WRITE_CATALOG=1", text, file.readText())
        assertNotNull(ListSerializer(CatalogEntry.serializer()))
    }
}
