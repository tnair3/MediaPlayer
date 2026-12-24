package com.tejasnair.mediaplayer.ui.components

import com.tejasnair.mediaplayer.data.model.Song
import com.tejasnair.mediaplayer.data.model.VinylSummary

/** What the mini player shows. */
data class NowPlaying(val title: String, val detail: String, val cover: String?)

/** The [vinyl] and the side of it that is playing, or [song] when it isn't from a vinyl. */
internal fun nowPlaying(song: Song?, vinyl: VinylSummary?, sideId: String?): NowPlaying? = when {
    vinyl != null -> NowPlaying(
        title = vinyl.vinyl.title,
        detail = vinyl.sides.find { it.sideId == sideId }?.name.orEmpty(),
        cover = vinyl.vinyl.coverArtUri ?: song?.songArtUri
    )
    song != null -> NowPlaying(song.title, song.artists, song.songArtUri)
    else -> null
}
