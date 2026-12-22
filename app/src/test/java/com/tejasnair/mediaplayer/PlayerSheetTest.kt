package com.tejasnair.mediaplayer

import com.tejasnair.mediaplayer.ui.components.PlayerPosition
import com.tejasnair.mediaplayer.ui.components.dragPlayer
import com.tejasnair.mediaplayer.ui.components.settlePlayer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PlayerSheetTest {

    private fun drag(from: Float, px: Float, startedOpen: Boolean = false) =
        dragPlayer(from, px, travelPx = 1000f, miniHeightPx = 100f, startedOpen = startedOpen)

    @Test
    fun draggingUp_opens_andDraggingDown_dismisses() {
        assertEquals(-0.3f, drag(from = 0f, px = -300f), 0.001f)
        assertEquals(0.5f, drag(from = 0f, px = 50f), 0.001f)
    }

    @Test
    fun oneDrag_canCrossTheMiniPlayer() {
        assertEquals(-0.1f, drag(from = 0.5f, px = -150f), 0.001f)
        assertEquals(0.5f, drag(from = -0.1f, px = 150f), 0.001f)
    }

    @Test
    fun drag_stopsAtBothEnds() {
        assertEquals(-1f, drag(from = -0.9f, px = -500f), 0f)
        assertEquals(0.99f, drag(from = 0.9f, px = 500f), 0f)
    }

    @Test
    fun closingAnOpenPlayer_neverClearsTheQueue() {
        val value = drag(from = -0.9f, px = 5000f, startedOpen = true)
        assertTrue(value < 0f)
        assertEquals(PlayerPosition.MINI, settlePlayer(value, velocityDpPerSecond = 9000f))
    }

    @Test
    fun slowRelease_goesToTheNearestPlace() {
        assertEquals(PlayerPosition.MINI, settlePlayer(0.3f, 0f))
        assertEquals(PlayerPosition.DISMISSED, settlePlayer(0.6f, 0f))
        assertEquals(PlayerPosition.MINI, settlePlayer(-0.3f, 0f))
        assertEquals(PlayerPosition.OPEN, settlePlayer(-0.7f, 0f))
    }

    @Test
    fun fling_wins_butOnlyMovesOnePlace() {
        assertEquals(PlayerPosition.OPEN, settlePlayer(-0.1f, -900f))
        assertEquals(PlayerPosition.DISMISSED, settlePlayer(0.1f, 900f))
        assertEquals(PlayerPosition.MINI, settlePlayer(0.8f, -900f))
        assertEquals(PlayerPosition.MINI, settlePlayer(-0.9f, 900f))
    }
}
