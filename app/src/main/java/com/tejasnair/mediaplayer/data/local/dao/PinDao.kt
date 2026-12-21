package com.tejasnair.mediaplayer.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import com.tejasnair.mediaplayer.data.model.Pin
import com.tejasnair.mediaplayer.data.model.PinType
import kotlinx.coroutines.flow.Flow

@Dao
interface PinDao {

    // Pins whose item has been deleted are left out
    @Query("""
        SELECT * FROM pins
        WHERE (type = 'SONG' AND EXISTS (SELECT 1 FROM songs WHERE songs.songId = pins.itemId))
        OR (type = 'ALBUM' AND EXISTS (SELECT 1 FROM songs WHERE songs.album = pins.itemId AND songs.albumArtists = pins.albumArtist))
        OR (type = 'PLAYLIST' AND EXISTS (SELECT 1 FROM playlists WHERE playlists.playlistId = pins.itemId))
        OR (type = 'VINYL' AND EXISTS (SELECT 1 FROM vinyls WHERE vinyls.vinylId = pins.itemId))
        ORDER BY position ASC
    """)
    fun getPins(): Flow<List<Pin>>

    @Query("SELECT EXISTS (SELECT 1 FROM pins WHERE type = :type AND itemId = :itemId AND albumArtist = :albumArtist)")
    fun isPinned(type: PinType, itemId: String, albumArtist: String): Flow<Boolean>

    @Query("SELECT COALESCE(MAX(position) + 1, 0) FROM pins")
    suspend fun getNextPosition(): Int

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertPin(pin: Pin)

    @Query("DELETE FROM pins WHERE type = :type AND itemId = :itemId AND albumArtist = :albumArtist")
    suspend fun deletePin(type: PinType, itemId: String, albumArtist: String): Int

    @Query("UPDATE pins SET position = :position WHERE type = :type AND itemId = :itemId AND albumArtist = :albumArtist")
    suspend fun updatePosition(type: PinType, itemId: String, albumArtist: String, position: Int)

    /** Removes the pin if it is there, or adds it to the end if it is not. */
    @Transaction
    suspend fun togglePin(type: PinType, itemId: String, albumArtist: String) {
        if (deletePin(type, itemId, albumArtist) == 0) {
            insertPin(Pin(type, itemId, albumArtist, position = getNextPosition()))
        }
    }

    @Transaction
    suspend fun reorderPins(orderedPins: List<Pin>) {
        orderedPins.forEachIndexed { index, pin -> updatePosition(pin.type, pin.itemId, pin.albumArtist, index) }
    }
}
