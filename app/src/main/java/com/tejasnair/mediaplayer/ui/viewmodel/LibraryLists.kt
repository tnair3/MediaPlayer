package com.tejasnair.mediaplayer.ui.viewmodel

import com.tejasnair.mediaplayer.data.model.AlbumSummary
import com.tejasnair.mediaplayer.data.model.PlaylistSummary
import com.tejasnair.mediaplayer.data.model.Song
import com.tejasnair.mediaplayer.data.model.VinylSummary
import com.tejasnair.mediaplayer.ui.components.LibrarySort
import com.tejasnair.mediaplayer.ui.components.SortOption

// What each library tab shows: the items that match the search, in the chosen order

internal fun shownSongs(songs: List<Song>, search: String, sort: LibrarySort): List<Song> {
    val found = songs.filter { matches(search, it.title, it.artists, it.album) }
    return when (sort.option) {
        SortOption.SongAlbum -> found.sortedByText(sort) { it.album }
        SortOption.SongArtist -> found.sortedByText(sort) { it.artists }
        SortOption.SongYear -> found.sortedByText(sort) { it.year.orEmpty() }
        else -> found.sortedByText(sort) { it.title }
    }
}

internal fun shownAlbums(albums: List<AlbumSummary>, search: String, sort: LibrarySort): List<AlbumSummary> {
    val found = albums.filter { matches(search, it.album, it.albumArtists) }
    return when (sort.option) {
        SortOption.AlbumArtist -> found.sortedByText(sort) { it.albumArtists }
        SortOption.AlbumYear -> found.sortedByText(sort) { it.year.orEmpty() }
        else -> found.sortedByText(sort) { it.album }
    }
}

internal fun shownPlaylists(
    playlists: List<PlaylistSummary>,
    search: String,
    sort: LibrarySort
): List<PlaylistSummary> {
    val found = playlists.filter { matches(search, it.playlist.playlistName) }
    if (sort.option != SortOption.PlaylistSongCount) return found.sortedByText(sort) { it.playlist.playlistName }
    return if (sort.ascending) found.sortedBy { it.songCount } else found.sortedByDescending { it.songCount }
}

internal fun shownVinyls(vinyls: List<VinylSummary>, search: String): List<VinylSummary> =
    vinyls.filter { matches(search, it.vinyl.title, it.vinyl.artist.orEmpty()) }
        .sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.vinyl.title })

private fun matches(search: String, vararg texts: String) =
    search.isBlank() || texts.any { it.contains(search.trim(), ignoreCase = true) }

private inline fun <T> List<T>.sortedByText(sort: LibrarySort, crossinline text: (T) -> String): List<T> {
    val order = Comparator<T> { a, b -> text(a).compareTo(text(b), ignoreCase = true) }
    return sortedWith(if (sort.ascending) order else order.reversed())
}
