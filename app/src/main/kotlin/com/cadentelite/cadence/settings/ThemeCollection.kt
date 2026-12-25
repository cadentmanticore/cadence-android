package com.cadentelite.cadence.settings

/**
 * Additional curated palettes. Each row is: name, background, deep background, highlight, accent.
 * A collection shares one surface treatment so its themes feel like a family.
 */
object ThemeCollection {
    private class Style(
        val dark: Boolean, val material: Material, val font: FontChoice, val corner: Float,
        val player: PlayerLayout, val nav: NavStyle, val progress: ProgressStyle,
    )

    private fun build(style: Style, rows: String): List<ThemeSpec> = rows.trim().lines().map { line ->
        val p = line.trim().split(',')
        val (bg1, bg2, bg3, accent) = p.drop(1).map { 0xFF000000 or it.toLong(16) }
        val id = p[0].lowercase().replace(Regex("[^a-z0-9]+"), "_")
        ThemeSpec(
            id = id, name = p[0], dark = style.dark, bg1 = bg1, bg2 = bg2, bg3 = bg3,
            surface = if (style.dark) mix(bg3, 0xFFFFFFFF, 0.14f) else 0xFFFFFFFF,
            text = if (style.dark) 0xFFF5F6FC else 0xFF0E0F16,
            muted = if (style.dark) 0xFFC3C6D8 else 0xFF3F4254,
            accent = accent,
            onAccent = if (style.dark) 0xFF0B0C12 else 0xFFFFFFFF,
            ink = if (style.dark) mix(bg2, 0xFF000000, 0.4f) else mix(accent, 0xFF000000, 0.55f),
            material = style.material, font = style.font, corner = style.corner, player = style.player,
            nav = style.nav, progress = style.progress,
            tile = if (style.dark) TileStyle.GLASS else TileStyle.INK,
            artOpacity = if (style.dark) 0.45f else 0.22f,
        )
    }

    private fun mix(a: Long, b: Long, t: Float): Long {
        fun channel(shift: Int) = (((a shr shift and 0xFF) * (1 - t)) + ((b shr shift and 0xFF) * t)).toLong() shl shift
        return 0xFF000000 or channel(16) or channel(8) or channel(0)
    }

    val all: List<ThemeSpec> by lazy {
        // Minerals: clear glass, rounded, immersive.
        build(Style(true, Material.CLEAR, FontChoice.SANS, 22f, PlayerLayout.IMMERSIVE, NavStyle.FLOATING, ProgressStyle.LINE), """
            Sapphire,0c1a45,040a1f,1f3f8f,8fb4ff
            Amethyst,2a1248,100621,56278c,d3a8ff
            Jade,0a2b22,03110d,176048,86e6bd
            Garnet,2e0a12,120307,6b1a2b,ff9db0
            Topaz,2b1d05,110b02,6e4b0d,ffd27a
            Onyx Vein,121214,060607,34343c,d6d8e4
            Lapis,0d1656,05081f,2a3ca8,a9b8ff
            Malachite,062a1f,020f0b,0f6a4a,6ff0b6
            Moonstone,1c2433,0b0f17,465a7d,cfe0ff
            Fire Opal,31120a,130603,8a2f14,ffac85
        """) +
        // Nature: frosted, soft, wave progress.
        build(Style(true, Material.FROST, FontChoice.LIGHT, 26f, PlayerLayout.IMMERSIVE, NavStyle.FLOATING, ProgressStyle.WAVE), """
            Pine Forest,10261a,06110b,28543a,a6e3b4
            Glacier Night,0b2430,041017,1d566e,a8ecff
            Desert Dusk,33201a,150c09,7a4632,ffc4a3
            Monsoon,17262b,081013,35565f,a9dbe4
            Volcanic,240b08,0d0403,5e1f14,ff9579
            Lagoon,042c2f,011214,0b6a70,7ff2ea
            Highland,1f2416,0c0f08,49562f,d8e89e
            Tidepool,08212d,030e14,12506a,8fd8f5
            Wildfire Sky,2d1420,11070c,71304d,ffa9c4
            Starfield,0a0c1f,020309,23285c,c5caff
        """) +
        // Studio: solid surfaces, condensed type, docked navigation.
        build(Style(true, Material.SOLID, FontChoice.CONDENSED, 8f, PlayerLayout.SPLIT, NavStyle.DOCKED, ProgressStyle.THICK), """
            Control Room,1a1c1f,0b0c0e,33373d,7ee0a2
            Tape Deck,221c17,0f0c0a,43382e,ffb454
            Console Blue,141b26,080b11,2b3a52,79b8ff
            VU Amber,1d1606,0b0802,453410,ffcc4d
            Patch Bay,1b1620,0b090d,392f44,c9a6ff
            Red Light,1f0e0e,0c0505,451e1e,ff8a80
            Slate Rack,20252b,0e1013,3c454f,b8c9da
            Phosphor,07150b,020603,123018,6dff8f
            Mixdown,101418,050709,252e37,5ee6e0
            Limiter,191919,070707,303030,ffffff
        """) +
        // Neon: glass, spring shapes, card player.
        build(Style(true, Material.CLEAR, FontChoice.SANS, 16f, PlayerLayout.CARD, NavStyle.FLOATING, ProgressStyle.WAVE), """
            Synthwave,1c0836,09031a,4d1785,ff7ad9
            Cyber Teal,021c24,000a0d,064c60,3dfbff
            Laser Lime,111a02,060900,2f4706,c6ff3d
            Magenta Pulse,26031f,0e010c,66084f,ff66cc
            Electric Indigo,0d0a3d,040318,241d9c,9f97ff
            Arcade,180b2e,080312,3b1b70,ffe45c
            Night Market,1f0a1c,0c030b,52194a,ff9e5e
            Ultraviolet,160433,070114,38097f,c58bff
            Hologram,0b1b33,040a14,1b4480,9dffe8
            Sunset Drive,2b0b2c,100311,6a1a5a,ff9a8b
        """) +
        // Vintage: metal, serif, turntable.
        build(Style(true, Material.METAL, FontChoice.SERIF, 14f, PlayerLayout.VINYL, NavStyle.FLOATING, ProgressStyle.LINE), """
            Walnut,2a1a10,110a06,5a3a22,f0c9a0
            Brass Horn,2a2108,100d03,5f4b14,f5d67b
            Shellac,151110,080606,332a27,e9d6c6
            Jazz Club,1b0f24,0a060e,40234f,e6b8f5
            Velvet Lounge,2c0a1a,11040a,651840,ffadd0
            Sepia Press,261d12,0f0b07,534028,ecd3aa
            Copper Coil,2b150c,110804,663019,ffb38a
            Midnight Radio,0e1726,050a11,213658,b9d0f5
            Olive Valve,1e200f,0b0c05,444822,dfe59a
            Gramophone,121212,050505,2e2a1e,d9c27a
        """) +
        // Paper: ceramic, serif, card player.
        build(Style(false, Material.CERAMIC, FontChoice.SERIF, 20f, PlayerLayout.CARD, NavStyle.FLOATING, ProgressStyle.LINE), """
            Linen,f6f1e7,e2d8c6,fffdf8,5a4326
            Parchment,f5ead0,dfcea6,fdf7e6,6a4a0c
            Porcelain,f4f7fa,d7e0e9,ffffff,1f3f63
            Oat Milk,f3ede4,ddd1c0,fbf8f3,4e3b2c
            Blush Paper,fbeeee,ecd0d0,fff8f8,7a2634
            Sage Page,eef3ea,d2dfcb,f9fbf7,2f5230
            Sky Journal,eaf3fc,c9ddf2,f7fbff,14487a
            Lavender Note,f2eefb,d9cff0,fbf9ff,48307e
            Apricot,fdf0e3,f2d5b6,fff9f3,853e0c
            Newsprint,ececea,d3d3cf,f8f8f6,1c1c1c
        """) +
        // Bright: clear glass, large corners, minimal navigation.
        build(Style(false, Material.CLEAR, FontChoice.SANS, 28f, PlayerLayout.IMMERSIVE, NavStyle.MINIMAL, ProgressStyle.THICK), """
            Citrus,fff7d6,ffe58a,fffced,6b4e00
            Peppermint,e2fbf0,b2ecd4,f4fef9,0a5c3d
            Bubblegum,ffe6f4,ffc2e2,fff5fb,8a0f57
            Cornflower,e6edff,bfd0ff,f6f8ff,1e338f
            Coral Reef,ffe8e2,ffc1b2,fff6f3,8f2412
            Seafoam,e0f8f8,aee6e6,f3fdfd,07565c
            Lilac Air,f1e8ff,d7c2fb,faf6ff,4b1d8f
            Honeydew,edfadd,ceeea6,f8fdf0,36580a
            Daybreak,fff0e0,ffd1a8,fff8f0,8a3b00
            Cotton Cloud,eef2f7,d3ddec,fafbfd,2b3a57
        """) +
        // High contrast and accessibility: solid, plain, thick progress.
        build(Style(true, Material.SOLID, FontChoice.SANS, 10f, PlayerLayout.MINIMAL, NavStyle.DOCKED, ProgressStyle.THICK), """
            Contrast Yellow,000000,000000,141400,ffee00
            Contrast Cyan,000000,000000,001416,00f0ff
            Contrast Green,000000,000000,001400,3dff6a
        """) +
        // Gallery: ceramic surfaces, light type, turntable presentation.
        build(Style(false, Material.CERAMIC, FontChoice.LIGHT, 12f, PlayerLayout.VINYL, NavStyle.DOCKED, ProgressStyle.LINE), """
            Gallery White,fafafa,e4e4e6,ffffff,202024
            Terracotta Wall,f7e7df,e5c3b0,fdf5f1,7c2d12
            Museum Blue,e8eef6,c3d2e6,f8fafd,163a66
            Olive Plaster,eef0e2,d6dabb,f9faf2,48511a
            Rose Marble,f7ebee,e3c5cd,fdf7f8,6d1f36
            Sandstone,f1e9dc,d9c9ac,faf6ef,59401c
            Mint Atrium,e6f4ee,bfe2d3,f6fcf9,11503a
            Violet Salon,efeaf7,d4c8ec,faf8fd,3f2a78
        """)
    }
}
