package com.tejasnair.mediaplayer.ui.screens

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.spring
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex

/** Changes the order of a list while one of its rows is dragged. */
internal interface RowMover {
    /** Whether the dragged row has anywhere left to go. */
    fun canMove(isDown: Boolean): Boolean

    /** Moves the row if being [offset] from its place takes it over others. Returns whether it did. */
    fun moveOver(offset: Float, rowHeight: Int): Boolean
}

internal data class RowPlace(val top: Int, val height: Int)

/** Where a list has put its rows, as it was last laid out. */
internal interface ListPlaces {
    val top: Float
    val bottom: Float
    fun find(key: Any): RowPlace?
    fun scroll(distance: Float)

    /** Keeps the list where it is through a change of order. */
    fun holdStill()
}

/**
 * Keeps a dragged row under the finger. It only remembers where the finger is, and works out the rest
 * from where the list has put the row. So nothing the list does can leave the two out of step.
 */
internal class RowDrag(private val list: ListPlaces, private val scale: Float = 1f) {

    /** The row being dragged. */
    var key by mutableStateOf<Any?>(null)
        private set

    /** A row that was let go, and is still sliding into its place. */
    var settlingKey by mutableStateOf<Any?>(null)
        private set
    private var settlingOffset by mutableFloatStateOf(0f)

    // Where the finger is holding the top of the row
    private var top by mutableFloatStateOf(0f)

    /** [offset] is how far the row is drawn from its place, if something else was moving it. */
    fun start(key: Any, offset: Float = 0f) {
        val place = list.find(key) ?: return
        top = place.top + offsetOf(key) + offset
        settlingKey = null
        this.key = key
    }

    /** [distance] is measured by the row itself, which is drawn a little larger while dragged. */
    fun move(distance: Float) {
        top += distance * scale
    }

    fun end() {
        val dropped = key ?: return
        settlingOffset = offsetOf(dropped)
        settlingKey = dropped
        key = null
    }

    suspend fun settle() {
        if (settlingKey == null) return
        animate(settlingOffset, 0f, animationSpec = spring(stiffness = Spring.StiffnessMediumLow)) { offset, _ ->
            settlingOffset = offset
        }
        settlingKey = null
    }

    /** Whether a row is off its place, and so has to be drawn above the others. */
    fun isRaised(key: Any): Boolean = key == this.key || key == settlingKey

    /** How far to draw a row from where the list has put it. */
    fun offsetOf(key: Any): Float = when (key) {
        this.key -> list.find(key)?.let { top - it.top } ?: 0f
        settlingKey -> settlingOffset
        else -> 0f
    }

    fun scaleOf(key: Any): Float = if (key == this.key) scale else 1f

    /**
     * Scrolls if the row is held near the top or bottom, then lets [mover] change the order. This runs
     * once a frame, before the list is laid out, so it never goes by an order that isn't showing yet.
     */
    fun onFrame(scrollStep: Float, edge: Float, mover: RowMover) {
        val key = key ?: return
        val place = list.find(key) ?: return
        val isAtTop = top < list.top + edge && (mover.canMove(isDown = false) || place.top < list.top)
        val isAtBottom = top + place.height > list.bottom - edge / 2 &&
                (mover.canMove(isDown = true) || place.top + place.height > list.bottom)
        if (isAtTop) list.scroll(-scrollStep) else if (isAtBottom) list.scroll(scrollStep)

        // The row's place stays on the screen, even when the finger goes past the end of the list
        val scrolled = list.find(key) ?: return
        val lowest = (list.bottom - scrolled.height).coerceAtLeast(list.top)
        val target = top.coerceIn(list.top, lowest)
        if (mover.moveOver(target - scrolled.top, scrolled.height)) list.holdStill()
    }
}

private class LazyListPlaces(private val state: LazyListState) : ListPlaces {
    // How much of the list something else covers
    var topEdge = 0f
    var bottomEdge = 0f

    override val top get() = state.layoutInfo.viewportStartOffset + topEdge
    override val bottom get() = state.layoutInfo.viewportEndOffset - bottomEdge

    override fun find(key: Any): RowPlace? =
        state.layoutInfo.visibleItemsInfo.find { it.key == key }?.let { RowPlace(it.offset, it.size) }

    override fun scroll(distance: Float) {
        state.dispatchRawDelta(distance)
    }

    // A list follows its top row by default, which makes it jump when that row is one that moved
    override fun holdStill() =
        state.requestScrollToItem(state.firstVisibleItemIndex, state.firstVisibleItemScrollOffset)
}

/** The edges are how much of the list is covered by something else. */
@Composable
internal fun rememberRowDrag(
    listState: LazyListState,
    mover: RowMover,
    scale: Float = 1f,
    topEdge: Float = 0f,
    bottomEdge: Float = 0f
): RowDrag {
    val places = remember(listState) { LazyListPlaces(listState) }
    places.topEdge = topEdge
    places.bottomEdge = bottomEdge
    val drag = remember(places) { RowDrag(places, scale) }

    val latestMover by rememberUpdatedState(mover)
    val density = LocalDensity.current
    LaunchedEffect(drag, drag.key) {
        if (drag.key == null) return@LaunchedEffect
        val edge = with(density) { 72.dp.toPx() }
        val speed = with(density) { 360.dp.toPx() } / 1_000 // For each millisecond
        var last = withFrameNanos { it }
        while (true) {
            // The work is inside the callback, as only that runs before the list is laid out
            withFrameNanos { now ->
                val millis = ((now - last) / 1_000_000f).coerceAtMost(32f)
                last = now
                drag.onFrame(speed * millis, edge, latestMover)
            }
        }
    }
    LaunchedEffect(drag, drag.settlingKey) { drag.settle() }
    return drag
}

/** Draws a dragged row under the finger, above the others. */
internal fun Modifier.draggedBy(drag: RowDrag, key: Any): Modifier = this
    .zIndex(if (drag.isRaised(key)) 1f else 0f)
    .graphicsLayer {
        translationY = drag.offsetOf(key)
        scaleX = drag.scaleOf(key)
        scaleY = scaleX
    }
