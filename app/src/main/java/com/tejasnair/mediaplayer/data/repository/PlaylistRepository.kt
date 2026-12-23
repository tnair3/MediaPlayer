package com.tejasnair.mediaplayer.data.repository

import android.content.Context
import android.net.Uri
import android.util.Log
import java.io.File
import java.io.FileOutputStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import com.tejasnair.mediaplayer.data.local.dao.PlaylistDao
import com.tejasnair.mediaplayer.data.model.Playlist
import com.tejasnair.mediaplayer.data.model.PlaylistSummary
import com.tejasnair.mediaplayer.data.model.Song
import com.tejasnair.mediaplayer.data.model.summarisePlaylists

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

    suspend fun updatePlaylistArt(playlistId: String, artUri: String?) =
        playlistDao.updatePlaylistArt(playlistId, artUri)

    suspend fun deletePlaylist(playlistId: String) = playlistDao.deletePlaylist(playlistId)

    suspend fun addSongToPlaylist(songId: String, playlistId: String) =
        addSongsToPlaylist(listOf(songId), playlistId)

    /** Adds songs to the end of the playlist, in the order given. */
    suspend fun addSongsToPlaylist(songIds: List<String>, playlistId: String) =
        playlistDao.addSongsToEnd(playlistId, songIds)

    suspend fun reorderPlaylist(playlistId: String, orderedSongIds: List<String>) =
        playlistDao.reorderPlaylist(playlistId, orderedSongIds)

    suspend fun setSortByTitle(playlistId: String, sortByTitle: Boolean) =
        playlistDao.updateSortByTitle(playlistId, sortByTitle)

    suspend fun removeSongFromPlaylist(songId: String, playlistId: String) =
        playlistDao.removeSongFromPlaylist(songId, playlistId)

    fun getSongsInPlaylist(playlistId: String): Flow<List<Song>> = playlistDao.getSongsInPlaylist(playlistId)
    fun getPlaylistSongCount(playlistId: String): Flow<Int> = playlistDao.getPlaylistSongCount(playlistId)

    fun copyImageToInternalStorage(uri: Uri, playlistId: String): String? {
        return try {
            val dir = File(context.filesDir, "playlist_art").apply { mkdirs() }
            val dest = File(dir, "cover_$playlistId.jpg")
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