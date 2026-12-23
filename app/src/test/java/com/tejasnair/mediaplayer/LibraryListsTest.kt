package com.tejasnair.mediaplayer

import com.tejasnair.mediaplayer.data.model.Song
import com.tejasnair.mediaplayer.ui.components.LibrarySort
import com.tejasnair.mediaplayer.ui.components.SortOption
import com.tejasnair.mediaplayer.ui.viewmodel.shownSongs
import org.junit.Assert.assertEquals
import org.junit.Test

class LibraryListsTest {

    private fun song(title: String, artist: String, year: String?) = Song(
        songId = title, filePath = "", title = title, duration = 0, artists = artist, album = "", albumArtists = artist, year = year
    )

    private val songs = listOf(song("beta", "Zed", "2020"), song("Alpha", "amy", null), song("Gamma", "Bob", "1999"))

    private fun titles(search: String, sort: LibrarySort) = shownSongs(songs, search, sort).map { it.title }

    @Test
    fun songs_areSortedWithoutCaringAboutCapitals() {
        assertEquals(listOf("Alpha", "beta", "Gamma"), titles("", LibrarySort(SortOption.SongName)))
        assertEquals(listOf("Alpha", "Gamma", "beta"), titles("", LibrarySort(SortOption.SongArtist)))
    }

    @Test
    fun descending_turnsTheOrderRound() {
        assertEquals(listOf("beta", "Gamma", "Alpha"), titles("", LibrarySort(SortOption.SongYear, ascending = false)))
    }

    @Test
    fun search_narrowsTheList() {
        assertEquals(listOf("Gamma"), titles(" bob ", LibrarySort(SortOption.SongName)))
    }
}
