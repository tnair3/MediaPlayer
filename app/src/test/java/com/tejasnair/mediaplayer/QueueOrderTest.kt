package com.tejasnair.mediaplayer

import com.tejasnair.mediaplayer.ui.viewmodel.QueueEntry
import com.tejasnair.mediaplayer.ui.viewmodel.changedRange
import com.tejasnair.mediaplayer.ui.viewmodel.restoreUpcoming
import com.tejasnair.mediaplayer.ui.viewmodel.shuffleUpcoming
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class QueueOrderTest {

    private val queue = (0..9).map { QueueEntry(songId = "song$it", entryId = "entry$it") }

    @Test
    fun shuffleUpcoming_keepsPlayedAndCurrentSongsInPlace() {
        val shuffled = shuffleUpcoming(queue, currentIndex = 3, random = Random(1))

        assertEquals(queue.take(4), shuffled.take(4))
        assertNotEquals(queue.drop(4), shuffled.drop(4))
        assertEquals(queue.toSet(), shuffled.toSet())
        assertEquals(queue.size, shuffled.size)
    }

    @Test
    fun shuffleUpcoming_onLastSongOrEmptyQueue_changesNothing() {
        assertEquals(queue, shuffleUpcoming(queue, currentIndex = 9))
        assertEquals(emptyList<QueueEntry>(), shuffleUpcoming(emptyList(), currentIndex = -1))
    }

    @Test
    fun restoreUpcoming_afterPlayingShuffledSongs_keepsHistoryAndSortsTheRest() {
        val shuffled = shuffleUpcoming(queue, currentIndex = 2, random = Random(1))
        val restored = restoreUpcoming(shuffled, currentIndex = 5, originalOrder = queue.map { it.entryId })

        assertEquals(shuffled.take(6), restored.take(6))
        assertEquals(queue.filter { it in shuffled.drop(6) }, restored.drop(6))
    }

    @Test
    fun restoreUpcoming_putsUnknownEntriesLast() {
        val added = QueueEntry(songId = "song0", entryId = "added")
        val restored = restoreUpcoming(
            queue = listOf(queue[0], added, queue[2], queue[1]),
            currentIndex = 0,
            originalOrder = queue.map { it.entryId }
        )

        assertEquals(listOf(queue[0], queue[1], queue[2], added), restored)
    }

    @Test
    fun queueEntries_forTheSameSong_haveDifferentIds() {
        assertNotEquals(QueueEntry("song0").entryId, QueueEntry("song0").entryId)
    }

    @Test
    fun changedRange_coversOnlyWhatMoved() {
        val target = queue.toMutableList().apply { add(6, removeAt(4)) }

        assertEquals(4..6, changedRange(queue, target))
        assertEquals(null, changedRange(queue, queue))
    }

    @Test
    fun changedRange_neverReachesTheCurrentSongWhenShuffling() {
        val shuffled = shuffleUpcoming(queue, currentIndex = 3, random = Random(1))
        assertTrue(changedRange(queue, shuffled)!!.first > 3)
    }
}
