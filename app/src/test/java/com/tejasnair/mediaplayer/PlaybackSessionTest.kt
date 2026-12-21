package com.tejasnair.mediaplayer

import com.tejasnair.mediaplayer.data.model.joinSongIds
import com.tejasnair.mediaplayer.data.model.splitSongIds
import org.junit.Assert.assertEquals
import org.junit.Test

class PlaybackSessionTest {

    @Test
    fun songIds_surviveBeingSaved_includingRepeats() {
        val queue = listOf("a-1", "b-2", "a-1")
        assertEquals(queue, splitSongIds(joinSongIds(queue)))
    }

    @Test
    fun emptyQueue_staysEmpty() {
        assertEquals(emptyList<String>(), splitSongIds(joinSongIds(emptyList())))
    }
}
