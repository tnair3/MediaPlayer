package com.tejasnair.mediaplayer.data.model

import androidx.room.Entity
import androidx.room.PrimaryKey

enum class PlaybackSource { LIBRARY, FAVOURITES, ALBUM, PLAYLIST, VINYL }

/**
 * The last thing played, for "continue listening". There is only ever one row.
 * [sourceId] works like [Pin.itemId], and is null for the library and favourites.
 */
@Entity(tableName = "playbackSession")
data class PlaybackSession(
    @PrimaryKey val id: Int = SINGLE_ROW_ID,
    val source: PlaybackSource,
    val sourceId: String? = null,
    val sourceArtist: String? = null,
    val queueSongIds: String,
    val queueIndex: Int,
    val songId: String,
    val positionMs: Long,
    val dateUpdated: Long = System.currentTimeMillis()
) {
    companion object {
        const val SINGLE_ROW_ID = 0
    }
}

/** Song IDs never contain a comma, so the queue is stored as one comma-separated column. */
internal fun joinSongIds(songIds: List<String>): String = songIds.joinToString(",")

internal fun splitSongIds(column: String): List<String> = column.split(",").filter { it.isNotEmpty() }
