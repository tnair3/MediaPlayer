package com.tejasnair.mediaplayer.ui.screens

import androidx.compose.foundation.lazy.LazyListItemInfo
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.MotionDurationScale
import kotlin.math.abs
import kotlin.math.exp

/** How quickly rows reach their places, for each second. The same pace as animateItem. */
private const val PULL = 20f

/** Close enough to a row's place to stop, in pixels and in pixels a second. */
private const val STILL = 0.5f
private const val SLOW = 10f

/**
 * Slides rows from where they were to where a change of order puts them. Unlike animateItem, it says
 * how far each row still has to go, so that something drawn behind the rows can move with them.
 *
 * Each row has its own spring, which keeps its speed when the order changes again on the way. A row
 * that a change doesn't affect carries on as it was.
 */
internal class RowGlide(private val rows: () -> List<LazyListItemInfo>) {

    private class Spring(var offset: Float, var speed: Float)

    private val springs = HashMap<Any, Spring>()
    private var rowsBefore: List<LazyListItemInfo>? = null
    private var draggedKey: Any? = null

    var isMoving by mutableStateOf(false)
        private set
    // Goes up whenever rows have to be drawn again
    private var drawing by mutableIntStateOf(0)

    /** Call this just before the order changes. The [dragged] row is left out, as it follows the finger. */
    fun beforeChange(dragged: Any? = null) {
        draggedKey = dragged
        // Two changes before the list is next laid out are one move
        if (rowsBefore == null) rowsBefore = rows()
        isMoving = true
        drawing++
    }

    /** How far to draw a row from where the list has put it. */
    fun offsetOf(key: Any): Float {
        drawing // Read, so the row is drawn again with each step
        takeNewPlaces()
        return springs[key]?.offset ?: 0f
    }

    /** Lets go of a row that something else is about to move. Returns how far it was from its place. */
    fun release(key: Any): Float = offsetOf(key).also { springs.remove(key) }

    /** Moves every row closer to its place. */
    fun step(millis: Float) {
        val seconds = millis / 1_000
        val fade = exp(-PULL * seconds)
        springs.values.removeAll { spring ->
            val pull = spring.speed + PULL * spring.offset
            spring.offset = (spring.offset + pull * seconds) * fade
            spring.speed = (spring.speed - PULL * pull * seconds) * fade
            abs(spring.offset) < STILL && abs(spring.speed) < SLOW
        }
        if (springs.isEmpty() && rowsBefore == null) isMoving = false
        drawing++
    }

    fun finish() {
        springs.clear()
        rowsBefore = null
        isMoving = false
        drawing++
    }

    /** The first time the list is laid out in its new order, starts each row from its old place. */
    private fun takeNewPlaces() {
        val before = rowsBefore ?: return
        val shown = rows()
        if (shown === before) return
        rowsBefore = null

        val topsBefore = before.associate { it.key to it.offset }
        draggedKey?.let(springs::remove)
        // Rows that come onto the screen move along with the row above them
        var above: Spring? = null
        shown.forEach { row ->
            if (row.key == draggedKey) return@forEach
            val topBefore = topsBefore[row.key]
            if (topBefore == null) {
                above?.let { springs[row.key] = Spring(it.offset, it.speed) }
                return@forEach
            }
            val distance = topBefore - row.offset
            if (distance != 0) springs.getOrPut(row.key) { Spring(0f, 0f) }.offset += distance
            above = springs[row.key]
        }
    }
}

@Composable
internal fun rememberRowGlide(listState: LazyListState): RowGlide {
    val glide = remember(listState) { RowGlide { listState.layoutInfo.visibleItemsInfo } }
    LaunchedEffect(glide, glide.isMoving) {
        if (!glide.isMoving) return@LaunchedEffect
        // Follows the phone's animation speed, which is 0 when animations are off
        val scale = coroutineContext[MotionDurationScale]?.scaleFactor ?: 1f
        var last = withFrameNanos { it }
        while (glide.isMoving) {
            withFrameNanos { now ->
                val millis = ((now - last) / 1_000_000f).coerceAtMost(32f)
                last = now
                if (scale == 0f) glide.finish() else glide.step(millis / scale)
            }
        }
    }
    return glide
}
