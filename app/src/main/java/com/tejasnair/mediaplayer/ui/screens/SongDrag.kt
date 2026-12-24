package com.tejasnair.mediaplayer.ui.screens

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.tejasnair.mediaplayer.data.model.VinylDraft
import kotlin.math.abs

/** How tall the rows in the vinyl editor are, in pixels. */
internal data class RowHeights(val song: Int = 0, val sideTop: Int = 0, val sideBottom: Int = 0)

/** Dragging a song to another place on a vinyl, which can be on another side. */
internal class SongDrag(private val draft: () -> VinylDraft, private val onMoved: (VinylDraft) -> Unit) {

    var songId by mutableStateOf<String?>(null)
        private set

    /** How far the dragged song sits from its place in the draft. */
    var offset by mutableFloatStateOf(0f)
        private set
    var heights = RowHeights()

    fun start(songId: String) {
        this.songId = songId
        offset = 0f
    }

    fun move(delta: Float) {
        val id = songId ?: return
        val before = draft()
        val (after, remaining) = dragSong(before, id, offset + delta, heights)
        if (after != before) onMoved(after)
        offset = remaining
    }

    fun end() {
        songId = null
        offset = 0f
    }
}

/**
 * Moves a dragged song past its neighbours once it is more than halfway over them. Between two sides
 * it has the bottom of one card and the top of the next to get past.
 * Returns the new draft, and how far the song still sits from its new place.
 */
internal fun dragSong(
    draft: VinylDraft,
    songId: String,
    offset: Float,
    heights: RowHeights
): Pair<VinylDraft, Float> {
    var moved = draft
    var remaining = offset
    while (true) {
        val isDown = remaining > 0
        val next = moved.withSongMoved(songId, isDown) ?: break
        val changesSide = next.sideOf(songId) != moved.sideOf(songId)
        val distance = if (changesSide) heights.sideTop + heights.sideBottom else heights.song
        if (distance <= 0 || abs(remaining) <= distance / 2f) break
        moved = next
        remaining += if (isDown) -distance else distance
    }
    return moved to remaining
}
