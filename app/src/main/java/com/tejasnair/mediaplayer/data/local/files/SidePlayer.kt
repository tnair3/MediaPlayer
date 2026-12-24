package com.tejasnair.mediaplayer.data.local.files

import androidx.annotation.OptIn
import androidx.media3.common.ForwardingPlayer
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi

/** What can't be done while a vinyl plays, as a record has no buttons for it. */
private val notOnVinyl = intArrayOf(
    Player.COMMAND_SEEK_TO_NEXT,
    Player.COMMAND_SEEK_TO_NEXT_MEDIA_ITEM,
    Player.COMMAND_SEEK_TO_PREVIOUS,
    Player.COMMAND_SEEK_TO_PREVIOUS_MEDIA_ITEM,
    Player.COMMAND_SET_SHUFFLE_MODE,
    Player.COMMAND_SET_REPEAT_MODE
)

/**
 * A player that doesn't skip, shuffle or loop while it plays a side of a vinyl. The notification, lock
 * screen, headphones and car all go through here, so it is the same everywhere.
 */
@OptIn(UnstableApi::class)
internal class SidePlayer(player: Player) : ForwardingPlayer(player) {

    private val isOnVinyl: Boolean get() = currentMediaItem?.playingSide != null

    private val listeners = mutableSetOf<Player.Listener>()

    /** Tells everyone which buttons to show. The player inside only knows about its own commands. */
    private val commandUpdater = object : Player.Listener {
        private var wasOnVinyl = false

        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            if (isOnVinyl == wasOnVinyl) return
            wasOnVinyl = isOnVinyl
            if (isOnVinyl) setRepeatMode(Player.REPEAT_MODE_OFF)
            update()
        }

        override fun onAvailableCommandsChanged(availableCommands: Player.Commands) {
            if (isOnVinyl) update()
        }

        private fun update() = listeners.toList().forEach { it.onAvailableCommandsChanged(getAvailableCommands()) }
    }

    override fun addListener(listener: Player.Listener) {
        super.addListener(listener)
        listeners += listener
        // It has to come last, to correct what the others were just told
        super.removeListener(commandUpdater)
        super.addListener(commandUpdater)
    }

    override fun removeListener(listener: Player.Listener) {
        super.removeListener(listener)
        listeners -= listener
    }

    override fun getAvailableCommands(): Player.Commands {
        val commands = super.getAvailableCommands()
        return if (isOnVinyl) commands.buildUpon().removeAll(*notOnVinyl).build() else commands
    }

    override fun isCommandAvailable(command: Int): Boolean = getAvailableCommands().contains(command)

    override fun seekToNext() {
        if (!isOnVinyl) super.seekToNext()
    }

    override fun seekToNextMediaItem() {
        if (!isOnVinyl) super.seekToNextMediaItem()
    }

    override fun seekToPrevious() {
        if (!isOnVinyl) super.seekToPrevious()
    }

    override fun seekToPreviousMediaItem() {
        if (!isOnVinyl) super.seekToPreviousMediaItem()
    }

    override fun setShuffleModeEnabled(shuffleModeEnabled: Boolean) {
        if (!isOnVinyl) super.setShuffleModeEnabled(shuffleModeEnabled)
    }

    override fun setRepeatMode(repeatMode: Int) {
        // Turning it off is fine, and happens whenever a new queue starts
        if (!isOnVinyl || repeatMode == Player.REPEAT_MODE_OFF) super.setRepeatMode(repeatMode)
    }

    /** Playing after the end starts the whole side again, rather than its last song. */
    override fun seekToDefaultPosition() {
        if (isOnVinyl && playbackState == Player.STATE_ENDED) seekTo(0, 0L) else super.seekToDefaultPosition()
    }
}
