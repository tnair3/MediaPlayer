package com.tejasnair.mediaplayer.data.model
import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey
import java.util.UUID

@Entity(tableName = "vinyls")
data class Vinyl(
    @PrimaryKey val vinylId: String = UUID.randomUUID().toString(),
    val title: String,
    val artist: String?,
    val coverArtUri: String?,
    val dateCreated: Long = System.currentTimeMillis(),

    // Where playback stopped, so a side can be continued. Null when there is nothing to continue
    val lastSideId: String? = null,
    val lastSongId: String? = null,
    @ColumnInfo(defaultValue = "0") val lastPositionMs: Long = 0L
)