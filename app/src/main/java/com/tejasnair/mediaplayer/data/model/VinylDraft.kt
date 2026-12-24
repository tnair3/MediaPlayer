package com.tejasnair.mediaplayer.data.model

import java.util.UUID

/** Everything about a vinyl that can be edited, held together so it can all be saved at once. */
data class VinylDraft(
    val vinylId: String = UUID.randomUUID().toString(),
    val title: String,
    val artist: String? = null,
    // Either a file the app already has, or a picture that was just picked
    val cover: String? = null,
    val sides: List<SideDraft> = listOf(SideDraft(name = "Side A"))
) {
    private val songIds: Set<String> get() = sides.flatMapTo(mutableSetOf()) { it.songIds }

    fun withNewSide(): VinylDraft = copy(sides = sides + SideDraft(name = nextSideName(sides.map { it.name })))

    fun withoutSide(sideId: String): VinylDraft = copy(sides = sides.filter { it.sideId != sideId })

    /** Renames sides by their ID. Sides left out or given a blank name keep the one they have. */
    fun withSideNames(names: Map<String, String>): VinylDraft = copy(sides = sides.map { side ->
        side.copy(name = names[side.sideId]?.trim().orEmpty().ifEmpty { side.name })
    })

    /** Adds songs to the end of a side. A vinyl only has each song once, so any it already has are skipped. */
    fun withSongs(sideId: String, added: List<String>): VinylDraft {
        val new = added.distinct() - songIds
        return changeSide(sideId) { it + new }
    }

    fun withoutSong(sideId: String, songId: String): VinylDraft = changeSide(sideId) { it - songId }

    /** Puts a side's songs in the given order. Any that are left out go to the end, so none are lost. */
    fun withOrder(sideId: String, order: List<String>): VinylDraft {
        val places = order.withIndex().associate { (index, songId) -> songId to index }
        return changeSide(sideId) { songs -> songs.sortedBy { places[it] ?: Int.MAX_VALUE } }
    }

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
)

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
