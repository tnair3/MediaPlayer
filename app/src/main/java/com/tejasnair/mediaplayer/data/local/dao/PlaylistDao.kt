package com.tejasnair.mediaplayer.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow
import com.tejasnair.mediaplayer.data.model.Playlist
import com.tejasnair.mediaplayer.data.model.PlaylistSongInfo
import com.tejasnair.mediaplayer.data.model.Song
import com.tejasnair.mediaplayer.data.model.SongToPlaylist

@Dao
interface PlaylistDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPlaylist(playlist: Playlist)

    @Query("UPDATE playlists SET playlistName = :newName WHERE playlistId = :playlistId")
    suspend fun updatePlaylistName(playlistId: String, newName: String)

    @Query("UPDATE playlists SET playlistArtUri = :artUri WHERE playlistId = :playlistId")
    suspend fun updatePlaylistArt(playlistId: String, artUri: String?)

    @Query("DELETE FROM playlists WHERE playlistId = :playlistId")
    suspend fun deletePlaylist(playlistId: String)

    @Query("SELECT * FROM playlists ORDER BY playlistName ASC")
    fun getAllPlaylists(): Flow<List<Playlist>>

    @Query("UPDATE playlists SET sortByTitle = :sortByTitle WHERE playlistId = :playlistId")
    suspend fun updateSortByTitle(playlistId: String, sortByTitle: Boolean)

    // Songs already in the playlist are skipped, and keep their place
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertPlaylistSongs(crossRefs: List<SongToPlaylist>)

    @Query("SELECT COALESCE(MAX(position) + 1, 0) FROM songToPlaylist WHERE playlistId = :playlistId")
    suspend fun getNextPosition(playlistId: String): Int

    @Transaction
    suspend fun addSongsToEnd(playlistId: String, songIds: List<String>) {
        val start = getNextPosition(playlistId)
        insertPlaylistSongs(songIds.mapIndexed { index, songId -> SongToPlaylist(songId, playlistId, start + index) })
    }

    @Query("UPDATE songToPlaylist SET position = :position WHERE songId = :songId AND playlistId = :playlistId")
    suspend fun updateSongPosition(playlistId: String, songId: String, position: Int)

    @Transaction
    suspend fun reorderPlaylist(playlistId: String, orderedSongIds: List<String>) {
        orderedSongIds.forEachIndexed { index, songId -> updateSongPosition(playlistId, songId, index) }
    }

    @Query("SELECT * FROM songToPlaylist WHERE songId = :songId AND playlistId = :playlistId")
    suspend fun getPlaylistEntry(songId: String, playlistId: String): SongToPlaylist?

    @Query("DELETE FROM songToPlaylist WHERE songId = :songId AND playlistId = :playlistId")
    suspend fun removeSongFromPlaylist(songId: String, playlistId: String)

    @Query("DELETE FROM songToPlaylist WHERE playlistId = :playlistId")
    suspend fun clearPlaylistSongs(playlistId: String)

    @Query("""
        SELECT songToPlaylist.playlistId, songs.album, songs.albumArtists, songs.songArtUri, songs.duration
        FROM songToPlaylist
        INNER JOIN songs ON songs.songId = songToPlaylist.songId
        INNER JOIN playlists ON playlists.playlistId = songToPlaylist.playlistId
        ORDER BY
            songToPlaylist.playlistId,
            CASE WHEN playlists.sortByTitle = 1 THEN LOWER(songs.title) END ASC,
            songToPlaylist.position ASC
    """)
    fun getAllPlaylistSongInfo(): Flow<List<PlaylistSongInfo>>

    @Query("SELECT COUNT(*) FROM songToPlaylist WHERE playlistId = :playlistId")
    fun getPlaylistSongCount(playlistId: String): Flow<Int>

    @Query("""
        SELECT songs.* FROM songs 
        INNER JOIN songToPlaylist ON songs.songId = songToPlaylist.songId
        INNER JOIN playlists ON playlists.playlistId = songToPlaylist.playlistId
        WHERE songToPlaylist.playlistId = :playlistId
        ORDER BY
            CASE WHEN playlists.sortByTitle = 1 THEN LOWER(songs.title) END ASC,
            songToPlaylist.position ASC
    """)
    fun getSongsInPlaylist(playlistId: String): Flow<List<Song>>
}