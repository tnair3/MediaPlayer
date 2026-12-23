package com.tejasnair.mediaplayer.data.local.files

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Log
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.graphics.scale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/** The width of a glow in pixels, including the clear space around it that the blur spreads into. */
internal const val GLOW_SIZE = 64

/** The width of the cover inside its glow, before blurring. */
internal const val GLOW_COVER_SIZE = 28

private const val BLUR_RADIUS = 5
private const val BLUR_PASSES = 3
private const val SATURATION = 1.3f
private const val MAX_LOADED = 150

/**
 * Small blurred copies of covers, kept next to the originals. Blurring once and saving it is cheaper
 * than blurring while scrolling, and works below Android 12, which has no live blur.
 */
object CoverGlow {

    fun fileFor(coverPath: String): File {
        val cover = File(coverPath)
        return File(cover.parentFile, "${cover.nameWithoutExtension}_glow.png")
    }

    /** Makes the glow if there isn't one yet. Returns null when the cover can't be read. */
    @Synchronized
    fun create(coverPath: String): File? {
        val file = fileFor(coverPath)
        if (file.exists()) return file

        // Written under another name first, so a half-finished glow is never used
        val unfinished = File(file.path + ".tmp")
        return try {
            val glow = Bitmap.createBitmap(
                glowPixels(readCover(coverPath) ?: return null),
                GLOW_SIZE, GLOW_SIZE, Bitmap.Config.ARGB_8888
            )
            unfinished.outputStream().use { glow.compress(Bitmap.CompressFormat.PNG, 100, it) }
            file.takeIf { unfinished.renameTo(it) }
        } catch (e: Exception) {
            Log.w("CoverGlow", "Could not make a glow for $coverPath", e)
            unfinished.delete()
            null
        }
    }

    // The glows used most recently. Each is about 16 KB
    private val loaded = object : LinkedHashMap<String, ImageBitmap>(16, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, ImageBitmap>?) = size > MAX_LOADED
    }

    /** A glow that has been used recently, without waiting for it to load. */
    fun loadedGlow(coverPath: String): ImageBitmap? = synchronized(loaded) { loaded[coverPath] }

    suspend fun load(coverPath: String): ImageBitmap? = loadedGlow(coverPath) ?: withContext(Dispatchers.IO) {
        create(coverPath)?.let { BitmapFactory.decodeFile(it.path) }?.asImageBitmap()
            ?.also { glow -> synchronized(loaded) { loaded[coverPath] = glow } }
    }

    /** Deletes a cover together with its glow. */
    fun deleteCover(coverPath: String) {
        synchronized(loaded) { loaded.remove(coverPath) }
        fileFor(coverPath).delete()
        File(coverPath).delete()
    }

    /** The middle square of the cover, shrunk to [GLOW_COVER_SIZE]. */
    private fun readCover(coverPath: String): IntArray? {
        val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(coverPath, options)

        var sample = 1
        while (minOf(options.outWidth, options.outHeight) / (sample * 2) >= GLOW_COVER_SIZE) sample *= 2
        val cover = BitmapFactory.decodeFile(
            coverPath,
            BitmapFactory.Options().apply { inSampleSize = sample }
        ) ?: return null

        val side = minOf(cover.width, cover.height)
        val small = Bitmap
            .createBitmap(cover, (cover.width - side) / 2, (cover.height - side) / 2, side, side)
            .scale(GLOW_COVER_SIZE, GLOW_COVER_SIZE)
        return IntArray(GLOW_COVER_SIZE * GLOW_COVER_SIZE).also {
            small.getPixels(it, 0, GLOW_COVER_SIZE, 0, 0, GLOW_COVER_SIZE, GLOW_COVER_SIZE)
        }
    }
}

/** Blurs a small cover out into the clear space around it. Both arrays are ARGB, row by row. */
internal fun glowPixels(cover: IntArray): IntArray {
    val margin = (GLOW_SIZE - GLOW_COVER_SIZE) / 2
    // Opacity, red, green and blue. The colours are blurred along with the opacity and divided by it
    // afterwards, otherwise the clear space would darken the edges
    val channels = Array(4) { FloatArray(GLOW_SIZE * GLOW_SIZE) }

    cover.forEachIndexed { index, pixel ->
        val target = (index / GLOW_COVER_SIZE + margin) * GLOW_SIZE + index % GLOW_COVER_SIZE + margin
        val rgb = FloatArray(3) { ((pixel shr (16 - it * 8)) and 0xFF).toFloat() }
        val grey = rgb[0] * 0.299f + rgb[1] * 0.587f + rgb[2] * 0.114f
        channels[0][target] = 1f
        for (i in 0..2) {
            channels[i + 1][target] = (grey + (rgb[i] - grey) * SATURATION).coerceIn(0f, 255f)
        }
    }

    val (opacity, red, green, blue) = channels.map { channel ->
        (1..BLUR_PASSES).fold(channel) { pixels, _ ->
            boxBlur(boxBlur(pixels, step = 1), step = GLOW_SIZE)
        }
    }

    return IntArray(GLOW_SIZE * GLOW_SIZE) { i ->
        val alpha = opacity[i]
        if (alpha < 0.002f) return@IntArray 0
        fun level(value: Float) = (value / alpha + 0.5f).toInt().coerceIn(0, 255)
        val a = (alpha * 255 + 0.5f).toInt().coerceIn(0, 255)
        (a shl 24) or (level(red[i]) shl 16) or (level(green[i]) shl 8) or level(blue[i])
    }
}

/** Averages each pixel with its neighbours: along rows with a [step] of 1, or columns with [GLOW_SIZE]. */
private fun boxBlur(pixels: FloatArray, step: Int): FloatArray = FloatArray(pixels.size) { i ->
    val position = if (step == 1) i % GLOW_SIZE else i / GLOW_SIZE
    var sum = 0f
    for (offset in -BLUR_RADIUS..BLUR_RADIUS) {
        if (position + offset in 0 until GLOW_SIZE) sum += pixels[i + offset * step]
    }
    sum / (BLUR_RADIUS * 2 + 1)
}
