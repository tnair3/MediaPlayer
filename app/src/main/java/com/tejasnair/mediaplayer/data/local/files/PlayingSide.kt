package com.tejasnair.mediaplayer.data.local.files

import android.os.Bundle
import androidx.media3.common.MediaItem

private const val EXTRA_VINYL_ID = "vinylId"
private const val EXTRA_SIDE_ID = "vinylSideId"

/**
 * The side of a vinyl being played. It is kept on each song in the player, so it is still known when
 * the app's screen has been closed, and after an undo.
 */
data class PlayingSide(val vinylId: String, val sideId: String)

/** Null for a song that wasn't played from a vinyl. */
internal val MediaItem.playingSide: PlayingSide?
    get() {
        val extras = mediaMetadata.extras ?: return null
        return PlayingSide(
            vinylId = extras.getString(EXTRA_VINYL_ID) ?: return null,
            sideId = extras.getString(EXTRA_SIDE_ID) ?: return null
        )
    }

internal fun Bundle.putPlayingSide(side: PlayingSide) {
    putString(EXTRA_VINYL_ID, side.vinylId)
    putString(EXTRA_SIDE_ID, side.sideId)
}
