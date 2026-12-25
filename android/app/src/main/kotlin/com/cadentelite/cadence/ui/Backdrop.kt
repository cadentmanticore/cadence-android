package com.cadentelite.cadence.ui

import android.graphics.Bitmap
import android.graphics.BlurMaskFilter
import android.graphics.Paint
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import com.cadentelite.cadence.domain.model.Track
import com.cadentelite.cadence.settings.BgMode

/** Soft flowing light ribbons, rendered once at low resolution and scaled up. */
private fun ribbons(dark: Boolean): Bitmap {
    val bitmap = Bitmap.createBitmap(270, 540, Bitmap.Config.ARGB_8888)
    val canvas = android.graphics.Canvas(bitmap)
    val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        maskFilter = BlurMaskFilter(16f, BlurMaskFilter.Blur.NORMAL)
    }
    fun ribbon(color: Int, width: Float, a: Float, b: Float, c: Float, d: Float) {
        paint.color = color
        paint.strokeWidth = width
        canvas.drawPath(android.graphics.Path().apply { moveTo(-40f, a); cubicTo(90f, b, 170f, c, 310f, d) }, paint)
    }
    val light = if (dark) 0x38C9CCEA else 0xC0FFFFFF.toInt()
    val shade = if (dark) 0x66000000 else 0x55565A78
    ribbon(shade, 60f, 20f, 190f, -40f, 110f)
    ribbon(light, 30f, 90f, 250f, 20f, 170f)
    ribbon(light, 8f, 118f, 270f, 50f, 190f)
    ribbon(shade, 44f, 330f, 240f, 470f, 300f)
    ribbon(light, 36f, 380f, 280f, 530f, 340f)
    ribbon(light, 4f, 440f, 370f, 560f, 420f)
    ribbon(shade, 70f, 560f, 420f, 600f, 470f)
    return bitmap
}

/**
 * The atmosphere behind every screen. In artwork mode it follows the track that is playing
 * and cross-fades when the track changes.
 */
@Composable
fun Backdrop(track: Track?, immersive: Boolean = false) {
    val ui = LocalUi.current
    val app = LocalApp.current
    val style = ui.s.backdrop
    val theme = ui.theme
    val top = if (immersive) Color(0xFF0A0B12) else Color(if (style.color1 != 0L) style.color1 else theme.bg1)
    val bottom = if (immersive) Color(0xFF07080D) else Color(if (style.color2 != 0L) style.color2 else theme.bg2)
    val plain = !immersive && theme.artOpacity == 0f && style.color1 == 0L && style.mode == BgMode.ARTWORK

    Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(top, bottom)))) {
        if (plain) return@Box
        if (!immersive && style.mode != BgMode.SOLID) {
            val waves = remember(ui.dark) { ribbons(ui.dark).asImageBitmap() }
            Image(waves, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop, alpha = 0.9f)
        }
        val useArt = immersive || style.mode == BgMode.ARTWORK || style.mode == BgMode.IMAGE
        if (useArt) {
            val image = style.mode == BgMode.IMAGE && style.imageUri.isNotEmpty()
            val key = if (image) style.imageUri else app.artwork.key(track)
            val bitmap by produceState<Bitmap?>(null, key, style.blur, style.saturation, style.contrast) {
                val source = if (image) app.artwork.loadUri(style.imageUri, 720) else track?.let { app.artwork.load(it, 480) }
                value = source?.let { app.artwork.atmosphere(it, style) }
            }
            val opacity = if (immersive) 0.9f else if (image) (style.opacity + 0.3f).coerceAtMost(1f) else style.opacity
            val drift = if (ui.s.motion.backgroundDrift && ui.animated) {
                rememberInfiniteTransition(label = "drift").animateFloat(
                    1f, 1f + 0.18f * ui.s.motion.intensity,
                    infiniteRepeatable(tween(ui.millis(18000)), RepeatMode.Reverse), label = "scale",
                )
            } else null
            Crossfade(bitmap, animationSpec = tween(if (ui.s.motion.artworkFade) ui.millis(900) else 0), label = "art") { art ->
                if (art != null) {
                    Image(
                        art.asImageBitmap(), null,
                        Modifier.fillMaxSize().graphicsLayer {
                            val scale = drift?.value ?: 1f
                            scaleX = scale
                            scaleY = scale
                        },
                        contentScale = ContentScale.Crop, alpha = opacity,
                    )
                }
            }
        }
        Box(
            Modifier.fillMaxSize().drawBehind {
                drawRect(Color(style.tint).copy(alpha = style.tintStrength))
                drawRect(
                    Brush.verticalGradient(
                        0f to top.copy(alpha = 0f), 0.55f to top.copy(alpha = 0.1f * style.gradient),
                        1f to bottom.copy(alpha = if (immersive) 0.95f else 0.75f * style.gradient),
                    ),
                )
                if (style.darkness > 0) drawRect(Color.Black.copy(alpha = style.darkness))
                if (style.vignette > 0) {
                    drawRect(
                        Brush.radialGradient(
                            0.55f to Color.Transparent, 1f to Color(0xFF05060C).copy(alpha = style.vignette),
                            center = Offset(size.width / 2, size.height / 2), radius = size.height * 0.72f,
                        ),
                    )
                }
            },
        )
    }
}
