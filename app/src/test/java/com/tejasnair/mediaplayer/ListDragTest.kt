package com.tejasnair.mediaplayer

import com.tejasnair.mediaplayer.ui.screens.ListDrag
import org.junit.Assert.assertEquals
import org.junit.Test

class ListDragTest {

    private val songs = listOf("a", "b", "c", "d")
    private fun dragOf(item: String) = ListDrag<String> { it }.apply {
        rowHeight = 72
        start(songs, item)
    }

    @Test
    fun drag_movesTheRowAndKeepsTheNewOrderUntilSaved() {
        val drag = dragOf("a")
        drag.move(150f)
        assertEquals(listOf("b", "c", "a", "d"), drag.end())
        assertEquals(listOf("b", "c", "a", "d"), drag.draft)
        drag.clear()
        assertEquals(null, drag.draft)
    }

    @Test
    fun droppingARowWhereItStarted_savesNothing() {
        val drag = dragOf("b")
        drag.move(80f)
        drag.move(-80f)
        assertEquals(null, drag.end())
        assertEquals(null, drag.draft)
    }

    @Test
    fun aSavedChange_doesNotInterruptADrag() {
        val drag = dragOf("c")
        drag.move(-80f)
        drag.clear()
        assertEquals(listOf("a", "c", "b", "d"), drag.draft)
    }
}
