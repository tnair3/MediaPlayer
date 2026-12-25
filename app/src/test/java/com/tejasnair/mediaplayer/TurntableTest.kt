package com.tejasnair.mediaplayer

import com.tejasnair.mediaplayer.ui.components.CoverTurn
import com.tejasnair.mediaplayer.ui.components.nearestTurn
import com.tejasnair.mediaplayer.ui.screens.armAngle
import com.tejasnair.mediaplayer.ui.screens.flipAngle
import com.tejasnair.mediaplayer.ui.screens.timeIntoSide
import com.tejasnair.mediaplayer.ui.screens.trackAt
import com.tejasnair.mediaplayer.ui.screens.windSpeed
import com.tejasnair.mediaplayer.ui.screens.windTime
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
    fun winding_landsOnTheTrackAtThatTime() {
        assertEquals(0 to 99L, trackAt(lengths, 99L))
        assertEquals(1 to 0L, trackAt(lengths, 100L))
        assertEquals(2 to 300L, trackAt(lengths, 600L))
        assertEquals(0 to 0L, trackAt(emptyList(), 50L))
        lengths.indices.forEach { track -> assertEquals(track to 5L, trackAt(lengths, timeIntoSide(lengths, track, 5L))) }
    }

    @Test
    fun winding_speedsUpAndStaysOnTheSide() {
        assertEquals(10f, windSpeed(0f))
        assertEquals(40f, windSpeed(9_000f))
        assertEquals(0f, windTime(500f, deltaMs = -900f, lengthMs = 60_000L))
        assertEquals(59_000f, windTime(58_000f, deltaMs = 5_000f, lengthMs = 60_000L))
        assertEquals(0f, windTime(0f, deltaMs = 5_000f, lengthMs = 400L))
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

    @Test
    fun aFlyingCover_doesNotJumpAsTheRecordPassesHalfATurn() {
        val turn = CoverTurn()
        assertEquals(170f, turn.follow(170f, isAtRest = true), 0.01f)
        assertEquals(190f, turn.follow(190f, isAtRest = false), 0.01f)
        assertEquals(365f, turn.follow(5f, isAtRest = false), 0.01f)
        // Once it has landed, it takes the shorter way again
        assertEquals(-170f, turn.follow(190f, isAtRest = true), 0.01f)
        assertEquals(-190f, turn.follow(170f, isAtRest = false), 0.01f)
    }
}
