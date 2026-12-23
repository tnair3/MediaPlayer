package com.tejasnair.mediaplayer.ui.components

import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.PointMode
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.tejasnair.mediaplayer.data.local.files.CoverGlow
import com.tejasnair.mediaplayer.data.local.files.GLOW_COVER_SIZE
import com.tejasnair.mediaplayer.data.local.files.GLOW_SIZE
import kotlin.math.roundToInt

/** The size to draw a glow, compared to its cover, for the blurred cover inside to match the real one. */
internal const val GLOW_SCALE = GLOW_SIZE.toFloat() / GLOW_COVER_SIZE

/** How much bigger than that the glows in a grid are, so the gaps between covers are full of colour. */
private const val GRID_SPREAD = 1.55f

/** The blurred copy of a cover, or null until it is ready. */
@Composable
internal fun rememberCoverGlow(coverPath: String?): ImageBitmap? {
    val glow by produceState(initialValue = coverPath?.let(CoverGlow::loadedGlow), coverPath) {
        value = coverPath?.let { CoverGlow.load(it) }
    }
    return glow
}

/** The blurred copies of [coverPaths], filled in from the first onwards as each is ready. */
@Composable
internal fun rememberCoverGlows(coverPaths: List<String?>): Map<String, ImageBitmap> {
    val glows = remember {
        mutableStateMapOf<String, ImageBitmap>().apply {
            coverPaths.filterNotNull().forEach { path -> CoverGlow.loadedGlow(path)?.let { put(path, it) } }
        }
    }
    LaunchedEffect(coverPaths) {
        coverPaths.filterNotNull().forEach { path ->
            if (path !in glows) CoverGlow.load(path)?.let { glows[path] = it }
        }
    }
    return glows
}

/**
 * Draws a glow behind every cover in a grid, with dots over them. This is one layer under the whole
 * grid, because a glow drawn with its own cover would spill over the covers before it.
 */
internal fun Modifier.coverGlows(
    grid: LazyGridState,
    coverPaths: List<String?>,
    glows: Map<String, ImageBitmap>,
    sidePadding: Dp,
    spacing: Dp
): Modifier = this
    // A layer of its own, so the dots can be kept to where there is glow
    .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
    .drawWithCache {
        val dotSpacing = 18.dp.toPx()
        val columns = (size.width / dotSpacing).toInt()
        val rows = (size.height / dotSpacing).toInt()
        val dots = buildList {
            for (column in 0..columns) {
                for (row in 0..rows) {
                    add(Offset((column + 0.5f) * dotSpacing, (row + 0.5f) * dotSpacing))
                }
            }
        }
        onDrawBehind {
            val layout = grid.layoutInfo
            layout.visibleItemsInfo.forEach { item ->
                // The first item is the space for the header
                val glow = glows[coverPaths.getOrNull(item.index - 1)] ?: return@forEach
                val cover = item.size.width.toFloat()
                val centreX = sidePadding.toPx() + item.column * (cover + spacing.toPx()) + cover / 2
                val centreY = item.offset.y - layout.viewportStartOffset + cover / 2

                // Fades as the cover leaves the screen, as a glow goes when its cover does
                val onScreen = minOf(centreY + cover / 2, size.height - centreY + cover / 2) / (cover / 2)
                val side = cover * GLOW_SCALE * GRID_SPREAD
                drawImage(
                    image = glow,
                    dstOffset = IntOffset((centreX - side / 2).roundToInt(), (centreY - side / 2).roundToInt()),
                    dstSize = IntSize(side.roundToInt(), side.roundToInt()),
                    alpha = 0.85f * onScreen.coerceIn(0f, 1f)
                )
            }
            drawPoints(
                points = dots,
                pointMode = PointMode.Points,
                color = Color.White.copy(alpha = 0.22f),
                strokeWidth = 2.dp.toPx(),
                cap = StrokeCap.Round,
                blendMode = BlendMode.SrcAtop // Only where there is glow
            )
        }
    }
