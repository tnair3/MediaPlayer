package com.tejasnair.mediaplayer.ui.viewmodel

import android.app.Application
import android.content.ComponentName
import android.net.Uri
import android.os.Bundle
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import androidx.core.net.toUri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.common.Timeline
import androidx.media3.session.MediaBrowser
import androidx.media3.session.SessionToken
import com.google.common.util.concurrent.ListenableFuture
import com.tejasnair.mediaplayer.data.local.database.MusicDatabase
import com.tejasnair.mediaplayer.data.local.files.PlaybackService
import com.tejasnair.mediaplayer.data.local.files.PlayingSide
import com.tejasnair.mediaplayer.data.local.files.playingSide
import com.tejasnair.mediaplayer.data.local.files.putPlayingSide
import com.tejasnair.mediaplayer.data.model.Song
import com.tejasnair.mediaplayer.data.repository.PlaybackSessionRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.File
import kotlin.time.Duration.Companion.milliseconds

private const val EXTRA_QUEUE_ENTRY_ID = "queueEntryId"

/** A song taken out of the queue, kept so it can go back in the same place. */
private class RemovedSong(val item: MediaItem, val index: Int)

/** How long a record takes to turn over before its other side plays. */
internal const val FLIP_MILLIS = 850L

/** A side of a vinyl that is about to play, once the record has been turned over. */
class Flip(val songs: List<Song>, val source: QueueSource, val isBack: Boolean)

/** Everything needed to bring back a queue that was just cleared. */
private class DismissedQueue(
    val items: List<MediaItem>,
    val index: Int,
    val positionMs: Long,
    val durationMs: Long,
    val wasPlaying: Boolean,
    val repeatMode: Int,
    val isShuffleOn: Boolean,
    val originalOrder: List<String>,
    val source: QueueSource
)

class PlaybackViewModel(application: Application) : AndroidViewModel(application) {

    // Browser Access

    private var browserFuture: ListenableFuture<MediaBrowser>? = null

    // Unwraps the future only when it's done — null safe throughout
    private val browser: MediaBrowser?
        get() = if (browserFuture?.isDone == true) browserFuture?.get() else null

    // Playback State

    var currentSongId by mutableStateOf<String?>(null)
        private set

    var isPlaying by mutableStateOf(false)
    var currentPosition by mutableLongStateOf(0L)
    var duration by mutableLongStateOf(0L)

    var repeatMode by mutableIntStateOf(Player.REPEAT_MODE_OFF)
        private set

    var isShuffleOn by mutableStateOf(false)
        private set

    // Queue State

    var currentQueue by mutableStateOf<List<QueueEntry>>(emptyList())
        private set

    // Position of the current song in currentQueue, or -1 when the queue is empty
    var currentQueueIndex by mutableIntStateOf(-1)
        private set

    /** The side of a vinyl in the queue, which plays in order with nothing skipped, moved or added. */
    var playingSide by mutableStateOf<PlayingSide?>(null)
        private set

    /** Whether the queue has played to its end. */
    var hasFinished by mutableStateOf(false)
        private set

    /** Set while the record is being turned over. */
    var flippingTo by mutableStateOf<Flip?>(null)
        private set
    private var flipJob: Job? = null

    val canSkip: Boolean get() = playingSide == null

    /** A finished side can be replaced by adding songs, but not one that is still playing. */
    val canAddToQueue: Boolean get() = playingSide == null || hasFinished

    /** Whether a vinyl is playing, or paused part way. */
    fun isOnTurntable(vinylId: String): Boolean = playingSide?.vinylId == vinylId && !hasFinished

    // Entry IDs in their unshuffled order, kept while shuffle is on so it can be undone
    private var originalOrder: List<String> = emptyList()

    // The queue cleared last, until it is restored, forgotten or replaced by a new one
    private var dismissedQueue by mutableStateOf<DismissedQueue?>(null)

    val canUndoDismiss: Boolean get() = dismissedQueue != null

    // The song removed from the queue last, until it is put back or forgotten
    private var removedSong by mutableStateOf<RemovedSong?>(null)

    val canUndoRemove: Boolean get() = removedSong != null

    // Where the current queue came from, saved with it for continue listening
    private var queueSource = QueueSource.Library

    private val sessions = PlaybackSessionRepository(
        MusicDatabase.getDatabase(application).playbackSessionDao()
    )

    // Init

    private var timerJob: Job? = null

    init {
        val sessionToken = SessionToken(
            application,
            ComponentName(application, PlaybackService::class.java)
        )
        browserFuture = MediaBrowser.Builder(application, sessionToken).buildAsync()
        browserFuture?.addListener({
            setupPlayerListener()
            startProgressUpdater()
        }, ContextCompat.getMainExecutor(application))
    }

    // Player Listener

    private fun setupPlayerListener() {
        browser?.addListener(object : Player.Listener {
            override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                currentPosition = browser?.currentPosition ?: 0L
                currentSongId = mediaItem?.mediaId
                updateQueue()
                saveSession()
            }

            override fun onIsPlayingChanged(isPlayingNow: Boolean) {
                isPlaying = isPlayingNow
                if (!isPlayingNow) saveSession()
            }

            override fun onPlaybackStateChanged(state: Int) {
                if (state == Player.STATE_ENDED) {
                    currentPosition = duration
                    isPlaying = false
                    hasFinished = true
                }
                if (state == Player.STATE_READY) {
                    hasFinished = false
                    duration = browser?.duration?.coerceAtLeast(0L) ?: 0L
                }
            }

            override fun onRepeatModeChanged(mode: Int) {
                repeatMode = mode
            }

            override fun onTimelineChanged(timeline: Timeline, reason: Int) {
                updateQueue()
            }
        })
        showExistingPlayback()
    }

    // Music can already be playing if the app's screen was closed and opened again
    private fun showExistingPlayback() {
        val player = browser ?: return
        val item = player.currentMediaItem ?: return
        currentSongId = item.mediaId
        isPlaying = player.isPlaying
        currentPosition = player.currentPosition
        duration = player.duration.coerceAtLeast(0L)
        repeatMode = player.repeatMode
        hasFinished = player.playbackState == Player.STATE_ENDED
        updateQueue()
        playingSide?.let { queueSource = QueueSource.vinyl(it.vinylId, it.sideId) }
    }

    // Core Playback Controls

    /** Plays [playlist] from [positionMs] into [selectedSong]. [source] says where the songs came from. */
    fun playSong(
        selectedSong: Song,
        playlist: List<Song>? = null,
        source: QueueSource = QueueSource.Library,
        positionMs: Long = 0L
    ) {
        cancelFlip()
        // Always reset shuffle when starting a new queue
        isShuffleOn = false
        originalOrder = emptyList()
        hasFinished = false
        browser?.shuffleModeEnabled = false
        dismissedQueue = null
        removedSong = null
        queueSource = source

        currentSongId = selectedSong.songId

        val player = browser ?: return
        // Before the songs, as it can't be changed once a vinyl is in the queue
        repeatMode = Player.REPEAT_MODE_OFF
        player.repeatMode = repeatMode

        val songs = if (playlist.isNullOrEmpty()) listOf(selectedSong) else playlist
        val startIndex = songs.indexOfFirst { it.songId == selectedSong.songId }.coerceAtLeast(0)
        player.setMediaItems(songs.map { it.toMediaItem(side = source.side) }, startIndex, positionMs)
        player.prepare()
        player.play()
    }

    /** Lifts the needle, turns the record over and plays [songs] from the start. [isBack] turns it the other way. */
    fun flipTo(songs: List<Song>, source: QueueSource, isBack: Boolean = false) {
        if (songs.isEmpty()) return
        cancelFlip()
        browser?.pause()
        flippingTo = Flip(songs, source, isBack)
        // Here rather than on the page, so the new side still plays if the player is closed part way
        flipJob = viewModelScope.launch {
            delay(FLIP_MILLIS.milliseconds)
            finishFlip()
        }
    }

    private fun finishFlip() {
        val flip = flippingTo ?: return
        playSong(flip.songs.first(), flip.songs, flip.source)
    }

    private fun cancelFlip() {
        flippingTo = null
        flipJob?.cancel()
        flipJob = null
    }

    fun togglePlayPause() {
        val player = browser ?: return
        // Nothing plays while the record turns over, so this can only mean play the new side now
        if (flippingTo != null) return finishFlip()
        if (player.isPlaying) {
            player.pause()
            return
        }
        // A finished song ignores play until it is moved back to its start
        if (player.playbackState == Player.STATE_ENDED) {
            // A side starts again from its first song
            if (playingSide != null) player.seekTo(0, 0L) else player.seekToDefaultPosition()
            currentPosition = 0L
        }
        player.play()
    }

    fun resume() {
        if (browser?.isPlaying == false) togglePlayPause()
    }

    fun seekTo(position: Long) {
        browser?.seekTo(position)
        currentPosition = position
    }

    fun incrementSong(incrementVal: Int) {
        val newPosition = currentPosition + incrementVal
        browser?.seekTo(newPosition)
        currentPosition = newPosition
    }

    /** Stops playback and clears the queue. [undoDismiss] can bring it back. */
    fun dismissQueue() {
        cancelFlip()
        removedSong = null
        val player = browser
        if (player != null && player.mediaItemCount > 0) {
            dismissedQueue = DismissedQueue(
                items = (0 until player.mediaItemCount).map { player.getMediaItemAt(it) },
                index = player.currentMediaItemIndex,
                positionMs = player.currentPosition,
                durationMs = duration,
                wasPlaying = player.isPlaying,
                repeatMode = repeatMode,
                isShuffleOn = isShuffleOn,
                originalOrder = originalOrder,
                source = queueSource
            )
        }

        browser?.stop()
        browser?.clearMediaItems()
        currentSongId = null
        currentQueue = emptyList()
        currentQueueIndex = -1
        playingSide = null
        hasFinished = false
        isShuffleOn = false
        originalOrder = emptyList()
    }

    /** Puts the cleared queue back at the same song and position, playing only if it was before. */
    fun undoDismiss() {
        val player = browser ?: return
        val dismissed = dismissedQueue ?: return
        dismissedQueue = null

        val items = dismissed.items.map { it.withFile() }
        player.setMediaItems(items, dismissed.index, dismissed.positionMs)
        player.repeatMode = dismissed.repeatMode
        player.prepare()
        if (dismissed.wasPlaying) player.play()

        currentSongId = items[dismissed.index].mediaId
        currentPosition = dismissed.positionMs
        duration = dismissed.durationMs
        repeatMode = dismissed.repeatMode
        isShuffleOn = dismissed.isShuffleOn
        originalOrder = dismissed.originalOrder
        queueSource = dismissed.source
        updateQueue()
        saveSession()
    }

    fun forgetDismissedQueue() {
        dismissedQueue = null
    }

    // Navigation

    fun skipToNext() {
        if (canSkip) browser?.seekToNext()
    }

    fun skipToPrevious() {
        if (canSkip) browser?.seekToPrevious()
    }

    fun skipToPreviousForce() {
        val player = browser?.takeIf { canSkip } ?: return
        if (player.hasPreviousMediaItem()) player.seekToPreviousMediaItem()
        else player.seekTo(0L)
    }

    fun playFromQueue(index: Int) {
        if (index !in currentQueue.indices) return
        cancelFlip()
        browser?.seekTo(index, 0L)
        currentPosition = 0L
        browser?.play()
    }

    /** Pauses while a side is wound along. Returns whether [endWinding] should play again. */
    fun startWinding(): Boolean {
        val playsAfter = isPlaying || hasFinished
        browser?.pause()
        return playsAfter
    }

    /** Puts the needle down at a place on the side that is playing. */
    fun endWinding(index: Int, positionMs: Long, play: Boolean) {
        if (flippingTo != null || index !in currentQueue.indices) return
        browser?.seekTo(index, positionMs)
        currentPosition = positionMs
        hasFinished = false
        if (play) {
            browser?.play()
            isPlaying = true // The player says so a moment later, which would make the buttons flicker
        }
    }

    // Repeat & Shuffle

    fun toggleRepeatMode() {
        if (!canSkip) return
        val nextMode = when (repeatMode) {
            Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ALL
            Player.REPEAT_MODE_ALL -> Player.REPEAT_MODE_ONE
            else -> Player.REPEAT_MODE_OFF
        }
        browser?.repeatMode = nextMode
        repeatMode = nextMode
    }

    /**
     * Shuffles or restores the upcoming songs only. The queue itself is reordered, so the
     * player's own shuffle mode stays off. Otherwise it would play in a different, hidden order.
     */
    fun toggleShuffle() {
        val player = browser?.takeIf { canSkip } ?: return
        player.shuffleModeEnabled = false
        updateQueue()

        if (!isShuffleOn) {
            originalOrder = currentQueue.map { it.entryId }
            applyQueueOrder(shuffleUpcoming(currentQueue, currentQueueIndex), player)
            isShuffleOn = true
        } else {
            applyQueueOrder(restoreUpcoming(currentQueue, currentQueueIndex, originalOrder), player)
            originalOrder = emptyList()
            isShuffleOn = false
        }
    }

    // Queue Management

    fun addToQueue(songToAdd: Song) = addAlbumToQueue(listOf(songToAdd))

    fun addAlbumToQueue(songs: List<Song>) {
        val player = browser ?: return
        if (songs.isEmpty() || !canAddToQueue) return
        prepareIfQueueEmpty(player)

        val entries = songs.map { QueueEntry(it.songId) }
        if (isShuffleOn) originalOrder = originalOrder + entries.map { it.entryId }
        player.addMediaItems(songs.zip(entries) { song, entry -> song.toMediaItem(entry) })
        updateQueue()
    }

    fun addToNext(song: Song) {
        val player = browser?.takeIf { canAddToQueue } ?: return
        prepareIfQueueEmpty(player)

        val entry = QueueEntry(song.songId)
        if (isShuffleOn) {
            // Keep it straight after the current song if shuffle is turned off later
            val currentId = currentQueue.getOrNull(currentQueueIndex)?.entryId
            val position = originalOrder.indexOf(currentId) + 1
            originalOrder = originalOrder.toMutableList().apply { add(position, entry.entryId) }
        }
        val nextIndex = (player.currentMediaItemIndex + 1).coerceAtMost(player.mediaItemCount)
        player.addMediaItem(nextIndex, song.toMediaItem(entry))
        updateQueue()
    }

    /** Takes a song out of the queue. The song playing now cannot be removed. [undoRemove] puts it back. */
    fun removeFromQueue(index: Int) {
        val player = browser ?: return
        if (!canSkip || index !in currentQueue.indices || index == currentQueueIndex) return
        removedSong = RemovedSong(player.getMediaItemAt(index), index)
        player.removeMediaItem(index)
        updateQueue()
    }

    fun undoRemove() {
        val player = browser ?: return
        val removed = removedSong ?: return
        removedSong = null
        player.addMediaItem(removed.index.coerceAtMost(player.mediaItemCount), removed.item.withFile())
        updateQueue()
    }

    fun forgetRemovedSong() {
        removedSong = null
    }

    fun moveQueueItem(fromIndex: Int, toIndex: Int) {
        if (!canSkip || fromIndex !in currentQueue.indices || toIndex !in currentQueue.indices) return
        browser?.moveMediaItem(fromIndex, toIndex)
        updateQueue()
    }

    // Internal Helpers

    private fun prepareIfQueueEmpty(player: MediaBrowser) {
        // A side that has finished makes way for a new queue
        if (playingSide != null) {
            player.stop()
            player.clearMediaItems()
            updateQueue()
        }
        if (player.mediaItemCount > 0) return
        dismissedQueue = null
        queueSource = QueueSource.Library
        repeatMode = Player.REPEAT_MODE_OFF
        player.repeatMode = repeatMode
        player.prepare()
    }

    /**
     * Puts the queue into the order of [target], which has to keep the current song where it is.
     *
     * This replaces everything that changes in one go. Each change to the queue sends all of it to
     * the app and to Android again, so moving a long queue's songs one by one can freeze the phone.
     */
    private fun applyQueueOrder(target: List<QueueEntry>, player: MediaBrowser) {
        val changed = changedRange(currentQueue, target) ?: return
        val places = currentQueue.withIndex().associate { (index, entry) -> entry.entryId to index }
        val items = target.slice(changed).map { entry ->
            player.getMediaItemAt(places.getValue(entry.entryId)).withFile()
        }
        player.replaceMediaItems(changed.first, changed.last + 1, items)
        updateQueue()
    }

    private fun updateQueue() {
        val player = browser ?: return
        currentQueue = (0 until player.mediaItemCount).map { index ->
            val item = player.getMediaItemAt(index)
            QueueEntry(
                songId = item.mediaId,
                entryId = item.mediaMetadata.extras?.getString(EXTRA_QUEUE_ENTRY_ID)
                    ?: "${item.mediaId}#$index"
            )
        }
        currentQueueIndex = if (currentQueue.isEmpty()) -1 else player.currentMediaItemIndex
        playingSide = if (currentQueue.isEmpty()) null else player.currentMediaItem?.playingSide
    }

    /** Saves the queue and position, for continue listening. Called on pause and song change. */
    private fun saveSession() {
        val player = browser ?: return
        val session = sessionFor(
            source = queueSource,
            queueSongIds = currentQueue.map { it.songId },
            index = currentQueueIndex,
            positionMs = player.currentPosition,
            now = System.currentTimeMillis()
        ) ?: return
        viewModelScope.launch(Dispatchers.IO) { sessions.saveSession(session) }
    }

    private fun startProgressUpdater() {
        timerJob?.cancel()
        timerJob = viewModelScope.launch {
            while (isActive) {
                browser?.let {
                    if (it.isPlaying) {
                        currentPosition = it.currentPosition
                        duration = it.duration.coerceAtLeast(0L)
                    }
                }
                delay(1000.milliseconds)
            }
        }
    }

    // The player hands items back without their file, but the request still says where it is
    private fun MediaItem.withFile(): MediaItem = buildUpon().setUri(requestMetadata.mediaUri).build()

    private fun Song.toMediaItem(entry: QueueEntry = QueueEntry(songId), side: PlayingSide? = null): MediaItem {
        val file = Uri.fromFile(File(this.filePath))
        return MediaItem.Builder()
            .setMediaId(this.songId)
            .setUri(file)
            .setRequestMetadata(MediaItem.RequestMetadata.Builder().setMediaUri(file).build())
            .setMediaMetadata(
                MediaMetadata.Builder()
                    .setTitle(this.title)
                    .setArtist(this.artists)
                    .setArtworkUri(this.songArtUri?.toUri())
                    .setExtras(Bundle().apply {
                        putString(EXTRA_QUEUE_ENTRY_ID, entry.entryId)
                        if (side != null) putPlayingSide(side)
                    })
                    .build()
            )
            .build()
    }

    override fun onCleared() {
        browserFuture?.let { MediaBrowser.releaseFuture(it) }
    }
}