package com.tejasnair.mediaplayer.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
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

private class Held<T>(var value: T)

/**
 * [value], or what it last was while [isCurrent] is false. When playback is dismissed, this keeps the
 * player as it was until it has finished closing.
 */
@Composable
internal fun <T> holdWhileClosing(isCurrent: Boolean, value: T): T {
    val held = remember { Held(value) }
    if (isCurrent) held.value = value
    return held.value
}
