package com.tejasnair.mediaplayer.ui.screens

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/** Dragging rows of a list into a new order. The list shows [draft] while there is one. */
internal class ListDrag<T>(private val keyOf: (T) -> Any) : RowMover {

    var draft by mutableStateOf<List<T>?>(null)
        private set

    private var draggedKey: Any? = null
    private var original: List<T> = emptyList()

    fun start(items: List<T>, item: T) {
        original = items
        draft = items
        draggedKey = keyOf(item)
    }

    override fun canMove(isDown: Boolean): Boolean {
        val items = draft ?: return false
        val index = items.indexOfFirst { keyOf(it) == draggedKey }
        return if (isDown) index in 0 until items.lastIndex else index > 0
    }

    override fun moveOver(offset: Float, rowHeight: Int): Boolean {
        val items = draft ?: return false
        val index = items.indexOfFirst { keyOf(it) == draggedKey }
        if (index == -1) return false
        val (place, _) = dragStep(index, offset, rowHeight.toFloat(), items.lastIndex)
        if (place == index) return false
        draft = items.toMutableList().apply { add(place, removeAt(index)) }
        return true
    }

    /**
     * Lets go of the row. Returns the new order to save, or null if nothing moved. The draft stays
     * until [clear], so the row doesn't jump back while the new order is being saved.
     */
    fun end(): List<T>? {
        draggedKey = null
        if (draft?.map(keyOf) == original.map(keyOf)) draft = null
        return draft
    }

    fun clear() {
        if (draggedKey == null) draft = null
    }
}

/**
 * Moves a dragged row past its neighbours once it is more than halfway over them.
 * Returns the row's new place in the list, and how far it still sits from that place.
 */
internal fun dragStep(index: Int, offset: Float, rowHeight: Float, lastIndex: Int): Pair<Int, Float> {
    if (rowHeight <= 0f) return index to offset
    var place = index
    var remaining = offset
    while (remaining > rowHeight / 2 && place < lastIndex) {
        place++
        remaining -= rowHeight
    }
    while (remaining < -rowHeight / 2 && place > 0) {
        place--
        remaining += rowHeight
    }
    return place to remaining
}
