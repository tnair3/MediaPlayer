package com.tejasnair.mediaplayer

import com.tejasnair.mediaplayer.data.model.PlaybackSource
import com.tejasnair.mediaplayer.data.model.splitSongIds
import com.tejasnair.mediaplayer.ui.viewmodel.QueueSource
import com.tejasnair.mediaplayer.ui.viewmodel.sessionFor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class QueueSourceTest {

    @Test
    fun session_keepsTheQueueSongAndSource() {
        val session = sessionFor(
            source = QueueSource.album("Low Tide", "Marrow Coast"),
            queueSongIds = listOf("a", "b", "a"),
            index = 2,
            positionMs = 61_000,
            now = 5
        )!!
        assertEquals(PlaybackSource.ALBUM, session.source)
        assertEquals("Low Tide", session.sourceId)
        assertEquals("Marrow Coast", session.sourceArtist)
        assertEquals(listOf("a", "b", "a"), splitSongIds(session.queueSongIds))
        assertEquals("a", session.songId)
        assertEquals(2, session.queueIndex)
        assertEquals(61_000L, session.positionMs)
    }

    @Test
    fun emptyQueue_savesNothing() {
        assertNull(sessionFor(QueueSource.Library, emptyList(), -1, 0, 0))
        assertNull(sessionFor(QueueSource.Library, listOf("a"), 3, 0, 0))
    }

    @Test
    fun negativePosition_isSavedAsTheStart() {
        assertEquals(0L, sessionFor(QueueSource.Favourites, listOf("a"), 0, -40, 0)!!.positionMs)
    }
}
