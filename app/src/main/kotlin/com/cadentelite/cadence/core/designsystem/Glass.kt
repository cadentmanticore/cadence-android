package com.cadentelite.cadence.core.designsystem

import androidx.compose.foundation.background
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.unit.dp
import com.cadentelite.cadence.data.local.datastore.GlassIntensity
import com.cadentelite.cadence.data.local.datastore.GlassSettings

private fun glassStrength(intensity: GlassIntensity): Float = when (intensity) {
    GlassIntensity.OFF -> 0f
    GlassIntensity.SUBTLE -> 0.42f
    GlassIntensity.BALANCED -> 0.70f
    GlassIntensity.EXPRESSIVE -> 0.94f
}

@Composable
fun glassSurface(
    settings: GlassSettings,
    dark: Boolean,
    shape: RoundedCornerShape = RoundedCornerShape(CadenceRadii.Xl),
    intensity: GlassIntensity = settings.intensity
): Modifier {
    val surface = MaterialTheme.colorScheme.surface
    if (!settings.enabled || intensity == GlassIntensity.OFF) return Modifier.background(surface, shape)
    val strength = glassStrength(intensity)
    val fill = if (dark) Brush.verticalGradient(listOf(
        Color(0xFF737987).copy(alpha = 0.18f * strength),
        Color(0xFF2A2E37).copy(alpha = 0.50f * strength),
        Color(0xFF111318).copy(alpha = 0.78f * strength)
    )) else Brush.verticalGradient(listOf(
        Color.White.copy(alpha = 0.88f * strength),
        Color(0xFFF7F8FB).copy(alpha = 0.72f * strength),
        Color(0xFFDDE1E9).copy(alpha = 0.62f * strength)
    ))
    val sheen = Brush.linearGradient(
        colors = listOf(Color.White.copy(alpha = (if (dark) 0.24f else 0.88f) * strength),
            Color.White.copy(alpha = 0.20f * strength), Color.Transparent),
        start = Offset.Zero, end = Offset(0f, 160f)
    )
    val rim = Color.White.copy(alpha = (if (dark) 0.34f else 0.88f) * strength)
    val inner = (if (dark) Color.White else Color(0xFF8C929D)).copy(alpha = 0.16f * strength)
    return Modifier.drawWithCache {
        val outline: Outline = shape.createOutline(size, layoutDirection, this)
        val stroke = 0.9.dp.toPx()
        onDrawBehind {
            drawOutline(outline, fill)
            drawOutline(outline, sheen)
            drawOutline(outline, rim, style = Stroke(width = stroke))
            drawOutline(outline, inner, style = Stroke(width = 0.45.dp.toPx()))
        }
    }
}

@Composable
fun glassChromeSurface(
    settings: GlassSettings,
    dark: Boolean,
    shape: Shape,
    intensity: GlassIntensity = settings.intensity
): Modifier {
    val surface = MaterialTheme.colorScheme.surface
    if (!settings.enabled || intensity == GlassIntensity.OFF) return Modifier.background(surface, shape)
    val strength = glassStrength(intensity)
    val fill = if (dark) Brush.verticalGradient(listOf(
        Color(0xFF747B88).copy(alpha = 0.33f * strength),
        Color(0xFF30343D).copy(alpha = 0.60f * strength),
        Color(0xFF090A0D).copy(alpha = 0.84f * strength)
    )) else Brush.verticalGradient(listOf(
        Color.White.copy(alpha = 0.92f * strength),
        Color(0xFFF3F5F8).copy(alpha = 0.82f * strength),
        Color(0xFFD7DCE5).copy(alpha = 0.74f * strength)
    ))
    val rim = Color.White.copy(alpha = (if (dark) 0.42f else 0.98f) * strength)
    val inner = (if (dark) Color.White else Color(0xFF858C98)).copy(alpha = 0.20f * strength)
    return Modifier.drawWithCache {
        val outline = shape.createOutline(size, layoutDirection, this)
        val sheen = Brush.linearGradient(
            colors = listOf(Color.White.copy(alpha = (if (dark) 0.30f else 0.92f) * strength),
                Color.White.copy(alpha = 0.18f * strength), Color.Transparent),
            start = Offset.Zero, end = Offset(size.width, size.height * 0.70f)
        )
        onDrawBehind {
            drawOutline(outline, fill)
            drawOutline(outline, sheen)
            drawOutline(outline, rim, style = Stroke(width = 1.dp.toPx()))
            drawOutline(outline, inner, style = Stroke(width = 0.45.dp.toPx()))
        }
    }
}
