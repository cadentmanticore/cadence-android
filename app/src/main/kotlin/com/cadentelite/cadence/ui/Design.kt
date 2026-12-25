package com.cadentelite.cadence.ui

import android.graphics.Typeface
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material.icons.rounded.*
import androidx.compose.material.icons.sharp.*
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cadentelite.cadence.di.AppContainer
import com.cadentelite.cadence.settings.Ease
import com.cadentelite.cadence.settings.FontChoice
import com.cadentelite.cadence.settings.IconSet
import com.cadentelite.cadence.settings.Material
import com.cadentelite.cadence.settings.Settings
import com.cadentelite.cadence.settings.ThemeSpec
import java.io.File

/** Resolved look of the app: theme colors plus every user customization. */
class Ui(val s: Settings, val theme: ThemeSpec, val family: FontFamily) {
    val dark = theme.dark
    val text = Color(theme.text)
    val muted = Color(theme.muted)
    val accent = Color(theme.accent)
    val onAccent = Color(theme.onAccent)
    val surface = Color(theme.surface)
    val ink = Color(theme.ink)
    val corner: Dp = s.geometry.corner.dp
    fun shape(factor: Float = 1f) = RoundedCornerShape((s.geometry.corner * factor).dp)
    fun space(base: Int): Dp = (base * s.geometry.spacing).dp

    private val moving = !s.motion.reduce
    fun millis(base: Int): Int = if (!moving) 0 else (base / s.motion.speed.coerceAtLeast(0.25f)).toInt()
    val animated get() = moving

    fun <T> spec(base: Int = 300): FiniteAnimationSpec<T> = when {
        !moving -> tween(0)
        s.motion.ease == Ease.SPRING -> spring(dampingRatio = 0.7f, stiffness = 300f * s.motion.speed * s.motion.speed)
        else -> tween(
            millis(base),
            easing = when (s.motion.ease) {
                Ease.LINEAR -> LinearEasing
                Ease.SNAPPY -> CubicBezierEasing(0.2f, 0.9f, 0.1f, 1f)
                else -> FastOutSlowInEasing
            },
        )
    }
}

val LocalUi = staticCompositionLocalOf<Ui> { error("No Ui") }
val LocalApp = staticCompositionLocalOf<AppContainer> { error("No container") }

fun fontFamily(choice: FontChoice, path: String): FontFamily = when (choice) {
    FontChoice.SANS -> FontFamily.SansSerif
    FontChoice.LIGHT -> FontFamily(Typeface.create("sans-serif-light", Typeface.NORMAL))
    FontChoice.CONDENSED -> FontFamily(Typeface.create("sans-serif-condensed", Typeface.NORMAL))
    FontChoice.SERIF -> FontFamily.Serif
    FontChoice.MONO -> FontFamily.Monospace
    FontChoice.CUSTOM -> runCatching { FontFamily(Typeface.createFromFile(File(path))) }.getOrDefault(FontFamily.SansSerif)
}

@Composable
fun CadenceTheme(settings: Settings, theme: ThemeSpec, content: @Composable () -> Unit) {
    val family = remember(settings.typo.font, settings.typo.customFontPath) { fontFamily(settings.typo.font, settings.typo.customFontPath) }
    val ui = remember(settings, theme, family) { Ui(settings, theme, family) }
    val scheme = (if (theme.dark) darkColorScheme() else lightColorScheme()).copy(
        primary = ui.accent, onPrimary = ui.onAccent, onSurface = ui.text, onBackground = ui.text,
        onSurfaceVariant = ui.muted, background = Color(theme.bg1),
        surface = if (theme.dark) Color(0xFF15161E) else Color(0xFFF4F5FA),
        surfaceContainerHigh = if (theme.dark) Color(0xFF1C1D27) else Color(0xFFEDEEF5),
        surfaceContainer = if (theme.dark) Color(0xFF1C1D27) else Color(0xFFEDEEF5),
        surfaceContainerLow = if (theme.dark) Color(0xFF17181F) else Color(0xFFF1F2F8),
        secondaryContainer = ui.accent.copy(alpha = 0.18f), onSecondaryContainer = ui.text,
        outline = ui.muted.copy(alpha = 0.5f), surfaceVariant = ui.text.copy(alpha = 0.12f),
    )
    val density = LocalDensity.current
    MaterialTheme(colorScheme = scheme) {
        CompositionLocalProvider(
            LocalUi provides ui,
            LocalContentColor provides ui.text,
            LocalDensity provides Density(density.density, density.fontScale * settings.typo.scale),
            content = content,
        )
    }
}

enum class Size { DISPLAY, TITLE, HEADING, BODY, LABEL, CAPTION }

/** All app text goes through here so font, weight and spacing settings apply everywhere. */
@Composable
fun T(
    value: String,
    size: Size = Size.BODY,
    modifier: Modifier = Modifier,
    color: Color = LocalContentColor.current,
    lines: Int = Int.MAX_VALUE,
    align: TextAlign? = null,
    weight: Int = 0,
) {
    val ui = LocalUi.current
    val (points, base) = when (size) {
        Size.DISPLAY -> 28 to 700
        Size.TITLE -> 22 to 700
        Size.HEADING -> 16 to 600
        Size.BODY -> 14 to 500
        Size.LABEL -> 12 to 500
        Size.CAPTION -> 11 to 400
    }
    Text(
        value,
        modifier = modifier,
        color = color,
        maxLines = lines,
        overflow = TextOverflow.Ellipsis,
        textAlign = align,
        style = TextStyle(
            fontFamily = ui.family,
            fontSize = points.sp,
            lineHeight = (points * 1.3f * ui.s.typo.lineSpacing).sp,
            fontWeight = FontWeight(((if (weight > 0) weight else base) + ui.s.typo.weight).coerceIn(100, 900)),
        ),
    )
}

enum class Kind { PANEL, FEATURE, CHIP, BAR }

/** The liquid-glass material. Each component category gets its own treatment. */
@Composable
fun Modifier.glass(kind: Kind = Kind.PANEL, corner: Float = 1f, selected: Boolean = false, tinted: Boolean = true): Modifier {
    val ui = LocalUi.current
    val g = ui.s.glass
    val shape = ui.shape(corner)
    val strength = when (kind) {
        Kind.PANEL -> 0.85f
        Kind.FEATURE -> 1.55f
        Kind.CHIP -> 0.9f
        Kind.BAR -> 1.25f
    }
    val material = g.material
    val alpha = when (material) {
        Material.SOLID -> 1f
        Material.CLEAR -> g.opacity * 0.45f * strength
        Material.CERAMIC -> (g.opacity * 0.6f + 0.4f) * strength
        else -> g.opacity * strength
    }.coerceIn(0f, 1f)
    val base = when {
        selected -> ui.accent
        kind == Kind.FEATURE -> ui.ink.copy(alpha = if (material == Material.SOLID) 1f else (0.45f + g.opacity * 0.75f).coerceAtMost(0.96f))
        ui.dark && kind == Kind.BAR && android.os.Build.VERSION.SDK_INT < 31 -> ui.surface.copy(alpha = 0.3f + g.opacity * 0.2f)
        ui.dark -> ui.surface.copy(alpha = if (material == Material.SOLID) 1f else alpha * 0.34f)
        kind == Kind.BAR && android.os.Build.VERSION.SDK_INT < 31 -> ui.surface.copy(alpha = alpha.coerceAtLeast(0.9f))
        else -> ui.surface.copy(alpha = alpha)
    }
    var m = this
    if ((material == Material.SOLID || material == Material.CERAMIC) && g.depth > 0) m = m.shadow((g.depth * 6).dp, shape)
    m = m.clip(shape)
    if (tinted) m = m.background(base)
    if (material == Material.METAL && !selected) {
        m = m.background(Brush.linearGradient(listOf(Color.White.copy(0.22f), Color.Transparent, Color.White.copy(0.14f), Color.Black.copy(0.08f), Color.White.copy(0.18f))))
    }
    val lit = if (ui.dark || kind == Kind.FEATURE) 0.55f else 1f
    m = m.drawWithContent {
        if (material != Material.SOLID) {
            // Reflection sweeping from the top-left, a soft highlight and a shaded lower edge for depth.
            drawRect(
                Brush.linearGradient(
                    0f to Color.White.copy(0.30f * g.reflection * lit), 0.42f to Color.Transparent,
                    start = Offset.Zero, end = Offset(size.width * 0.75f, size.height * 1.1f),
                ),
            )
            drawRect(
                Brush.radialGradient(
                    listOf(Color.White.copy(0.20f * g.highlight * lit), Color.Transparent),
                    center = Offset(size.width * 0.85f, 0f), radius = size.width * 0.55f + 1f,
                ),
            )
            drawRect(Brush.verticalGradient(0.65f to Color.Transparent, 1f to Color(0xFF20233A).copy(0.16f * g.depth)))
        }
        drawContent()
    }
    if (g.border > 0.01f) {
        val edge = g.border * if (ui.dark || kind == Kind.FEATURE) 0.55f else 1f
        m = m.border(
            1.dp,
            Brush.linearGradient(listOf(Color.White.copy(edge), Color.White.copy(edge * 0.15f), Color.White.copy(edge * 0.55f))),
            shape,
        )
    }
    return m
}

/** Content color to use on a [Kind.FEATURE] surface, which stays dark in every theme. */
val OnFeature = Color(0xFFF5F6FC)
val OnFeatureMuted = Color(0xFFB9BCCF)

enum class Glyph {
    Home, Search, Library, Settings, Person, Play, Pause, Next, Previous, Shuffle, Repeat, RepeatOne, Heart, HeartOutline,
    Playlist, History, Download, Music, Album, Artist, Genre, Folder, More, Back, Chevron, Lyrics, Queue, Equalizer, Palette,
    Cloud, Storage, Bell, Lock, Info, Add, Close, Delete, Timer, Up, Down, Check, Edit, Share, Widgets, Display, Car, Spark,
    Gesture, Motion, Type, Shape, Image, Refresh, Speed, Output, Radio, Glass,
}

@Composable
fun vector(glyph: Glyph): ImageVector {
    val set = LocalUi.current.s.icons.set
    fun pick(r: () -> ImageVector, o: () -> ImageVector, s: () -> ImageVector, f: () -> ImageVector) = when (set) {
        IconSet.ROUNDED -> r()
        IconSet.OUTLINED -> o()
        IconSet.SHARP -> s()
        IconSet.FILLED -> f()
    }
    return when (glyph) {
        Glyph.Home -> pick({ Icons.Rounded.Home }, { Icons.Outlined.Home }, { Icons.Sharp.Home }, { Icons.Filled.Home })
        Glyph.Search -> pick({ Icons.Rounded.Search }, { Icons.Outlined.Search }, { Icons.Sharp.Search }, { Icons.Filled.Search })
        Glyph.Library -> pick({ Icons.Rounded.GraphicEq }, { Icons.Outlined.GraphicEq }, { Icons.Sharp.GraphicEq }, { Icons.Filled.GraphicEq })
        Glyph.Settings -> pick({ Icons.Rounded.Settings }, { Icons.Outlined.Settings }, { Icons.Sharp.Settings }, { Icons.Filled.Settings })
        Glyph.Person -> pick({ Icons.Rounded.Person }, { Icons.Outlined.Person }, { Icons.Sharp.Person }, { Icons.Filled.Person })
        Glyph.Play -> pick({ Icons.Rounded.PlayArrow }, { Icons.Outlined.PlayArrow }, { Icons.Sharp.PlayArrow }, { Icons.Filled.PlayArrow })
        Glyph.Pause -> pick({ Icons.Rounded.Pause }, { Icons.Outlined.Pause }, { Icons.Sharp.Pause }, { Icons.Filled.Pause })
        Glyph.Next -> pick({ Icons.Rounded.SkipNext }, { Icons.Outlined.SkipNext }, { Icons.Sharp.SkipNext }, { Icons.Filled.SkipNext })
        Glyph.Previous -> pick({ Icons.Rounded.SkipPrevious }, { Icons.Outlined.SkipPrevious }, { Icons.Sharp.SkipPrevious }, { Icons.Filled.SkipPrevious })
        Glyph.Shuffle -> pick({ Icons.Rounded.Shuffle }, { Icons.Outlined.Shuffle }, { Icons.Sharp.Shuffle }, { Icons.Filled.Shuffle })
        Glyph.Repeat -> pick({ Icons.Rounded.Repeat }, { Icons.Outlined.Repeat }, { Icons.Sharp.Repeat }, { Icons.Filled.Repeat })
        Glyph.RepeatOne -> pick({ Icons.Rounded.RepeatOne }, { Icons.Outlined.RepeatOne }, { Icons.Sharp.RepeatOne }, { Icons.Filled.RepeatOne })
        Glyph.Heart -> pick({ Icons.Rounded.Favorite }, { Icons.Outlined.Favorite }, { Icons.Sharp.Favorite }, { Icons.Filled.Favorite })
        Glyph.HeartOutline -> pick({ Icons.Rounded.FavoriteBorder }, { Icons.Outlined.FavoriteBorder }, { Icons.Sharp.FavoriteBorder }, { Icons.Filled.FavoriteBorder })
        Glyph.Playlist -> pick({ Icons.Rounded.QueueMusic }, { Icons.Outlined.QueueMusic }, { Icons.Sharp.QueueMusic }, { Icons.Filled.QueueMusic })
        Glyph.History -> pick({ Icons.Rounded.History }, { Icons.Outlined.History }, { Icons.Sharp.History }, { Icons.Filled.History })
        Glyph.Download -> pick({ Icons.Rounded.Download }, { Icons.Outlined.Download }, { Icons.Sharp.Download }, { Icons.Filled.Download })
        Glyph.Music -> pick({ Icons.Rounded.MusicNote }, { Icons.Outlined.MusicNote }, { Icons.Sharp.MusicNote }, { Icons.Filled.MusicNote })
        Glyph.Album -> pick({ Icons.Rounded.Album }, { Icons.Outlined.Album }, { Icons.Sharp.Album }, { Icons.Filled.Album })
        Glyph.Artist -> pick({ Icons.Rounded.Mic }, { Icons.Outlined.Mic }, { Icons.Sharp.Mic }, { Icons.Filled.Mic })
        Glyph.Genre -> pick({ Icons.Rounded.Category }, { Icons.Outlined.Category }, { Icons.Sharp.Category }, { Icons.Filled.Category })
        Glyph.Folder -> pick({ Icons.Rounded.Folder }, { Icons.Outlined.Folder }, { Icons.Sharp.Folder }, { Icons.Filled.Folder })
        Glyph.More -> pick({ Icons.Rounded.MoreVert }, { Icons.Outlined.MoreVert }, { Icons.Sharp.MoreVert }, { Icons.Filled.MoreVert })
        Glyph.Back -> pick({ Icons.Rounded.ArrowBack }, { Icons.Outlined.ArrowBack }, { Icons.Sharp.ArrowBack }, { Icons.Filled.ArrowBack })
        Glyph.Chevron -> pick({ Icons.Rounded.ChevronRight }, { Icons.Outlined.ChevronRight }, { Icons.Sharp.ChevronRight }, { Icons.Filled.ChevronRight })
        Glyph.Lyrics -> pick({ Icons.Rounded.Lyrics }, { Icons.Outlined.Lyrics }, { Icons.Sharp.Lyrics }, { Icons.Filled.Lyrics })
        Glyph.Queue -> pick({ Icons.Rounded.PlaylistPlay }, { Icons.Outlined.PlaylistPlay }, { Icons.Sharp.PlaylistPlay }, { Icons.Filled.PlaylistPlay })
        Glyph.Equalizer -> pick({ Icons.Rounded.Equalizer }, { Icons.Outlined.Equalizer }, { Icons.Sharp.Equalizer }, { Icons.Filled.Equalizer })
        Glyph.Palette -> pick({ Icons.Rounded.Palette }, { Icons.Outlined.Palette }, { Icons.Sharp.Palette }, { Icons.Filled.Palette })
        Glyph.Cloud -> pick({ Icons.Rounded.Cloud }, { Icons.Outlined.Cloud }, { Icons.Sharp.Cloud }, { Icons.Filled.Cloud })
        Glyph.Storage -> pick({ Icons.Rounded.Storage }, { Icons.Outlined.Storage }, { Icons.Sharp.Storage }, { Icons.Filled.Storage })
        Glyph.Bell -> pick({ Icons.Rounded.Notifications }, { Icons.Outlined.Notifications }, { Icons.Sharp.Notifications }, { Icons.Filled.Notifications })
        Glyph.Lock -> pick({ Icons.Rounded.Lock }, { Icons.Outlined.Lock }, { Icons.Sharp.Lock }, { Icons.Filled.Lock })
        Glyph.Info -> pick({ Icons.Rounded.Info }, { Icons.Outlined.Info }, { Icons.Sharp.Info }, { Icons.Filled.Info })
        Glyph.Add -> pick({ Icons.Rounded.Add }, { Icons.Outlined.Add }, { Icons.Sharp.Add }, { Icons.Filled.Add })
        Glyph.Close -> pick({ Icons.Rounded.Close }, { Icons.Outlined.Close }, { Icons.Sharp.Close }, { Icons.Filled.Close })
        Glyph.Delete -> pick({ Icons.Rounded.Delete }, { Icons.Outlined.Delete }, { Icons.Sharp.Delete }, { Icons.Filled.Delete })
        Glyph.Timer -> pick({ Icons.Rounded.Timer }, { Icons.Outlined.Timer }, { Icons.Sharp.Timer }, { Icons.Filled.Timer })
        Glyph.Up -> pick({ Icons.Rounded.KeyboardArrowUp }, { Icons.Outlined.KeyboardArrowUp }, { Icons.Sharp.KeyboardArrowUp }, { Icons.Filled.KeyboardArrowUp })
        Glyph.Down -> pick({ Icons.Rounded.KeyboardArrowDown }, { Icons.Outlined.KeyboardArrowDown }, { Icons.Sharp.KeyboardArrowDown }, { Icons.Filled.KeyboardArrowDown })
        Glyph.Check -> pick({ Icons.Rounded.Check }, { Icons.Outlined.Check }, { Icons.Sharp.Check }, { Icons.Filled.Check })
        Glyph.Edit -> pick({ Icons.Rounded.Edit }, { Icons.Outlined.Edit }, { Icons.Sharp.Edit }, { Icons.Filled.Edit })
        Glyph.Share -> pick({ Icons.Rounded.Share }, { Icons.Outlined.Share }, { Icons.Sharp.Share }, { Icons.Filled.Share })
        Glyph.Widgets -> pick({ Icons.Rounded.Widgets }, { Icons.Outlined.Widgets }, { Icons.Sharp.Widgets }, { Icons.Filled.Widgets })
        Glyph.Display -> pick({ Icons.Rounded.Bedtime }, { Icons.Outlined.Bedtime }, { Icons.Sharp.Bedtime }, { Icons.Filled.Bedtime })
        Glyph.Car -> pick({ Icons.Rounded.DirectionsCar }, { Icons.Outlined.DirectionsCar }, { Icons.Sharp.DirectionsCar }, { Icons.Filled.DirectionsCar })
        Glyph.Spark -> pick({ Icons.Rounded.AutoAwesome }, { Icons.Outlined.AutoAwesome }, { Icons.Sharp.AutoAwesome }, { Icons.Filled.AutoAwesome })
        Glyph.Gesture -> pick({ Icons.Rounded.Gesture }, { Icons.Outlined.Gesture }, { Icons.Sharp.Gesture }, { Icons.Filled.Gesture })
        Glyph.Motion -> pick({ Icons.Rounded.Animation }, { Icons.Outlined.Animation }, { Icons.Sharp.Animation }, { Icons.Filled.Animation })
        Glyph.Type -> pick({ Icons.Rounded.TextFields }, { Icons.Outlined.TextFields }, { Icons.Sharp.TextFields }, { Icons.Filled.TextFields })
        Glyph.Shape -> pick({ Icons.Rounded.Crop }, { Icons.Outlined.Crop }, { Icons.Sharp.Crop }, { Icons.Filled.Crop })
        Glyph.Image -> pick({ Icons.Rounded.Image }, { Icons.Outlined.Image }, { Icons.Sharp.Image }, { Icons.Filled.Image })
        Glyph.Refresh -> pick({ Icons.Rounded.Refresh }, { Icons.Outlined.Refresh }, { Icons.Sharp.Refresh }, { Icons.Filled.Refresh })
        Glyph.Speed -> pick({ Icons.Rounded.Speed }, { Icons.Outlined.Speed }, { Icons.Sharp.Speed }, { Icons.Filled.Speed })
        Glyph.Output -> pick({ Icons.Rounded.Speaker }, { Icons.Outlined.Speaker }, { Icons.Sharp.Speaker }, { Icons.Filled.Speaker })
        Glyph.Radio -> pick({ Icons.Rounded.Radio }, { Icons.Outlined.Radio }, { Icons.Sharp.Radio }, { Icons.Filled.Radio })
        Glyph.Glass -> pick({ Icons.Rounded.BlurOn }, { Icons.Outlined.BlurOn }, { Icons.Sharp.BlurOn }, { Icons.Filled.BlurOn })
    }
}

@Composable
fun Ic(glyph: Glyph, label: String?, modifier: Modifier = Modifier, size: Int = 22, tint: Color = LocalContentColor.current) {
    Icon(vector(glyph), label, modifier.size((size * LocalUi.current.s.icons.size).dp), tint)
}

private fun markPath() = Path().apply {
    moveTo(58f, 27f); lineTo(69f, 38f); lineTo(52f, 55f); lineTo(59f, 62f); lineTo(59f, 52f); lineTo(81f, 52f)
    lineTo(81f, 64f); lineTo(62f, 83f); lineTo(58f, 83f); lineTo(30f, 55f); close()
}

/** The Cadence mark: an angular, optically centred monogram. */
@Composable
fun CadenceMark(modifier: Modifier, color: Color = LocalContentColor.current) {
    Canvas(modifier) {
        val s = size.minDimension / 58f
        translate(size.width / 2 - 55.5f * s, size.height / 2 - 55f * s) {
            scale(s, pivot = Offset.Zero) { drawPath(markPath(), color) }
        }
    }
}
