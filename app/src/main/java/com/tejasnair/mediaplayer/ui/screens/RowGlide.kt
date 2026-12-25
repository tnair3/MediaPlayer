package com.tejasnair.mediaplayer.ui.screens

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.spring
import androidx.compose.foundation.lazy.LazyListItemInfo
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue

/**
 * Slides rows from where they were to where a change of order puts them. Unlike animateItem, it says
 * how far each row still has to go, so that something drawn behind the rows can move with them.
 */
internal class RowGlide(private val rows: () -> List<LazyListItemInfo>) {

    /** Goes up with each change, to start [settle] again. */
    var changes by mutableIntStateOf(0)
        private set
    private var remaining by mutableFloatStateOf(0f)

    private var rowsBefore: List<LazyListItemInfo>? = null
    private var topsBefore = emptyMap<Any, Float>()
    private var distances = emptyMap<Any, Float>()

    /** Call this just before the order changes. */
    fun beforeChange() {
        val shown = rows()
        // Two changes before the list is next laid out are one move
        if (rowsBefore === shown) return
        topsBefore = shown.associate { it.key to it.offset + offsetOf(it.key) }
        rowsBefore = shown
        distances = emptyMap()
        remaining = 1f
        changes++
    }

    suspend fun settle() {
        if (remaining == 0f) return
        // The same as animateItem, which the songs use
        animate(
            initialValue = 1f,
            targetValue = 0f,
            animationSpec = spring(stiffness = Spring.StiffnessMediumLow, visibilityThreshold = 0.001f)
        ) { value, _ -> remaining = value }
        remaining = 0f
    }

    /** How far to draw a row from where the list has put it. */
    fun offsetOf(key: Any): Float {
        if (remaining == 0f) return 0f
        val shown = rows()
        if (rowsBefore != null && rowsBefore !== shown) {
            // The first time the list is laid out in its new order
            distances = shown.associate { it.key to (topsBefore[it.key]?.minus(it.offset) ?: 0f) }
            rowsBefore = null
        }
        return (distances[key] ?: 0f) * remaining
    }
}

@Composable
internal fun rememberRowGlide(listState: LazyListState): RowGlide {
    val glide = remember(listState) { RowGlide { listState.layoutInfo.visibleItemsInfo } }
    LaunchedEffect(glide, glide.changes) { glide.settle() }
    return glide
}
