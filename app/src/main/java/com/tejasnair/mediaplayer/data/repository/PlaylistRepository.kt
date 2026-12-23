package com.tejasnair.mediaplayer.data.repository

import android.content.Context
import android.net.Uri
import android.util.Log
import com.tejasnair.mediaplayer.data.local.dao.PlaylistDao
import com.tejasnair.mediaplayer.data.local.files.CoverGlow
import com.tejasnair.mediaplayer.data.model.Playlist
import com.tejasnair.mediaplayer.data.model.PlaylistSummary
import com.tejasnair.mediaplayer.data.model.Song
import com.tejasnair.mediaplayer.data.model.SongToPlaylist
import com.tejasnair.mediaplayer.data.model.summarisePlaylists
import java.io.File
import java.io.FileOutputStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.withContext

class PlaylistRepository(
    private val playlistDao: PlaylistDao,
    private val context: Context
) {

    val allPlaylists: Flow<List<Playlist>> = playlistDao.getAllPlaylists()

    val summaries: Flow<List<PlaylistSummary>> =
        combine(allPlaylists, playlistDao.getAllPlaylistSongInfo(), ::summarisePlaylists)
            .flowOn(Dispatchers.Default)

    suspend fun createPlaylist(playlist: Playlist) = playlistDao.insertPlaylist(playlist)

    suspend fun updatePlaylistName(playlistId: String, newName: String) =
        playlistDao.updatePlaylistName(playlistId, newName)

    /** Copies [cover] into the app and uses it, or goes back to the songs' covers when it is null. */
    suspend fun setCover(playlist: Playlist, cover: Uri?) = withContext(Dispatchers.IO) {
        // If the picture can't be read, the playlist keeps the cover it has
        val path = cover?.let { copyImageToInternalStorage(it, playlist.playlistId) ?: return@withContext }
        playlistDao.updatePlaylistArt(playlist.playlistId, path)
        playlist.playlistArtUri?.let(CoverGlow::deleteCover)
    }

    suspend fun deletePlaylist(playlist: Playlist) = withContext(Dispatchers.IO) {
        playlistDao.deletePlaylist(playlist.playlistId)
        playlist.playlistArtUri?.let(CoverGlow::deleteCover)
    }

    suspend fun addSongToPlaylist(songId: String, playlistId: String) =
        addSongsToPlaylist(listOf(songId), playlistId)

    /** Adds songs to the end of the playlist, in the order given. */
    suspend fun addSongsToPlaylist(songIds: List<String>, playlistId: String) =
        playlistDao.addSongsToEnd(playlistId, songIds)

    suspend fun reorderPlaylist(playlistId: String, orderedSongIds: List<String>) =
        playlistDao.reorderPlaylist(playlistId, orderedSongIds)

    suspend fun setSortByTitle(playlistId: String, sortByTitle: Boolean) =
        playlistDao.updateSortByTitle(playlistId, sortByTitle)

    /** Returns what was removed, so [restoreSong] can put it back in the same place. */
    suspend fun removeSongFromPlaylist(songId: String, playlistId: String): SongToPlaylist? {
        val entry = playlistDao.getPlaylistEntry(songId, playlistId)
        playlistDao.removeSongFromPlaylist(songId, playlistId)
        return entry
    }

    suspend fun restoreSong(entry: SongToPlaylist) = playlistDao.insertPlaylistSongs(listOf(entry))

    fun getSongsInPlaylist(playlistId: String): Flow<List<Song>> = playlistDao.getSongsInPlaylist(playlistId)
    fun getPlaylistSongCount(playlistId: String): Flow<Int> = playlistDao.getPlaylistSongCount(playlistId)

    fun copyImageToInternalStorage(uri: Uri, playlistId: String): String? {
        return try {
            val dir = File(context.filesDir, "playlist_art").apply { mkdirs() }
            // A new name each time, otherwise the old picture would stay in the image cache
            val dest = File(dir, "cover_${playlistId}_${System.currentTimeMillis()}.jpg")
            context.contentResolver.openInputStream(uri)?.use { input ->
                FileOutputStream(dest).use { output -> input.copyTo(output) }
            }
            dest.absolutePath
        } catch (e: Exception) {
            Log.e("PlaylistRepository", "Failed to copy playlist cover", e)
            null
        }
    }
}