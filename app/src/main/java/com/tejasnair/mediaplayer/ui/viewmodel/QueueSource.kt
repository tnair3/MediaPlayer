package com.tejasnair.mediaplayer.ui.viewmodel

import com.tejasnair.mediaplayer.data.local.files.PlayingSide
import com.tejasnair.mediaplayer.data.model.PlaybackSession
import com.tejasnair.mediaplayer.data.model.PlaybackSource
import com.tejasnair.mediaplayer.data.model.joinSongIds

/** Where a queue was started from, so "continue listening" can say what it is. */
data class QueueSource(
    val type: PlaybackSource,
    val id: String? = null,
    val artist: String? = null,
    val sideId: String? = null
) {
    /** The side being played, for a vinyl. */
    val side: PlayingSide? get() = if (id != null && sideId != null) PlayingSide(id, sideId) else null

    companion object {
        val Library = QueueSource(PlaybackSource.LIBRARY)
        val Favourites = QueueSource(PlaybackSource.FAVOURITES)
        fun album(name: String, artist: String) = QueueSource(PlaybackSource.ALBUM, name, artist)
        fun playlist(playlistId: String) = QueueSource(PlaybackSource.PLAYLIST, playlistId)
        fun vinyl(vinylId: String, sideId: String) = QueueSource(PlaybackSource.VINYL, vinylId, sideId = sideId)
    }
}

/** What to save for the queue as it is now, or null when there is nothing to save. */
internal fun sessionFor(
    source: QueueSource,
    queueSongIds: List<String>,
    index: Int,
    positionMs: Long,
    now: Long
): PlaybackSession? {
    val songId = queueSongIds.getOrNull(index) ?: return null
    return PlaybackSession(
        source = source.type,
        sourceId = source.id,
        sourceArtist = source.artist,
        queueSongIds = joinSongIds(queueSongIds),
        queueIndex = index,
        songId = songId,
        positionMs = positionMs.coerceAtLeast(0L),
        dateUpdated = now
    )
}
