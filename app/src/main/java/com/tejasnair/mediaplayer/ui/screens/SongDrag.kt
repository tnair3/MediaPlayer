package com.tejasnair.mediaplayer.ui.screens

import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import com.tejasnair.mediaplayer.data.model.VinylDraft
import kotlin.math.abs

/** How tall the rows in the vinyl editor are, in pixels. */
internal data class RowHeights(val song: Int = 0, val sideTop: Int = 0, val sideBottom: Int = 0)

/** Dragging a song to another place on a vinyl, which can be on another side. */
internal class SongDrag(private val draft: () -> VinylDraft, private val onMoved: SongDrag.(VinylDraft) -> Unit) : RowMover {

    var songId: String? = null
    var heights = RowHeights()

    override fun canMove(isDown: Boolean): Boolean = songId?.let { draft().withSongMoved(it, isDown) } != null

    override fun moveOver(offset: Float, rowHeight: Int): Boolean {
        val before = draft()
        val (after, _) = dragSong(before, songId ?: return false, offset, heights.copy(song = rowHeight))
        if (after == before) return false
        onMoved(after)
        return true
    }
}

/**
 * Moves a dragged song once it covers more than half of its next place. Between two sides it has the
 * bottom of one card and the top of the next to get past first, so that place is never off the screen.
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
        if (distance <= 0 || abs(remaining) <= distance - heights.song / 2f) break
        moved = next
        remaining += if (isDown) -distance else distance
    }
    return moved to remaining
}
