package com.tejasnair.mediaplayer

import com.tejasnair.mediaplayer.ui.screens.ListDrag
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ListDragTest {

    private val songs = listOf("a", "b", "c", "d")
    private fun dragOf(item: String) = ListDrag<String> { it }.apply { start(songs, item) }

    @Test
    fun drag_movesTheRowAndKeepsTheNewOrderUntilSaved() {
        val drag = dragOf("a")
        assertTrue(drag.moveOver(150f, rowHeight = 72))
        assertEquals(listOf("b", "c", "a", "d"), drag.end())
        assertEquals(listOf("b", "c", "a", "d"), drag.draft)
        drag.clear()
        assertEquals(null, drag.draft)
    }

    @Test
    fun droppingARowWhereItStarted_savesNothing() {
        val drag = dragOf("b")
        assertFalse(drag.moveOver(30f, rowHeight = 72))
        drag.moveOver(80f, rowHeight = 72)
        drag.moveOver(-80f, rowHeight = 72)
        assertEquals(null, drag.end())
        assertEquals(null, drag.draft)
    }

    @Test
    fun aSavedChange_doesNotInterruptADrag() {
        val drag = dragOf("c")
        drag.moveOver(-80f, rowHeight = 72)
        drag.clear()
        assertEquals(listOf("a", "c", "b", "d"), drag.draft)
    }

    @Test
    fun rowsAtTheEnds_canOnlyMoveInwards() {
        assertFalse(dragOf("a").canMove(isDown = false))
        assertTrue(dragOf("a").canMove(isDown = true))
        assertTrue(dragOf("d").canMove(isDown = false))
        assertFalse(dragOf("d").canMove(isDown = true))
    }
}
