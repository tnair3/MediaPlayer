package com.tejasnair.mediaplayer.data.model

/** A playlist with what its row in the library shows. */
data class PlaylistSummary(
    val playlist: Playlist,
    val songCount: Int = 0,
    val durationMs: Long = 0L,
    /** Up to four covers from different albums, for playlists without a cover of their own. */
    val covers: List<String> = emptyList()
)

/** The parts of a playlist's song that its summary needs. */
data class PlaylistSongInfo(
    val playlistId: String,
    val album: String,
    val albumArtists: String,
    val songArtUri: String?,
    val duration: Long
)

/** Puts each playlist together with its [songs], which should be in the order they are played. */
internal fun summarisePlaylists(playlists: List<Playlist>, songs: List<PlaylistSongInfo>): List<PlaylistSummary> {
    val songsByPlaylist = songs.groupBy { it.playlistId }
    return playlists.map { playlist ->
        val own = songsByPlaylist[playlist.playlistId].orEmpty()
        PlaylistSummary(
            playlist = playlist,
            songCount = own.size,
            durationMs = own.sumOf { it.duration },
            // Every song has its own copy of its album's cover, so compare albums rather than files
            covers = own.filter { it.songArtUri != null }
                .distinctBy { it.album to it.albumArtists }
                .mapNotNull { it.songArtUri }
                .take(4)
        )
    }
}
