package com.tejasnair.mediaplayer.ui.screens

import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp

/** Dragging rows of a list into a new order. The list shows [draft] while there is one. */
internal class ListDrag<T>(private val keyOf: (T) -> Any) {

    var draft by mutableStateOf<List<T>?>(null)
        private set
    var draggedKey by mutableStateOf<Any?>(null)
        private set

    /** How far the dragged row sits from its place in [draft]. */
    var offset by mutableFloatStateOf(0f)
        private set
    var rowHeight = 0

    private var original: List<T> = emptyList()

    fun start(items: List<T>, item: T) {
        original = items
        draft = items
        draggedKey = keyOf(item)
        offset = 0f
    }

    fun move(delta: Float) {
        val items = draft ?: return
        val index = items.indexOfFirst { keyOf(it) == draggedKey }
        if (index == -1) return
        val (place, remaining) = dragStep(index, offset + delta, rowHeight.toFloat(), items.lastIndex)
        if (place != index) draft = items.toMutableList().apply { add(place, removeAt(index)) }
        offset = remaining
    }

    /**
     * Lets go of the row. Returns the new order to save, or null if nothing moved. The draft stays
     * until [clear], so the row doesn't jump back while the new order is being saved.
     */
    fun end(): List<T>? {
        draggedKey = null
        offset = 0f
        if (draft?.map(keyOf) == original.map(keyOf)) draft = null
        return draft
    }

    fun clear() {
        if (draggedKey == null) draft = null
    }
}

/**
 * Scrolls while a dragged row is held near the top or bottom of the list. [onScrolled] gets how far it
 * went, to keep the row under the finger. [offset] is how far the row sits from its place in the list.
 * The edges are how much of the list is covered by something else.
 */
@Composable
internal fun AutoScroll(
    draggedKey: Any?,
    offset: () -> Float,
    listState: LazyListState,
    bottomEdge: Float,
    topEdge: Float = 0f,
    onScrolled: (Float) -> Unit
) {
    val density = LocalDensity.current
    LaunchedEffect(draggedKey) {
        if (draggedKey == null) return@LaunchedEffect
        val edge = with(density) { 72.dp.toPx() }
        val speed = with(density) { 6.dp.toPx() }
        while (true) {
            withFrameNanos { }
            val layout = listState.layoutInfo
            val item = layout.visibleItemsInfo.find { it.key == draggedKey } ?: continue
            val top = item.offset + offset()
            val step = when {
                top + item.size > layout.viewportEndOffset - bottomEdge - edge / 2 -> speed
                top < layout.viewportStartOffset + topEdge + edge -> -speed
                else -> 0f
            }
            if (step != 0f) onScrolled(listState.scrollBy(step))
        }
    }
}
