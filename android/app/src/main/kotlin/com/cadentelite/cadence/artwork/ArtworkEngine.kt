package com.cadentelite.cadence.artwork

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Paint
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.util.LruCache
import com.cadentelite.cadence.domain.model.Track
import com.cadentelite.cadence.settings.Backdrop
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request

/** Decodes, caches and processes artwork. Never returns null: tracks without art get generated art. */
class ArtworkEngine(context: Context, private val http: OkHttpClient) {
    private val app = context.applicationContext

    private val cache = object : LruCache<String, Bitmap>((Runtime.getRuntime().maxMemory() / 1024 / 10).toInt()) {
        override fun sizeOf(key: String, value: Bitmap) = value.byteCount / 1024
    }

    fun cached(key: String, size: Int): Bitmap? = cache.get("$key@$size")

    fun key(track: Track?): String = track?.let { it.artworkUri?.takeIf(String::isNotBlank) ?: "gen:${it.mediaId}" } ?: "gen:cadence"

    suspend fun load(track: Track?, size: Int = 480): Bitmap {
        val key = key(track)
        cached(key, size)?.let { return it }
        return withContext(Dispatchers.IO) {
            val bitmap = (track?.artworkUri?.let { decode(it, size) } ?: track?.let { embedded(it, size) })
                ?: GeneratedArt.create((track?.mediaId ?: "cadence").hashCode(), size)
            cache.put("$key@$size", bitmap)
            bitmap
        }
    }

    suspend fun loadUri(uri: String, size: Int = 720): Bitmap? = withContext(Dispatchers.IO) {
        cached(uri, size) ?: decode(uri, size)?.also { cache.put("$uri@$size", it) }
    }

    fun decodeBytes(data: ByteArray, size: Int): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(data, 0, data.size, bounds)
        if (bounds.outWidth <= 0) return null
        var sample = 1
        while (minOf(bounds.outWidth, bounds.outHeight) / (sample * 2) >= size) sample *= 2
        return BitmapFactory.decodeByteArray(data, 0, data.size, BitmapFactory.Options().apply { inSampleSize = sample })
    }

    private fun decode(uri: String, size: Int): Bitmap? = runCatching {
        val bytes = when {
            uri.startsWith("http") -> http.newCall(Request.Builder().url(uri).build()).execute().use { response ->
                if (!response.isSuccessful) null else response.body?.byteStream()?.readLimited(8 * 1024 * 1024)
            }
            uri.startsWith("/") -> java.io.File(uri).readBytes()
            else -> app.contentResolver.openInputStream(Uri.parse(uri))?.use { it.readLimited(16 * 1024 * 1024) }
        }
        bytes?.let { decodeBytes(it, size) }
    }.getOrNull()

    private fun java.io.InputStream.readLimited(limit: Int): ByteArray? {
        val out = java.io.ByteArrayOutputStream()
        val buffer = ByteArray(16 * 1024)
        while (true) {
            val read = read(buffer)
            if (read < 0) return out.toByteArray()
            out.write(buffer, 0, read)
            if (out.size() > limit) return null
        }
    }

    private fun embedded(track: Track, size: Int): Bitmap? {
        if (!track.uri.startsWith("content://")) return null
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(app, Uri.parse(track.uri))
            retriever.embeddedPicture?.let { decodeBytes(it, size) }
        } catch (_: Exception) {
            null
        } finally {
            retriever.release()
        }
    }

    /**
     * Builds the atmosphere layer. Blurring a small copy and letting the GPU upscale it
     * gives a very wide blur for almost no cost, on every supported Android version.
     */
    suspend fun atmosphere(source: Bitmap, style: Backdrop): Bitmap = withContext(Dispatchers.Default) {
        val edge = (48 + (1f - style.blur) * 432).toInt()
        val width = edge
        val height = (edge * source.height.toFloat() / source.width).toInt().coerceAtLeast(1)
        val out = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val paint = Paint(Paint.FILTER_BITMAP_FLAG)
        val matrix = ColorMatrix().apply { setSaturation(style.saturation) }
        val c = style.contrast
        val shift = 128f * (1f - c)
        matrix.postConcat(ColorMatrix(floatArrayOf(c, 0f, 0f, 0f, shift, 0f, c, 0f, 0f, shift, 0f, 0f, c, 0f, shift, 0f, 0f, 0f, 1f, 0f)))
        paint.colorFilter = ColorMatrixColorFilter(matrix)
        Canvas(out).drawBitmap(source, null, android.graphics.Rect(0, 0, width, height), paint)
        val radius = (style.blur * 9).toInt()
        if (radius > 0) repeat(3) { boxBlur(out, radius) }
        out
    }

    /** Dominant colors, most frequent first, computed from a tiny thumbnail. */
    fun palette(bitmap: Bitmap): List<Int> {
        val small = Bitmap.createScaledBitmap(bitmap.copyIfHardware(), 32, 32, true)
        val pixels = IntArray(32 * 32)
        small.getPixels(pixels, 0, 32, 0, 0, 32, 32)
        return Palettes.dominant(pixels)
    }

    private fun Bitmap.copyIfHardware() = if (config == null) copy(Bitmap.Config.ARGB_8888, false) else this

    fun clear() = cache.evictAll()

    private fun boxBlur(bitmap: Bitmap, radius: Int) {
        val w = bitmap.width
        val h = bitmap.height
        val pixels = IntArray(w * h)
        bitmap.getPixels(pixels, 0, w, 0, 0, w, h)
        val temp = IntArray(w * h)
        pass(pixels, temp, w, h, radius, horizontal = true)
        pass(temp, pixels, w, h, radius, horizontal = false)
        bitmap.setPixels(pixels, 0, w, 0, 0, w, h)
    }

    private fun pass(src: IntArray, dst: IntArray, w: Int, h: Int, r: Int, horizontal: Boolean) {
        val lines = if (horizontal) h else w
        val length = if (horizontal) w else h
        val step = if (horizontal) 1 else w
        val window = r * 2 + 1
        for (line in 0 until lines) {
            val start = if (horizontal) line * w else line
            var red = 0
            var green = 0
            var blue = 0
            for (i in -r..r) {
                val p = src[start + i.coerceIn(0, length - 1) * step]
                red += Color.red(p); green += Color.green(p); blue += Color.blue(p)
            }
            for (i in 0 until length) {
                dst[start + i * step] = Color.rgb(red / window, green / window, blue / window)
                val add = src[start + (i + r + 1).coerceAtMost(length - 1) * step]
                val drop = src[start + (i - r).coerceAtLeast(0) * step]
                red += Color.red(add) - Color.red(drop)
                green += Color.green(add) - Color.green(drop)
                blue += Color.blue(add) - Color.blue(drop)
            }
        }
    }
}
