package com.tejasnair.mediaplayer.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow
import com.tejasnair.mediaplayer.data.model.FullVinylRecord
import com.tejasnair.mediaplayer.data.model.SideSong
import com.tejasnair.mediaplayer.data.model.SideTrackInfo
import com.tejasnair.mediaplayer.data.model.Song
import com.tejasnair.mediaplayer.data.model.SongToVinylSide
import com.tejasnair.mediaplayer.data.model.Vinyl
import com.tejasnair.mediaplayer.data.model.VinylDraft
import com.tejasnair.mediaplayer.data.model.VinylSide
import com.tejasnair.mediaplayer.data.model.vinylDraftOf

@Dao
interface VinylDao {

    // Returns -1 if the vinyl is already there. Replacing it would delete its sides and songs
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertVinyl(vinyl: Vinyl): Long

    @Upsert
    suspend fun upsertSides(sides: List<VinylSide>)

    // Does nothing if the song has been deleted from the library since the vinyl was opened
    @Query("""
        INSERT OR REPLACE INTO songToVinylSide (songId, vinylSideId, trackPosition)
        SELECT songId, :vinylSideId, :trackPosition FROM songs WHERE songId = :songId
    """)
    suspend fun insertSideSong(songId: String, vinylSideId: String, trackPosition: Int)

    /** Saves the whole vinyl, or none of it if anything goes wrong. */
    @Transaction
    suspend fun saveDraft(draft: VinylDraft) {
        val vinyl = Vinyl(draft.vinylId, draft.title, draft.artist, draft.cover)
        if (insertVinyl(vinyl) == -1L) {
            updateVinylDetails(draft.vinylId, draft.title, draft.artist, draft.cover)
        }
        clearVinylSongs(draft.vinylId)
        deleteOtherSides(draft.vinylId, draft.sides.map { it.sideId })
        upsertSides(draft.sideRows())
        draft.songRows().forEach { insertSideSong(it.songId, it.vinylSideId, it.trackPosition) }
        clearLostProgress(draft.vinylId)
    }

    @Transaction
    suspend fun getDraft(vinylId: String): VinylDraft? =
        getVinyl(vinylId)?.let { vinylDraftOf(it, getSides(vinylId), getSideSongs(vinylId)) }

    @Query("SELECT * FROM vinyls WHERE vinylId = :vinylId")
    suspend fun getVinyl(vinylId: String): Vinyl?

    @Query("SELECT * FROM vinylSides WHERE vinylId = :vinylId")
    suspend fun getSides(vinylId: String): List<VinylSide>

    @Query("""
        SELECT * FROM songToVinylSide
        WHERE vinylSideId IN (SELECT vinylSideId FROM vinylSides WHERE vinylId = :vinylId)
    """)
    suspend fun getSideSongs(vinylId: String): List<SongToVinylSide>

    @Transaction
    @Query("SELECT * FROM vinyls WHERE vinylId = :vinylId")
    fun getFullVinylRecordById(vinylId: String): Flow<FullVinylRecord?>

    @Query("SELECT * FROM vinyls ORDER BY dateCreated DESC")
    fun getAllVinyls(): Flow<List<Vinyl>>

    // Left joins, so sides without songs are still there
    @Query("""
        SELECT vinylSides.vinylId, vinylSides.vinylSideId, vinylSides.sideName, songs.duration
        FROM vinylSides
        LEFT JOIN songToVinylSide ON songToVinylSide.vinylSideId = vinylSides.vinylSideId
        LEFT JOIN songs ON songs.songId = songToVinylSide.songId
        ORDER BY vinylSides.vinylId, vinylSides.position, songToVinylSide.trackPosition
    """)
    fun getAllSideTracks(): Flow<List<SideTrackInfo>>

    // In the order they are played
    @Query("""
        SELECT songs.*, songToVinylSide.vinylSideId FROM songs
        INNER JOIN songToVinylSide ON songToVinylSide.songId = songs.songId
        INNER JOIN vinylSides ON vinylSides.vinylSideId = songToVinylSide.vinylSideId
        WHERE vinylSides.vinylId = :vinylId
        ORDER BY vinylSides.position, songToVinylSide.trackPosition
    """)
    fun getSongsWithSides(vinylId: String): Flow<List<SideSong>>

    @Query("DELETE FROM vinyls WHERE vinylId = :vinylId")
    suspend fun deleteVinylById(vinylId: String)

    @Query("UPDATE vinyls SET title = :title, artist = :artist, coverArtUri = :cover WHERE vinylId = :vinylId")
    suspend fun updateVinylDetails(vinylId: String, title: String, artist: String?, cover: String?)

    @Query("UPDATE vinyls SET lastSideId = :sideId, lastSongId = :songId, lastPositionMs = :positionMs WHERE vinylId = :vinylId")
    suspend fun updateVinylProgress(vinylId: String, sideId: String?, songId: String?, positionMs: Long)

    // Forgets where the vinyl got to if that song is no longer on that side
    @Query("""
        UPDATE vinyls SET lastSideId = NULL, lastSongId = NULL, lastPositionMs = 0
        WHERE vinylId = :vinylId AND lastSideId IS NOT NULL AND NOT EXISTS (
            SELECT 1 FROM songToVinylSide
            WHERE songToVinylSide.vinylSideId = vinyls.lastSideId AND songToVinylSide.songId = vinyls.lastSongId
        )
    """)
    suspend fun clearLostProgress(vinylId: String)

    @Query("DELETE FROM vinylSides WHERE vinylId = :vinylId AND vinylSideId NOT IN (:keptSideIds)")
    suspend fun deleteOtherSides(vinylId: String, keptSideIds: List<String>)

    @Query("DELETE FROM songToVinylSide WHERE vinylSideId IN (SELECT vinylSideId FROM vinylSides WHERE vinylId = :vinylId)")
    suspend fun clearVinylSongs(vinylId: String)

    @Query("""
        SELECT songs.* FROM songs
        INNER JOIN songToVinylSide ON songs.songId = songToVinylSide.songId
        WHERE songToVinylSide.vinylSideId = :vinylSideId
        ORDER BY songToVinylSide.trackPosition ASC
    """)
    fun getSongsInVinylSide(vinylSideId: String): Flow<List<Song>>
}