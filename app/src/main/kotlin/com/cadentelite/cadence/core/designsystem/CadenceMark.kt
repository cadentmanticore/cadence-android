package com.cadentelite.cadence.core.designsystem

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.cadentelite.cadence.data.local.datastore.LogoVariant

/** Bold Cadence monogram: a single confident C with a three-beat signal cut-in. */
@Composable
fun CadenceMark(
    modifier: Modifier = Modifier,
    size: Dp = 48.dp,
    foreground: Color = Color.White,
    background: Color = Color.Black,
    variant: LogoVariant = LogoVariant.GEOMETRIC
) {
    Box(
        modifier = modifier.size(size)
            .clip(RoundedCornerShape(size * 0.24f))
            .background(background)
    ) {
        Canvas(Modifier.size(size)) {
            val w = this.size.width
            val h = this.size.height
            val stroke = w * 0.145f
            val cPath = Path().apply {
                moveTo(w * 0.75f, h * 0.24f)
                cubicTo(w * 0.60f, h * 0.10f, w * 0.35f, h * 0.12f, w * 0.22f, h * 0.27f)
                cubicTo(w * 0.04f, h * 0.46f, w * 0.04f, h * 0.66f, w * 0.21f, h * 0.79f)
                cubicTo(w * 0.35f, h * 0.92f, w * 0.58f, h * 0.92f, w * 0.75f, h * 0.76f)
            }
            drawPath(cPath, foreground, style = Stroke(width = stroke, cap = StrokeCap.Round))
            // A compact audio signature inside the C opening. It remains legible at launcher size.
            val centerX = w * 0.62f
            val centerY = h * 0.50f
            val barWidth = w * 0.075f
            val gap = w * 0.105f
            val heights = listOf(0.22f, 0.43f, 0.30f)
            heights.forEachIndexed { index, value ->
                val x = centerX + (index - 1) * gap
                drawLine(
                    color = foreground,
                    start = androidx.compose.ui.geometry.Offset(x, centerY - h * value / 2f),
                    end = androidx.compose.ui.geometry.Offset(x, centerY + h * value / 2f),
                    strokeWidth = barWidth,
                    cap = StrokeCap.Round
                )
            }
            if (variant == LogoVariant.CELESTIAL) {
                drawCircle(foreground, radius = w * 0.025f, center = androidx.compose.ui.geometry.Offset(w * 0.84f, h * 0.22f))
            }
        }
    }
}
