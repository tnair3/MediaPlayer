package com.tejasnair.mediaplayer.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsTopHeight
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.pager.PagerState
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import kotlin.math.abs
import kotlin.math.roundToInt

// A header shared by several tabs that scrolls away with whichever one is showing. It sits on top of
// the tabs, and each tab's list starts with an empty item of the same height to make room for it.

/** How far a list has moved its header up, from 0 to all of [headerHeight]. */
internal fun LazyListState.headerScroll(headerHeight: Int): Int =
    headerScroll(firstVisibleItemIndex, firstVisibleItemScrollOffset, headerHeight)

internal fun LazyGridState.headerScroll(headerHeight: Int): Int =
    headerScroll(firstVisibleItemIndex, firstVisibleItemScrollOffset, headerHeight)

internal fun headerScroll(firstItem: Int, firstItemScroll: Int, headerHeight: Int): Int =
    if (firstItem > 0) headerHeight else firstItemScroll.coerceIn(0, headerHeight)

/** The current page's header scroll, easing towards the next page's while swiping between them. */
internal fun PagerState.headerScroll(scrollOf: (page: Int) -> Int): Int =
    blendScroll(currentPage, currentPageOffsetFraction, pageCount, scrollOf)

internal fun blendScroll(page: Int, fraction: Float, pageCount: Int, scrollOf: (page: Int) -> Int): Int {
    val next = (if (fraction < 0f) page - 1 else page + 1).coerceIn(0, pageCount - 1)
    val from = scrollOf(page)
    return (from + (scrollOf(next) - from) * abs(fraction)).roundToInt()
}

/** Keeps the clock and icons readable once the page has scrolled up behind them. */
@Composable
internal fun StatusBarFade(amount: () -> Float) {
    val background = MaterialTheme.colorScheme.background
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .windowInsetsTopHeight(WindowInsets.statusBars)
            .graphicsLayer { alpha = amount() }
            .background(Brush.verticalGradient(listOf(background.copy(alpha = 0.85f), Color.Transparent)))
    )
}
