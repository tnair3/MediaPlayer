package com.tejasnair.mediaplayer.data.model

import java.io.Serializable
import java.util.UUID

/**
 * Everything about a vinyl that can be edited, held together so it can all be saved at once.
 * Serializable, so the editor can keep unsaved changes while the app is in the background.
 */
data class VinylDraft(
    val vinylId: String = UUID.randomUUID().toString(),
    val title: String,
    val artist: String? = null,
    // Either a file the app already has, or a picture that was just picked
    val cover: String? = null,
    val sides: List<SideDraft> = listOf(SideDraft(name = "Side A"))
) : Serializable {
    val hasPickedCover: Boolean get() = cover?.startsWith("content:") == true

    private val songIds: Set<String> get() = sides.flatMapTo(mutableSetOf()) { it.songIds }

    fun withNewSide(): VinylDraft = copy(sides = sides + SideDraft(name = nextSideName(sides.map { it.name })))

    fun withoutSide(sideId: String): VinylDraft = copy(sides = sides.filter { it.sideId != sideId })

    fun withSideName(sideId: String, name: String): VinylDraft =
        copy(sides = sides.map { if (it.sideId == sideId) it.copy(name = name) else it })

    /** Adds songs to the end of a side. A vinyl only has each song once, so any it already has are skipped. */
    fun withSongs(sideId: String, added: List<String>): VinylDraft {
        val new = added.distinct() - songIds
        return changeSide(sideId) { it + new }
    }

    fun withoutSong(sideId: String, songId: String): VinylDraft = changeSide(sideId) { it - songId }

    /** The next side with songs on it, or null after the last one. */
    fun sideAfter(sideId: String): SideDraft? =
        sides.dropWhile { it.sideId != sideId }.drop(1).firstOrNull { it.songIds.isNotEmpty() }

    /** Which side a song is on, counting from 0, or -1 if it isn't on the vinyl. */
    fun sideOf(songId: String): Int = sides.indexOfFirst { songId in it.songIds }

    /**
     * Moves a song one place down or up. Past the end of its side, that is the start or end of the
     * next one. Null if it has nowhere to go.
     */
    fun withSongMoved(songId: String, isDown: Boolean): VinylDraft? {
        val step = if (isDown) 1 else -1
        val from = sideOf(songId)
        val side = sides.getOrNull(from) ?: return null
        val place = side.songIds.indexOf(songId)
        if (place + step in side.songIds.indices) {
            return changeSide(side.sideId) { it.toMutableList().apply { add(place + step, removeAt(place)) } }
        }
        val next = sides.getOrNull(from + step) ?: return null
        return changeSide(side.sideId) { it - songId }
            .changeSide(next.sideId) { if (isDown) listOf(songId) + it else it + songId }
    }

    /** Without spaces around names, and with a name for every side. */
    fun tidied(): VinylDraft = copy(
        title = title.trim(),
        artist = artist?.trim()?.ifEmpty { null },
        sides = sides.mapIndexed { index, side ->
            side.copy(name = side.name.trim().ifEmpty { nextSideName(sides.take(index).map { it.name }) })
        }
    )

    private fun changeSide(sideId: String, change: (List<String>) -> List<String>): VinylDraft =
        copy(sides = sides.map { if (it.sideId == sideId) it.copy(songIds = change(it.songIds)) else it })

    // --- DATABASE ROWS ---

    fun sideRows(): List<VinylSide> = sides.mapIndexed { index, side ->
        VinylSide(vinylSideId = side.sideId, vinylId = vinylId, position = index, sideName = side.name)
    }

    fun songRows(): List<SongToVinylSide> = sides.flatMap { side ->
        side.songIds.mapIndexed { index, songId -> SongToVinylSide(songId, side.sideId, trackPosition = index) }
    }
}

data class SideDraft(
    val sideId: String = UUID.randomUUID().toString(),
    val name: String,
    val songIds: List<String> = emptyList()
) : Serializable

/** Turns a saved vinyl into a draft, whatever order its rows come in. */
fun vinylDraftOf(vinyl: Vinyl, sides: List<VinylSide>, songs: List<SongToVinylSide>): VinylDraft {
    val songsBySide = songs.sortedBy { it.trackPosition }.groupBy { it.vinylSideId }
    return VinylDraft(
        vinylId = vinyl.vinylId,
        title = vinyl.title,
        artist = vinyl.artist,
        cover = vinyl.coverArtUri,
        sides = sides.sortedBy { it.position }.map { side ->
            SideDraft(side.vinylSideId, side.sideName, songsBySide[side.vinylSideId].orEmpty().map { it.songId })
        }
    )
}

/** Side C after A and B. Skips names already in use, and carries on with numbers after Z. */
internal fun nextSideName(names: List<String>): String =
    generateSequence(names.size) { it + 1 }
        .map { index -> if (index < 26) "Side ${'A' + index}" else "Side ${index + 1}" }
        .first { name -> names.none { it.equals(name, ignoreCase = true) } }
