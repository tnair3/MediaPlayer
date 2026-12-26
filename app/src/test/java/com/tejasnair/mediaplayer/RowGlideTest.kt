package com.tejasnair.mediaplayer

import androidx.compose.foundation.lazy.LazyListItemInfo
import com.tejasnair.mediaplayer.ui.screens.RowGlide
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RowGlideTest {

    private class Row(
        override val index: Int,
        override val key: Any,
        override val offset: Int,
        override val size: Int = 60
    ) : LazyListItemInfo

    private fun rows(vararg tops: Pair<String, Int>) = tops.mapIndexed { index, (key, top) -> Row(index, key, top) }

    private var shown = rows("song" to 0, "bottom" to 60, "top" to 120, "last" to 180)
    private val glide = RowGlide { shown }

    // The song goes to the next side, so the ends of the two cards move up past it
    private fun moveSong() {
        glide.beforeChange()
        shown = rows("bottom" to 0, "top" to 60, "song" to 120, "last" to 180)
    }

    private fun moveSongBack() {
        glide.beforeChange()
        shown = rows("song" to 0, "bottom" to 60, "top" to 120, "last" to 180)
    }

    @Test
    fun rowsStartFromWhereTheyWere() {
        moveSong()
        assertEquals(60f, glide.offsetOf("bottom"), 0.01f)
        assertEquals(60f, glide.offsetOf("top"), 0.01f)
        assertEquals(0f, glide.offsetOf("last"), 0.01f)
    }

    @Test
    fun movingBackPartWay_carriesOnFromThere() {
        moveSong()
        glide.offsetOf("top")
        repeat(4) { glide.step(16f) }
        val drawnAt = 60 + glide.offsetOf("top")
        moveSongBack()
        assertEquals(drawnAt, 120 + glide.offsetOf("top"), 0.01f)
    }

    @Test
    fun aRowKeepsItsSpeed_whileOthersChangePlaces() {
        fun drawnTops(passesOtherSongs: Boolean): List<Float> {
            shown = rows("song" to 0, "bottom" to 60, "top" to 120, "last" to 180)
            val glide = RowGlide { shown }
            glide.beforeChange(dragged = "song")
            shown = rows("bottom" to 0, "top" to 60, "song" to 120, "last" to 180)
            return List(30) { frame ->
                val top = 60 + glide.offsetOf("top")
                if (passesOtherSongs && frame % 3 == 1) {
                    glide.beforeChange(dragged = "song")
                    shown = if (frame % 2 == 0) rows("bottom" to 0, "top" to 60, "song" to 120, "last" to 180)
                    else rows("bottom" to 0, "top" to 60, "last" to 120, "song" to 180)
                }
                glide.step(16f)
                top
            }
        }
        // The card's edge moves the same whether or not the song goes on past others
        drawnTops(passesOtherSongs = false).zip(drawnTops(passesOtherSongs = true)).forEach { (alone, passing) ->
            assertEquals(alone, passing, 0.01f)
        }
    }

    @Test
    fun theDraggedRow_isLeftToTheFinger() {
        glide.beforeChange(dragged = "song")
        shown = rows("bottom" to 0, "top" to 60, "song" to 120, "last" to 180)
        assertEquals(0f, glide.offsetOf("song"), 0.01f)
        assertEquals(60f, glide.offsetOf("bottom"), 0.01f)
    }

    @Test
    fun rowsComingOntoTheScreen_moveWithTheOnesAbove() {
        glide.beforeChange()
        shown = rows("bottom" to 0, "top" to 60, "last" to 120, "new" to 180)
        assertEquals(60f, glide.offsetOf("last"), 0.01f)
        assertEquals(60f, glide.offsetOf("new"), 0.01f)
    }

    @Test
    fun scrollingWhileRowsSlide_doesNotChangeHowFarTheyHaveToGo() {
        moveSong()
        glide.offsetOf("top")
        shown = rows("bottom" to -40, "top" to 20, "song" to 80, "last" to 140)
        assertEquals(60f, glide.offsetOf("top"), 0.01f)
    }

    @Test
    fun nothingMoves_untilTheListIsLaidOutAgain() {
        glide.beforeChange()
        glide.beforeChange()
        assertEquals(0f, glide.offsetOf("top"), 0.01f)
        assertTrue(glide.isMoving)
    }

    @Test
    fun rowsStop_onceTheyReachTheirPlaces() {
        moveSong()
        glide.offsetOf("top")
        repeat(60) { glide.step(16f) }
        assertEquals(0f, glide.offsetOf("top"), 0f)
        assertFalse(glide.isMoving)
    }
}
