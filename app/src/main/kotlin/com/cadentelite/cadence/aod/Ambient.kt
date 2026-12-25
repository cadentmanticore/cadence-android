package com.cadentelite.cadence.aod

import android.annotation.SuppressLint
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.os.BatteryManager
import android.os.Build
import android.os.Bundle
import android.service.dreams.DreamService
import android.text.TextPaint
import android.text.TextUtils
import android.view.View
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.cadentelite.cadence.CadenceApp
import com.cadentelite.cadence.settings.AmbientDesign
import com.cadentelite.cadence.widgets.Widgets
import java.text.DateFormat
import java.util.Calendar
import java.util.Date
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/** Black, sparse and redrawn rarely, so OLED panels stay mostly unlit. */
@SuppressLint("ViewConstructor")
class AmbientView(context: Context, private val preview: Boolean = false) : View(context) {
    private val container = (context.applicationContext as CadenceApp).container
    private var scope: CoroutineScope? = null
    private var art: Bitmap? = null
    private var artKey = ""
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val text = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        scope = CoroutineScope(SupervisorJob() + Dispatchers.Main).also { s ->
            s.launch {
                while (isActive) {
                    val track = Widgets.snapshot?.track ?: container.player.state.value.track
                    val key = container.artwork.key(track)
                    if (key != artKey) {
                        art = container.artwork.load(track, 480)
                        artKey = key
                    }
                    invalidate()
                    delay(if (preview || container.settings.value.ambient.showProgress) 1000 else 5000)
                }
            }
        }
    }

    override fun onDetachedFromWindow() {
        scope?.cancel()
        scope = null
        super.onDetachedFromWindow()
    }

    override fun onDraw(canvas: Canvas) {
        val style = container.settings.value.ambient
        val snapshot = Widgets.snapshot
        val track = snapshot?.track ?: container.player.state.value.track
        val w = width.toFloat()
        val h = height.toFloat()
        val unit = minOf(w, h) / 100f
        canvas.clipRect(0f, 0f, w, h) // an embedded preview must not paint over its neighbours
        canvas.drawColor(0xFF000000.toInt())
        // Move the whole composition a few pixels every minute to avoid burn-in.
        if (style.burnInShift && !preview) {
            val minute = Calendar.getInstance().get(Calendar.MINUTE)
            canvas.translate(((minute % 9) - 4) * unit * 0.8f, ((minute % 13) - 6) * unit * 0.9f)
        }
        val white = 0xFFF2F3FA.toInt()
        val dim = 0xFF8C90A6.toInt()
        val cx = w / 2
        val now = Date()
        val time = android.text.format.DateFormat.getTimeFormat(context).format(now).replace(Regex("\\s?[AaPp][Mm]"), "")

        fun line(value: String, y: Float, size: Float, color: Int = white, face: Typeface = Typeface.create("sans-serif-light", Typeface.NORMAL)) {
            text.textSize = size * unit
            text.color = color
            text.typeface = face
            canvas.drawText(TextUtils.ellipsize(value, text, w * 0.84f, TextUtils.TruncateAt.END).toString(), cx, y, text)
        }
        fun artwork(cy: Float, radius: Float, circle: Boolean) {
            val bitmap = art ?: return
            if (!style.showArtwork) return
            if (style.glow > 0) {
                paint.shader = RadialGradient(cx, cy, radius * 1.7f, ((style.glow * 110).toInt() shl 24) or 0xB0B4D8, 0, Shader.TileMode.CLAMP)
                canvas.drawCircle(cx, cy, radius * 1.7f, paint)
                paint.shader = null
            }
            canvas.save()
            val rect = RectF(cx - radius, cy - radius, cx + radius, cy + radius)
            val clip = Path().apply { if (circle) addOval(rect, Path.Direction.CW) else addRoundRect(rect, radius * 0.18f, radius * 0.18f, Path.Direction.CW) }
            canvas.clipPath(clip)
            paint.colorFilter = if (style.monochrome) ColorMatrixColorFilter(ColorMatrix().apply { setSaturation(0f) }) else null
            paint.alpha = 210
            canvas.drawBitmap(bitmap, null, rect, paint)
            paint.colorFilter = null
            paint.alpha = 255
            canvas.restore()
        }
        fun mark(cy: Float, size: Float) {
            val s = size / 53f
            val path = Path().apply {
                moveTo(58f, 27f); lineTo(69f, 38f); lineTo(52f, 55f); lineTo(59f, 62f); lineTo(59f, 52f); lineTo(81f, 52f)
                lineTo(81f, 64f); lineTo(62f, 83f); lineTo(58f, 83f); lineTo(30f, 55f); close()
            }
            canvas.save()
            canvas.translate(cx - 55.5f * s, cy - 55f * s)
            canvas.scale(s, s)
            paint.color = white
            canvas.drawPath(path, paint)
            canvas.restore()
        }
        fun trackBlock(y: Float) {
            if (style.showTrack && track != null) line(track.title, y, 5.6f)
            if (style.showArtist && track != null) line(track.artist, y + 7 * unit, 4.2f, dim)
            if (style.showProgress && track != null && snapshot != null && snapshot.durationMs > 0) {
                val position = container.player.position.takeIf { it > 0 } ?: snapshot.positionMs
                paint.color = 0xFF33364A.toInt()
                canvas.drawRect(cx - 24 * unit, y + 12 * unit, cx + 24 * unit, y + 12.6f * unit, paint)
                paint.color = white
                canvas.drawRect(cx - 24 * unit, y + 12 * unit, cx - 24 * unit + 48 * unit * (position.toFloat() / snapshot.durationMs).coerceIn(0f, 1f), y + 12.6f * unit, paint)
            }
        }
        fun footer(y: Float) {
            val parts = buildList {
                if (style.showDate) add(DateFormat.getDateInstance(DateFormat.MEDIUM).format(now))
                if (style.showBattery) add("${context.getSystemService(BatteryManager::class.java).getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)}%")
            }
            if (parts.isNotEmpty()) line(parts.joinToString("  ·  "), y, 4f, dim)
        }

        when (style.design) {
            AmbientDesign.CLOCK -> { mark(h * 0.24f, 14 * unit); line(time, h * 0.45f, 22f); footer(h * 0.45f + 9 * unit); trackBlock(h * 0.68f) }
            AmbientDesign.ARTWORK -> { line(time, h * 0.16f, 14f); artwork(h * 0.45f, 32 * unit, false); trackBlock(h * 0.73f); footer(h * 0.9f) }
            AmbientDesign.TRACK -> { line(time, h * 0.22f, 10f, dim); artwork(h * 0.4f, 13 * unit, true); trackBlock(h * 0.56f); footer(h * 0.86f) }
            AmbientDesign.MARK -> { mark(h * 0.42f, 28 * unit); line(time, h * 0.64f, 9f); trackBlock(h * 0.73f); footer(h * 0.9f) }
            AmbientDesign.MONOLITH -> {
                val bold = Typeface.create("sans-serif-thin", Typeface.NORMAL)
                line(time.substringBefore(':'), h * 0.34f, 44f, white, bold)
                line(time.substringAfter(':'), h * 0.34f + 40 * unit, 44f, dim, bold)
                trackBlock(h * 0.72f)
                footer(h * 0.9f)
            }
            AmbientDesign.ORBIT -> {
                val cy = h * 0.4f
                val r = 34 * unit
                paint.style = Paint.Style.STROKE
                paint.strokeWidth = unit * 0.5f
                paint.color = 0xFF2B2E40.toInt()
                canvas.drawCircle(cx, cy, r, paint)
                paint.color = white
                val c = Calendar.getInstance()
                canvas.drawArc(RectF(cx - r, cy - r, cx + r, cy + r), -90f, c.get(Calendar.MINUTE) * 6f, false, paint)
                paint.style = Paint.Style.FILL
                artwork(cy - 9 * unit, 12 * unit, true)
                line(time, cy + 17 * unit, 12f)
                trackBlock(h * 0.72f)
                footer(h * 0.9f)
            }
        }
    }
}

/** Shown by Android when charging or docked, once chosen under Settings > Display > Screen saver. */
class CadenceDreamService : DreamService() {
    private var receiver: BroadcastReceiver? = null

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        isInteractive = false
        isFullscreen = true
        isScreenBright = false
        val view = AmbientView(this)
        setContentView(view)
        window.attributes = window.attributes.apply { screenBrightness = (application as CadenceApp).container.settings.value.ambient.brightness.coerceIn(0.02f, 1f) }
        receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) = view.invalidate()
        }.also { registerReceiver(it, IntentFilter(Intent.ACTION_TIME_TICK)) }
    }

    override fun onDetachedFromWindow() {
        receiver?.let(::unregisterReceiver)
        receiver = null
        super.onDetachedFromWindow()
    }
}

/** Manual ambient mode: keeps the screen on, dimmed. Tap anywhere to leave. */
class AmbientActivity : ComponentActivity() {
    @Suppress("DEPRECATION")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val container = (application as CadenceApp).container
        val style = container.settings.value.ambient
        container.player.connect()
        WindowCompat.setDecorFitsSystemWindows(window, false)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        window.attributes = window.attributes.apply { screenBrightness = style.brightness.coerceIn(0.02f, 1f) }
        // Never draw over the keyguard while the app lock is on.
        if (style.overLockScreen && !container.settings.value.privacy.appLock) {
            if (Build.VERSION.SDK_INT >= 27) setShowWhenLocked(true)
        }
        setContentView(AmbientView(this).apply { setOnClickListener { finish() } })
        WindowInsetsControllerCompat(window, window.decorView).apply {
            hide(WindowInsetsCompat.Type.systemBars())
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        }
    }
}
