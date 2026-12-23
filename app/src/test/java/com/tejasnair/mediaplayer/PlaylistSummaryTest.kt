package com.tejasnair.mediaplayer

import com.tejasnair.mediaplayer.data.model.Playlist
import com.tejasnair.mediaplayer.data.model.PlaylistSongInfo
import com.tejasnair.mediaplayer.data.model.summarisePlaylists
import com.tejasnair.mediaplayer.ui.components.formatLongTime
import org.junit.Assert.assertEquals
import org.junit.Test

class PlaylistSummaryTest {

    private val focus = Playlist("focus", "Focus", null)
    private val empty = Playlist("empty", "Empty", null)

    private fun song(album: String, cover: String?, minutes: Long = 3, playlist: String = "focus") =
        PlaylistSongInfo(playlist, album, "Artist", cover, minutes * 60_000)

    @Test
    fun summary_countsAndAddsUpItsOwnSongs() {
        val songs = listOf(song("A", "a1"), song("A", "a2", minutes = 4), song("B", "b1", playlist = "other"))
        val (first, second) = summarisePlaylists(listOf(focus, empty), songs)

        assertEquals(2, first.songCount)
        assertEquals(7 * 60_000L, first.durationMs)
        assertEquals(0, second.songCount)
        assertEquals(emptyList<String>(), second.covers)
    }

    @Test
    fun covers_comeFromDifferentAlbumsInPlayingOrder() {
        val songs = listOf(
            song("A", "a1"), song("A", "a2"), song("B", null), song("B", "b2"),
            song("C", "c1"), song("D", "d1"), song("E", "e1")
        )
        assertEquals(listOf("a1", "b2", "c1", "d1"), summarisePlaylists(listOf(focus), songs).single().covers)
    }

    @Test
    fun longTime_isInHoursAndMinutes() {
        assertEquals("2h 05m", formatLongTime(125 * 60_000L))
        assertEquals("44m", formatLongTime(44 * 60_000L + 59_000))
        assertEquals("<1m", formatLongTime(30_000))
        assertEquals("0m", formatLongTime(0))
    }
}
