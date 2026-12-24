package com.tejasnair.mediaplayer

import com.tejasnair.mediaplayer.ui.components.nearestTurn
import com.tejasnair.mediaplayer.ui.screens.armAngle
import com.tejasnair.mediaplayer.ui.screens.flipAngle
import com.tejasnair.mediaplayer.ui.screens.timeIntoSide
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TurntableTest {

    private val lengths = listOf(100L, 200L, 300L)

    @Test
    fun sideTime_addsTheTracksBefore() {
        assertEquals(0L, timeIntoSide(lengths, 0, 0L))
        assertEquals(150L, timeIntoSide(lengths, 1, 50L))
        assertEquals(600L, timeIntoSide(lengths, 2, 9_000L))
        assertEquals(0L, timeIntoSide(emptyList(), 0, 50L))
    }

    @Test
    fun arm_movesInwardsAsTheSidePlays() {
        assertTrue(armAngle(0f) < armAngle(0.5f) && armAngle(0.5f) < armAngle(1f))
        assertEquals(armAngle(1f), armAngle(3f))
    }

    @Test
    fun flip_startsAndEndsFacingTheFront() {
        assertEquals(0f, flipAngle(0f))
        assertEquals(90f, flipAngle(0.49999f), 0.01f)
        assertEquals(-90f, flipAngle(0.5f))
        assertEquals(0f, flipAngle(1f))
    }

    @Test
    fun cover_straightensTheShorterWay() {
        assertEquals(90f, nearestTurn(90f))
        assertEquals(-10f, nearestTurn(350f))
    }
}
