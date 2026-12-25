package com.tejasnair.mediaplayer

import androidx.compose.foundation.lazy.LazyListItemInfo
import com.tejasnair.mediaplayer.ui.screens.RowGlide
import org.junit.Assert.assertEquals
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
        glide.beforeChange()
        shown = rows("song" to 0, "bottom" to 60, "top" to 120, "last" to 180)
        // Still drawn at 120, which is now its place
        assertEquals(0f, glide.offsetOf("top"), 0.01f)
    }

    @Test
    fun scrollingWhileRowsSlide_doesNotChangeHowFarTheyHaveToGo() {
        moveSong()
        glide.offsetOf("top")
        shown = rows("bottom" to -40, "top" to 20, "song" to 80, "last" to 140, "new" to 200)
        assertEquals(60f, glide.offsetOf("top"), 0.01f)
        assertEquals(0f, glide.offsetOf("new"), 0.01f)
    }

    @Test
    fun nothingMoves_untilTheListIsLaidOutAgain() {
        glide.beforeChange()
        glide.beforeChange()
        assertEquals(0f, glide.offsetOf("top"), 0.01f)
        assertEquals(1, glide.changes)
    }
}
