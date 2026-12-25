package com.cadentelite.cadence.settings

import kotlinx.serialization.Serializable

/** A complete theme: palette, surface material, backdrop, player, navigation and typography. Colors are ARGB. */
@Serializable
data class ThemeSpec(
    val id: String,
    val name: String,
    val dark: Boolean,
    val bg1: Long,
    val bg2: Long,
    val bg3: Long,
    val surface: Long,
    val text: Long,
    val muted: Long,
    val accent: Long,
    val onAccent: Long,
    val ink: Long, // featured dark cards and icon tiles
    val material: Material = Material.FROST,
    val font: FontChoice = FontChoice.SANS,
    val corner: Float = 18f,
    val nav: NavStyle = NavStyle.FLOATING,
    val player: PlayerLayout = PlayerLayout.IMMERSIVE,
    val progress: ProgressStyle = ProgressStyle.LINE,
    val tile: TileStyle = TileStyle.INK,
    val reflection: Float = 0.5f,
    val artOpacity: Float = 0.4f,
)

object Themes {
    private fun light(
        id: String, name: String, bg1: Long, bg2: Long, bg3: Long, accent: Long, ink: Long,
        material: Material = Material.FROST, font: FontChoice = FontChoice.SANS, corner: Float = 18f,
        player: PlayerLayout = PlayerLayout.IMMERSIVE, nav: NavStyle = NavStyle.FLOATING,
    ) = ThemeSpec(id, name, false, bg1, bg2, bg3, 0xFFFFFFFF, 0xFF0E0F16, 0xFF4A4D60, accent, 0xFFFFFFFF, ink,
        material, font, corner, nav, player, artOpacity = 0.28f)

    private fun dark(
        id: String, name: String, bg1: Long, bg2: Long, bg3: Long, surface: Long, accent: Long,
        material: Material = Material.FROST, font: FontChoice = FontChoice.SANS, corner: Float = 18f,
        player: PlayerLayout = PlayerLayout.IMMERSIVE, nav: NavStyle = NavStyle.FLOATING,
        progress: ProgressStyle = ProgressStyle.LINE, tile: TileStyle = TileStyle.GLASS,
    ) = ThemeSpec(id, name, true, bg1, bg2, bg3, surface, 0xFFF5F6FC, 0xFFB3B6CA, accent, 0xFF0B0C12, 0xFF07080D,
        material, font, corner, nav, player, progress, tile, artOpacity = 0.55f)

    val pureWhite = light("pure_white", "Pure White", 0xFFFFFFFF, 0xFFFFFFFF, 0xFFF4F4F6, 0xFF000000, 0xFF000000, Material.SOLID)
        .copy(surface = 0xFFF2F2F4, artOpacity = 0f, reflection = 0f)
    val pureBlack = dark("pure_black", "Pure Black", 0xFF000000, 0xFF000000, 0xFF000000, 0xFF161616, 0xFFFFFFFF, Material.SOLID)
        .copy(artOpacity = 0f, reflection = 0f)

    val builtIn: List<ThemeSpec> by lazy { listOf(
        light("liquid_silver", "Liquid Silver", 0xFFCDD0E0, 0xFF9A9EB8, 0xFFE4E5EF, 0xFF0D0E15, 0xFF07080D),
        pureWhite,
        pureBlack,
        light("pearl", "Pearl", 0xFFF6F1EE, 0xFFDCD3D8, 0xFFFFFBF7, 0xFF3B2F3A, 0xFF241C24, Material.CERAMIC, corner = 24f),
        light("silver_mist", "Silver Mist", 0xFFDDE1E6, 0xFFB5BCC7, 0xFFEEF0F3, 0xFF2A313D, 0xFF161B24, player = PlayerLayout.CARD),
        light("arctic_glass", "Arctic Glass", 0xFFE3F4FC, 0xFFA9CFE6, 0xFFF4FBFF, 0xFF0B4A70, 0xFF062033, Material.CLEAR, corner = 22f),
        light("frost", "Frost", 0xFFEDF2FA, 0xFFC5CEE4, 0xFFFFFFFF, 0xFF26345C, 0xFF111A33, font = FontChoice.LIGHT, corner = 26f),
        dark("graphite", "Graphite", 0xFF2B2D31, 0xFF141518, 0xFF3A3D43, 0xFF4A4D55, 0xFFE3E5EA, Material.SOLID, corner = 12f, nav = NavStyle.DOCKED),
        dark("obsidian", "Obsidian", 0xFF0B0B10, 0xFF000000, 0xFF1B1724, 0xFF2A2633, 0xFFD9D4EC, Material.METAL, corner = 14f),
        dark("midnight_glass", "Midnight Glass", 0xFF12162B, 0xFF05060E, 0xFF252C55, 0xFF6C77B8, 0xFFB9C4FF, Material.CLEAR),
        dark("deep_ocean", "Deep Ocean", 0xFF042338, 0xFF010A14, 0xFF07506B, 0xFF2D86A6, 0xFF7FE1F0, progress = ProgressStyle.WAVE),
        dark("aurora", "Aurora", 0xFF0B1E2D, 0xFF2A0F45, 0xFF0F6B5E, 0xFF62C7B4, 0xFF9CFFD8, Material.CLEAR, corner = 26f, progress = ProgressStyle.WAVE),
        dark("emerald_glass", "Emerald Glass", 0xFF06261C, 0xFF020D0A, 0xFF0E5A43, 0xFF2FA57E, 0xFF8EF0C4),
        light("rose_quartz", "Rose Quartz", 0xFFF6DCE4, 0xFFD9A7BC, 0xFFFCEFF3, 0xFF6B2141, 0xFF2E0E1D, corner = 26f, player = PlayerLayout.CARD),
        light("champagne", "Champagne", 0xFFF3E8CF, 0xFFCFB98A, 0xFFFBF5E6, 0xFF5A4210, 0xFF241A06, Material.METAL, FontChoice.SERIF),
        dark("violet_haze", "Violet Haze", 0xFF24113F, 0xFF0B0518, 0xFF5B2A86, 0xFF9C6BD0, 0xFFE0C3FF, corner = 24f),
        dark("crimson_noir", "Crimson Noir", 0xFF1A0509, 0xFF000000, 0xFF4A0B16, 0xFF8E2A38, 0xFFFF8E9B, font = FontChoice.CONDENSED, corner = 8f),
        dark("solar_gold", "Solar Gold", 0xFF1F1604, 0xFF080500, 0xFF5C420A, 0xFFAA8328, 0xFFFFD873, Material.METAL, player = PlayerLayout.VINYL),
        light("monochrome_studio", "Monochrome Studio", 0xFFEDEDED, 0xFFCFCFCF, 0xFFFAFAFA, 0xFF000000, 0xFF000000, Material.SOLID, FontChoice.MONO, 4f, PlayerLayout.MINIMAL, NavStyle.DOCKED),
        light("ceramic", "Ceramic", 0xFFEFEBE4, 0xFFDAD3C8, 0xFFF9F7F3, 0xFF33302A, 0xFF23211D, Material.CERAMIC, corner = 30f, player = PlayerLayout.CARD),
        dark("carbon", "Carbon", 0xFF151515, 0xFF090909, 0xFF232323, 0xFF343434, 0xFFFF7A45, Material.SOLID, FontChoice.CONDENSED, 6f, PlayerLayout.SPLIT, NavStyle.DOCKED, ProgressStyle.THICK),
        dark("blue_hour", "Blue Hour", 0xFF1B2A57, 0xFF0A0F24, 0xFF3D5698, 0xFF7C93D6, 0xFFC7D5FF, font = FontChoice.LIGHT, corner = 22f),
        dark("titanium", "Titanium", 0xFF5A5C63, 0xFF26272C, 0xFF7A7C85, 0xFF9C9FAA, 0xFFF0F1F6, Material.METAL, corner = 14f),
        dark("lunar", "Lunar", 0xFF23242E, 0xFF07070B, 0xFF6A6D85, 0xFF8D90AA, 0xFFFFFFFF, player = PlayerLayout.VINYL, font = FontChoice.SERIF),
        light("cloud_nine", "Cloud Nine", 0xFFE8E6F8, 0xFFB7B2E0, 0xFFF7F6FF, 0xFF2C2470, 0xFF130F38, Material.CLEAR, corner = 28f),
    ) + ThemeCollection.all }

    const val SYSTEM_ID = "system"

    fun all(settings: Settings): List<ThemeSpec> = builtIn + settings.customThemes

    fun resolve(settings: Settings, systemDark: Boolean, id: String = settings.themeId): ThemeSpec =
        if (id == SYSTEM_ID) {
            if (systemDark) pureBlack else pureWhite
        } else {
            all(settings).firstOrNull { it.id == id } ?: builtIn.first()
        }

    /** Writes a theme's choices into the settings, honouring the user's apply scope. */
    fun apply(settings: Settings, id: String, systemDark: Boolean): Settings {
        val theme = resolve(settings, systemDark, id)
        val scope = settings.scope
        return settings.copy(
            themeId = id,
            widgetThemeId = if (scope.widgets) "" else settings.widgetThemeId.ifEmpty { settings.themeId },
            glass = settings.glass.copy(material = theme.material, reflection = theme.reflection),
            typo = settings.typo.copy(font = theme.font),
            geometry = settings.geometry.copy(
                corner = theme.corner,
                nav = if (scope.navigation) theme.nav else settings.geometry.nav,
            ),
            player = if (scope.player) settings.player.copy(layout = theme.player, progress = theme.progress) else settings.player,
            icons = settings.icons.copy(tile = theme.tile),
            backdrop = settings.backdrop.copy(color1 = 0, color2 = 0, opacity = theme.artOpacity),
        )
    }
}
