package com.tejasnair.mediaplayer.ui.theme

import android.graphics.BitmapFactory
import android.util.Log
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.palette.graphics.Palette
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.util.concurrent.ConcurrentHashMap

/** Reads one representative colour from each cover, once, and remembers it. */
private object ArtworkColors {

    private const val SAMPLE_SIZE_PX = 128

    private val seeds = ConcurrentHashMap<String, Int>()

    // The last colour read for each path, so a cover seen before can be used straight away
    private val latest = ConcurrentHashMap<String, Int>()

    fun lastKnownSeed(artPath: String?): Int = artPath?.let { latest[it] } ?: DEFAULT_SEED

    suspend fun seedFor(artPath: String): Int = withContext(Dispatchers.IO) {
        val key = "$artPath@${File(artPath).lastModified()}"
        val seed = seeds[key] ?: readSeed(artPath).also { seeds[key] = it }
        latest[artPath] = seed
        seed
    }

    private fun readSeed(artPath: String): Int = try {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(artPath, bounds)

        var sample = 1
        while (minOf(bounds.outWidth, bounds.outHeight) / (sample * 2) >= SAMPLE_SIZE_PX) sample *= 2

        val bitmap = BitmapFactory.decodeFile(
            artPath,
            BitmapFactory.Options().apply { inSampleSize = sample }
        )
        if (bitmap == null) {
            DEFAULT_SEED
        } else {
            val palette = Palette.from(bitmap).clearFilters().maximumColorCount(24).generate()
            bitmap.recycle()
            chooseSeed(palette.swatches.map { ArtSwatch(it.rgb, it.population) })
        }
    } catch (e: Exception) {
        Log.w("ArtworkColors", "Could not read artwork colour", e)
        DEFAULT_SEED
    }
}

/** The seed colour for a cover. Songs without artwork use the default pink. */
@Composable
internal fun rememberArtworkSeed(artPath: String?): Int {
    val seed by produceState(initialValue = ArtworkColors.lastKnownSeed(artPath), artPath) {
        value = if (artPath.isNullOrBlank()) DEFAULT_SEED else ArtworkColors.seedFor(artPath)
    }
    return seed
}
