package com.tejasnair.mediaplayer

import com.tejasnair.mediaplayer.ui.components.blendScroll
import com.tejasnair.mediaplayer.ui.components.headerScroll
import org.junit.Assert.assertEquals
import org.junit.Test

class ScrollingHeaderTest {

    private val height = 600

    @Test
    fun header_movesWithTheListUntilItIsOffTheScreen() {
        assertEquals(0, headerScroll(firstItem = 0, firstItemScroll = 0, headerHeight = height))
        assertEquals(250, headerScroll(firstItem = 0, firstItemScroll = 250, headerHeight = height))
        assertEquals(height, headerScroll(firstItem = 1, firstItemScroll = 5, headerHeight = height))
    }

    @Test
    fun header_easesBetweenTabsWhileSwiping() {
        // The first tab is scrolled down and the second is at the top
        val scrolls = listOf(height, 0)
        assertEquals(600, blendScroll(page = 0, fraction = 0f, pageCount = 2) { scrolls[it] })
        assertEquals(300, blendScroll(page = 0, fraction = 0.5f, pageCount = 2) { scrolls[it] })
        assertEquals(300, blendScroll(page = 1, fraction = -0.5f, pageCount = 2) { scrolls[it] })
    }

    @Test
    fun header_staysPutWhenSwipingPastTheLastTab() {
        assertEquals(400, blendScroll(page = 1, fraction = 0.3f, pageCount = 2) { if (it == 1) 400 else 0 })
    }
}
