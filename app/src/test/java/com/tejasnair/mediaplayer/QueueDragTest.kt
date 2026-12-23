package com.tejasnair.mediaplayer

import com.tejasnair.mediaplayer.ui.screens.dragStep
import org.junit.Assert.assertEquals
import org.junit.Test

class QueueDragTest {

    @Test
    fun shortDrag_staysInPlace() {
        assertEquals(2 to 30f, dragStep(index = 2, offset = 30f, rowHeight = 72f, lastIndex = 5))
        assertEquals(2 to -30f, dragStep(index = 2, offset = -30f, rowHeight = 72f, lastIndex = 5))
    }

    @Test
    fun passingHalfwayOverANeighbour_swapsWithIt() {
        assertEquals(3 to -32f, dragStep(index = 2, offset = 40f, rowHeight = 72f, lastIndex = 5))
        assertEquals(1 to 32f, dragStep(index = 2, offset = -40f, rowHeight = 72f, lastIndex = 5))
    }

    @Test
    fun longDrag_movesSeveralPlaces() {
        assertEquals(5 to 4f, dragStep(index = 1, offset = 292f, rowHeight = 72f, lastIndex = 5))
    }

    @Test
    fun drag_staysWithinTheList() {
        assertEquals(5 to 300f, dragStep(index = 5, offset = 300f, rowHeight = 72f, lastIndex = 5))
        assertEquals(0 to -300f, dragStep(index = 0, offset = -300f, rowHeight = 72f, lastIndex = 5))
    }
}
