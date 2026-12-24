package com.tejasnair.mediaplayer.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Dp
import kotlin.math.roundToInt

// For a page that changes in place, such as a vinyl's when it is edited. Everything follows one
// progress from 0 to 1, read as late as possible so each frame only has to move things.

internal fun between(from: Float, to: Float, progress: Float): Float = from + (to - from) * progress

private fun between(from: Int, to: Int, progress: Float): Int =
    between(from.toFloat(), to.toFloat(), progress).roundToInt()

/** Fades out over the first half of the change. */
internal fun Modifier.leaving(progress: () -> Float): Modifier =
    graphicsLayer { alpha = (1f - progress() * 2).coerceIn(0f, 1f) }

/** Fades in over the second half of the change. */
internal fun Modifier.arriving(progress: () -> Float): Modifier =
    graphicsLayer { alpha = (progress() * 2 - 1f).coerceIn(0f, 1f) }

/** Grows from [from] to its full height. */
internal fun Modifier.growHeight(from: Dp, progress: () -> Float): Modifier = clipToBounds().layout { child, limits ->
    val placeable = child.measure(limits)
    layout(placeable.width, between(from.roundToPx(), placeable.height, progress())) { placeable.place(0, 0) }
}

/** Grows from nothing to its full width. */
internal fun Modifier.growWidth(progress: () -> Float): Modifier = clipToBounds().layout { child, limits ->
    val placeable = child.measure(limits)
    layout(between(0, placeable.width, progress()), placeable.height) { placeable.place(0, 0) }
}

/** Fades from one thing to another in the same place, while its height moves from one's to the other's. */
@Composable
internal fun Morph(progress: () -> Float, from: (@Composable () -> Unit)?, to: (@Composable () -> Unit)?) {
    val nothing: @Composable () -> Unit = {}
    Layout(contents = listOf(from ?: nothing, to ?: nothing), modifier = Modifier.clipToBounds()) { (first, second), limits ->
        val old = first.map { it.measure(limits) }
        val new = second.map { it.measure(limits) }
        val oldHeight = old.maxOfOrNull { it.height }
        val newHeight = new.maxOfOrNull { it.height }
        val height = when {
            oldHeight == null -> newHeight ?: 0
            newHeight == null -> oldHeight
            else -> between(oldHeight, newHeight, progress())
        }
        layout(limits.maxWidth, height) {
            old.forEach { it.place(0, 0) }
            new.forEach { it.place(0, 0) }
        }
    }
}
