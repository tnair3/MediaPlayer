package com.tejasnair.mediaplayer.data.model

import androidx.room.Entity

enum class PinType { SONG, ALBUM, PLAYLIST, VINYL }

/**
 * Something pinned to Home. [itemId] is the item's ID, except for albums, which have no ID:
 * they use the album name with [albumArtist].
 */
@Entity(
    tableName = "pins",
    primaryKeys = ["type", "itemId", "albumArtist"]
)
data class Pin(
    val type: PinType,
    val itemId: String,
    val albumArtist: String = "",
    val position: Int,
    val datePinned: Long = System.currentTimeMillis()
)
