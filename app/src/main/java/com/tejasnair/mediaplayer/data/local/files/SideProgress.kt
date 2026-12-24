package com.tejasnair.mediaplayer.data.local.files

import androidx.annotation.OptIn
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi

/** Keeps note of where each vinyl got to, so it can be continued later. */
@OptIn(UnstableApi::class)
internal class SideProgress(
    private val player: Player,
    private val onProgress: (side: PlayingSide, songId: String, positionMs: Long) -> Unit,
    private val onFinished: (side: PlayingSide) -> Unit
) : Player.Listener {

    // From the end of a side until something plays again. Clearing the queue then isn't progress
    private var hasFinished = false

    override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
        save(mediaItem, player.currentPosition)
    }

    override fun onIsPlayingChanged(isPlaying: Boolean) {
        if (!isPlaying && !hasFinished && player.playbackState != Player.STATE_ENDED) {
            save(player.currentMediaItem, player.currentPosition)
        }
    }

    override fun onPositionDiscontinuity(
        oldPosition: Player.PositionInfo,
        newPosition: Player.PositionInfo,
        reason: Int
    ) {
        if (hasFinished) return
        val isSameSide = oldPosition.mediaItem?.playingSide == newPosition.mediaItem?.playingSide
        if (!isSameSide) save(oldPosition.mediaItem, oldPosition.positionMs)
        else if (reason == Player.DISCONTINUITY_REASON_SEEK) save(newPosition.mediaItem, newPosition.positionMs)
    }

    override fun onPlaybackStateChanged(playbackState: Int) {
        if (playbackState == Player.STATE_ENDED) {
            hasFinished = true
            player.currentMediaItem?.playingSide?.let(onFinished)
        }
        if (playbackState == Player.STATE_READY) hasFinished = false
    }

    private fun save(item: MediaItem?, positionMs: Long) {
        val side = item?.playingSide ?: return
        onProgress(side, item.mediaId, positionMs.coerceAtLeast(0L))
    }
}
