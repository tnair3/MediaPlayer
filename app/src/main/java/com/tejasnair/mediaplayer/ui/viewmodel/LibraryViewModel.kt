package com.tejasnair.mediaplayer.ui.viewmodel

import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.tejasnair.mediaplayer.data.model.AlbumSummary
import com.tejasnair.mediaplayer.data.model.FullVinylRecord
import com.tejasnair.mediaplayer.data.model.PinType
import com.tejasnair.mediaplayer.data.model.Playlist
import com.tejasnair.mediaplayer.data.model.PlaylistSummary
import com.tejasnair.mediaplayer.data.model.Song
import com.tejasnair.mediaplayer.data.model.SongToPlaylist
import com.tejasnair.mediaplayer.data.model.Vinyl
import com.tejasnair.mediaplayer.data.model.VinylSide
import com.tejasnair.mediaplayer.data.repository.PinRepository
import com.tejasnair.mediaplayer.data.repository.PlaylistRepository
import com.tejasnair.mediaplayer.data.repository.SongRepository
import com.tejasnair.mediaplayer.data.repository.VinylRepository
import com.tejasnair.mediaplayer.ui.components.LibrarySort
import com.tejasnair.mediaplayer.ui.components.SortOption
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

internal fun sortAlbumSongs(songs: List<Song>): List<Song> =
    songs.sortedWith(compareBy({ it.discNumber }, { it.trackNumber }))

class LibraryViewModel(
    private val songRepository: SongRepository,
    private val playlistRepository: PlaylistRepository,
    private val vinylRepository: VinylRepository,
    private val pinRepository: PinRepository,
    application: android.app.Application
) : AndroidViewModel(application) {

    // --- DATA STREAMS ---

    // Kept up to date all the time, so a tab opens with its songs instead of flashing its empty page first

    val allSongs: StateFlow<List<Song>> = songRepository.allSongs
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val favouriteSongs: StateFlow<List<Song>> = songRepository.favouriteSongs
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val albums: StateFlow<List<AlbumSummary>> = songRepository.albums
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val allPlaylists: StateFlow<List<Playlist>> = playlistRepository.allPlaylists
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val playlistSummaries: StateFlow<List<PlaylistSummary>> = playlistRepository.summaries
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val allVinyls: StateFlow<List<FullVinylRecord>> = vinylRepository.allVinyls
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    // --- LIBRARY TABS ---

    // Searched and sorted in the background, and kept, so opening the library has nothing to work out.
    // They also outlive the page, so coming back finds the lists as they were left
    var librarySearch by mutableStateOf("")
    var songSort by mutableStateOf(LibrarySort(SortOption.SongName))
    var albumSort by mutableStateOf(LibrarySort(SortOption.AlbumName))
    var playlistSort by mutableStateOf(LibrarySort(SortOption.PlaylistName))

    val shownSongs: StateFlow<List<Song>> =
        combine(allSongs, snapshotFlow { librarySearch to songSort }) { songs, (search, sort) ->
            shownSongs(songs, search, sort)
        }.inBackground()

    val shownAlbums: StateFlow<List<AlbumSummary>> =
        combine(albums, snapshotFlow { librarySearch to albumSort }) { albums, (search, sort) ->
            shownAlbums(albums, search, sort)
        }.inBackground()

    val shownPlaylists: StateFlow<List<PlaylistSummary>> =
        combine(playlistSummaries, snapshotFlow { librarySearch to playlistSort }) { playlists, (search, sort) ->
            shownPlaylists(playlists, search, sort)
        }.inBackground()

    val shownVinyls: StateFlow<List<FullVinylRecord>> =
        combine(allVinyls, snapshotFlow { librarySearch }) { vinyls, search ->
            shownVinyls(vinyls, search)
        }.inBackground()

    private fun <T> Flow<List<T>>.inBackground(): StateFlow<List<T>> =
        flowOn(Dispatchers.Default).stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    init {
        viewModelScope.launch { songRepository.createMissingGlows() }
    }

    // --- SONG ACTIONS ---

    fun getSong(songId: String): Flow<Song?> = songRepository.getSongById(songId)

    fun toggleFavourite(songId: String) {
        viewModelScope.launch { songRepository.toggleFavourite(songId) }
    }

    fun deleteSong(song: Song) {
        viewModelScope.launch(Dispatchers.IO) { songRepository.deleteSong(song) }
    }

    // --- PINS ---

    /** For albums, [itemId] is the album name and [albumArtist] is needed too. */
    fun isPinned(type: PinType, itemId: String, albumArtist: String = ""): Flow<Boolean> =
        pinRepository.isPinned(type, itemId, albumArtist)

    fun togglePin(type: PinType, itemId: String, albumArtist: String = "") {
        viewModelScope.launch { pinRepository.togglePin(type, itemId, albumArtist) }
    }

    // --- ALBUMS ---

    fun getSongsByAlbum(name: String, artist: String): Flow<List<Song>> =
        songRepository.getSongsByAlbum(name, artist)
            .map(::sortAlbumSongs)

    fun updateAlbumDetails(oldAlbum: String, oldArtist: String, newAlbum: String, newArtist: String, newYear: String?) {
        viewModelScope.launch(Dispatchers.IO) {
            songRepository.updateAlbumDetails(oldAlbum, oldArtist, newAlbum, newArtist, newYear)
        }
    }

    // --- PLAYLISTS ---

    /** Creates a playlist from a name and, if they chose one, a [cover] picture to copy into the app. */
    fun createPlaylist(name: String, cover: Uri? = null, songIds: List<String> = emptyList()) {
        viewModelScope.launch {
            val id = UUID.randomUUID().toString()
            val coverPath = cover?.let {
                withContext(Dispatchers.IO) { playlistRepository.copyImageToInternalStorage(it, id) }
            }
            playlistRepository.createPlaylist(Playlist(id, name, coverPath))
            playlistRepository.addSongsToPlaylist(songIds, id)
        }
    }

    fun updatePlaylistName(playlistId: String, newName: String) {
        viewModelScope.launch { playlistRepository.updatePlaylistName(playlistId, newName) }
    }

    fun setPlaylistCover(playlist: Playlist, cover: Uri?) {
        viewModelScope.launch { playlistRepository.setCover(playlist, cover) }
    }

    fun setPlaylistSortByTitle(playlistId: String, sortByTitle: Boolean) {
        viewModelScope.launch { playlistRepository.setSortByTitle(playlistId, sortByTitle) }
    }

    fun reorderPlaylist(playlistId: String, orderedSongIds: List<String>) {
        viewModelScope.launch { playlistRepository.reorderPlaylist(playlistId, orderedSongIds) }
    }

    fun deletePlaylist(playlist: Playlist) {
        viewModelScope.launch { playlistRepository.deletePlaylist(playlist) }
    }

    fun addSongToPlaylist(songId: String, playlistId: String) {
        viewModelScope.launch { playlistRepository.addSongToPlaylist(songId, playlistId) }
    }

    fun addSongsToPlaylist(songIds: List<String>, playlistId: String) {
        viewModelScope.launch { playlistRepository.addSongsToPlaylist(songIds, playlistId) }
    }

    /** Calls [onRemoved] with what was taken out, for [restoreSongToPlaylist]. */
    fun removeSongFromPlaylist(songId: String, playlistId: String, onRemoved: (SongToPlaylist) -> Unit) {
        viewModelScope.launch { playlistRepository.removeSongFromPlaylist(songId, playlistId)?.let(onRemoved) }
    }

    fun restoreSongToPlaylist(entry: SongToPlaylist) {
        viewModelScope.launch { playlistRepository.restoreSong(entry) }
    }

    fun getSongsInPlaylist(playlistId: String): Flow<List<Song>> =
        playlistRepository.getSongsInPlaylist(playlistId)

    fun getPlaylistSongCount(playlistId: String): Flow<Int> =
        playlistRepository.getPlaylistSongCount(playlistId)

    // --- VINYLS ---

    fun getFullVinylRecordById(vinylId: String): Flow<FullVinylRecord?> =
        vinylRepository.getFullVinylRecordById(vinylId)

    suspend fun createVinyl(vinyl: Vinyl) {
        vinylRepository.createVinyl(vinyl)
    }

    suspend fun createVinylSide(side: VinylSide) {
        vinylRepository.createVinylSide(side)
    }

    fun deleteVinyl(vinylId: String) {
        viewModelScope.launch(Dispatchers.IO) { vinylRepository.deleteVinyl(vinylId) }
    }

    fun updateVinylDetails(vinylId: String, title: String, artist: String?) {
        viewModelScope.launch(Dispatchers.IO) { vinylRepository.updateVinylDetails(vinylId, title, artist) }
    }

    fun updateVinylCoverArt(vinylId: String, coverArtUri: String?) {
        viewModelScope.launch(Dispatchers.IO) { vinylRepository.updateVinylCoverArt(vinylId, coverArtUri) }
    }

    fun updateVinylSideName(vinylSideId: String, newName: String) {
        viewModelScope.launch(Dispatchers.IO) { vinylRepository.updateVinylSideName(vinylSideId, newName) }
    }

    fun deleteVinylSide(vinylSideId: String) {
        viewModelScope.launch(Dispatchers.IO) { vinylRepository.deleteVinylSide(vinylSideId) }
    }

    fun addSongToVinylSide(songId: String, vinylSideId: String, trackPosition: Int) {
        viewModelScope.launch(Dispatchers.IO) {
            vinylRepository.addSongToVinylSide(songId, vinylSideId, trackPosition)
        }
    }

    fun addSongsToVinylSide(songIds: List<String>, vinylSideId: String, startPosition: Int) {
        viewModelScope.launch(Dispatchers.IO) {
            vinylRepository.addSongsToVinylSide(songIds, vinylSideId, startPosition)
        }
    }

    fun removeSongFromVinylSide(vinylSideId: String, songId: String) {
        viewModelScope.launch(Dispatchers.IO) {
            vinylRepository.removeSongFromVinylSide(vinylSideId, songId)
        }
    }

    fun reorderVinylSide(vinylSideId: String, orderedSongIds: List<String>) {
        viewModelScope.launch(Dispatchers.IO) {
            vinylRepository.reorderVinylSide(vinylSideId, orderedSongIds)
        }
    }

    fun getSongsInVinylSide(vinylSideId: String): Flow<List<Song>> =
        vinylRepository.getSongsInVinylSide(vinylSideId)

    fun copyVinylImageToInternalStorage(uri: android.net.Uri, vinylId: String): String? {
        return vinylRepository.copyVinylImageToInternalStorage(uri, vinylId)
    }

    // --- LIBRARY MANAGEMENT ---

    var librarySize by mutableLongStateOf(0L)
        private set

    fun loadLibrarySize() {
        viewModelScope.launch(Dispatchers.IO) { librarySize = songRepository.getLibrarySizeBytes() }
    }

    fun clearLibrary() {
        viewModelScope.launch(Dispatchers.IO) {
            songRepository.clearLibrary()
            librarySize = 0L
        }
    }
}

class LibraryViewModelFactory(
    private val songRepository: SongRepository,
    private val playlistRepository: PlaylistRepository,
    private val vinylRepository: VinylRepository,
    private val pinRepository: PinRepository,
    private val application: android.app.Application
) : ViewModelProvider.Factory {
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(LibraryViewModel::class.java)) {
            @Suppress("UNCHECKED_CAST")
            return LibraryViewModel(songRepository, playlistRepository, vinylRepository, pinRepository, application) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class")
    }
}