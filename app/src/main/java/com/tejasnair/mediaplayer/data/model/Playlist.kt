package com.tejasnair.mediaplayer.data.model

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey
import java.util.UUID

@Entity(tableName = "playlists")
data class Playlist(
    @PrimaryKey val playlistId: String = UUID.randomUUID().toString(),
    val playlistName: String,
    val playlistArtUri: String?,
    @ColumnInfo(defaultValue = "0") val sortByTitle: Boolean = false // custom order when false
)