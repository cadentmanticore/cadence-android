package com.cadentelite.cadence.artwork

import android.graphics.Bitmap
import android.graphics.BlurMaskFilter
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.Shader
import kotlin.random.Random

/** Original monochrome artwork for tracks that have none: eclipse, bloom or ridge, seeded by the track. */
object GeneratedArt {
    fun create(seed: Int, size: Int): Bitmap {
        val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val random = Random(seed)
        val s = size.toFloat()
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        canvas.drawColor(0xFF07080E.toInt())
        paint.shader = RadialGradient(
            s * (0.3f + random.nextFloat() * 0.4f), s * 0.35f, s * 0.75f,
            intArrayOf(0xFF9498B8.toInt(), 0xFF2C2F45.toInt(), 0x0007080E), floatArrayOf(0f, 0.45f, 1f), Shader.TileMode.CLAMP,
        )
        canvas.drawRect(0f, 0f, s, s, paint)
        smoke(canvas, random, s)
        paint.shader = null
        when (Math.floorMod(seed, 3)) {
            0 -> eclipse(canvas, random, s)
            1 -> bloom(canvas, random, s)
            else -> ridge(canvas, random, s)
        }
        return bitmap
    }

    private fun smoke(canvas: Canvas, random: Random, s: Float) {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            maskFilter = BlurMaskFilter(s * 0.045f, BlurMaskFilter.Blur.NORMAL)
        }
        repeat(5) {
            val path = Path()
            val y = s * random.nextFloat()
            path.moveTo(-s * 0.1f, y)
            path.cubicTo(s * 0.3f, y - s * random.nextFloat() * 0.5f, s * 0.6f, y + s * random.nextFloat() * 0.5f, s * 1.1f, y - s * 0.2f)
            paint.color = 0xFFDDE0F5.toInt()
            paint.alpha = 25 + random.nextInt(45)
            paint.strokeWidth = s * (0.02f + random.nextFloat() * 0.06f)
            canvas.drawPath(path, paint)
        }
    }

    private fun eclipse(canvas: Canvas, random: Random, s: Float) {
        val cx = s * 0.5f
        val cy = s * 0.46f
        val r = s * (0.22f + random.nextFloat() * 0.07f)
        val glow = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFFEDEFFF.toInt()
            maskFilter = BlurMaskFilter(s * 0.05f, BlurMaskFilter.Blur.NORMAL)
        }
        val dx = r * (random.nextFloat() - 0.5f) * 0.5f
        canvas.drawCircle(cx + dx, cy + r * 0.07f, r * 1.02f, glow)
        canvas.drawCircle(cx, cy - r * 0.06f, r, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF04050A.toInt() })
    }

    private fun bloom(canvas: Canvas, random: Random, s: Float) {
        val cx = s * 0.5f
        val cy = s * 0.62f
        val petal = Paint(Paint.ANTI_ALIAS_FLAG)
        val edge = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = s * 0.004f; color = 0x99E8EAFF.toInt() }
        for (ring in 0..2) {
            val count = 7 - ring
            val length = s * (0.36f - ring * 0.07f) * (0.9f + random.nextFloat() * 0.2f)
            for (i in 0 until count) {
                val angle = -90f + (i - (count - 1) / 2f) * (210f / count)
                canvas.save()
                canvas.rotate(angle + 90f, cx, cy)
                val path = Path().apply {
                    moveTo(cx, cy)
                    cubicTo(cx - length * 0.38f, cy - length * 0.35f, cx - length * 0.2f, cy - length * 0.8f, cx, cy - length)
                    cubicTo(cx + length * 0.2f, cy - length * 0.8f, cx + length * 0.38f, cy - length * 0.35f, cx, cy)
                }
                petal.shader = LinearGradient(cx, cy - length, cx, cy, 0xFF6E728F.toInt(), 0xFF05060C.toInt(), Shader.TileMode.CLAMP)
                canvas.drawPath(path, petal)
                canvas.drawPath(path, edge)
                canvas.restore()
            }
        }
    }

    private fun ridge(canvas: Canvas, random: Random, s: Float) {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        for (layer in 0..2) {
            val base = s * (0.62f + layer * 0.11f)
            val path = Path()
            path.moveTo(0f, s)
            path.lineTo(0f, base)
            var x = 0f
            var peak = true
            while (x < s) {
                x += s * (0.1f + random.nextFloat() * 0.14f)
                path.lineTo(x, base - if (peak) s * random.nextFloat() * (0.34f - layer * 0.09f) else -s * 0.02f)
                peak = !peak
            }
            path.lineTo(s, s)
            path.close()
            paint.shader = LinearGradient(0f, base - s * 0.3f, 0f, s, intArrayOf(0xFF8B8FAE.toInt(), 0xFF171927.toInt(), 0xFF05060A.toInt()), floatArrayOf(0f, 0.35f, 1f), Shader.TileMode.CLAMP)
            paint.alpha = 170 + layer * 40
            canvas.drawPath(path, paint)
        }
    }
}
