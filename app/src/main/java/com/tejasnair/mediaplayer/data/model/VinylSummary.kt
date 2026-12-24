package com.tejasnair.mediaplayer.data.model

import androidx.room.Embedded

/** A vinyl with what the library shows of it. */
data class VinylSummary(
    val vinyl: Vinyl,
    val sides: List<SideSummary> = emptyList()
) {
    val durationMs: Long get() = sides.sumOf { it.durationMs }

    /** The side that plays first. Null when the vinyl has no songs. */
    val firstSide: SideSummary? get() = sides.firstOrNull { it.trackLengths.isNotEmpty() }
}

data class SideSummary(
    val sideId: String,
    val name: String,
    /** How long each track is, in the order they play. */
    val trackLengths: List<Long> = emptyList()
) {
    val durationMs: Long get() = trackLengths.sum()
}

/** One track on a side. A side without songs has a single row with no [duration]. */
data class SideTrackInfo(
    val vinylId: String,
    val vinylSideId: String,
    val sideName: String,
    val duration: Long?
)

/** A song together with the side it is on. */
data class SideSong(
    @Embedded val song: Song,
    val vinylSideId: String
)

/** Puts each vinyl together with its [tracks], which should be in the order they are played. */
internal fun summariseVinyls(vinyls: List<Vinyl>, tracks: List<SideTrackInfo>): List<VinylSummary> {
    val tracksByVinyl = tracks.groupBy { it.vinylId }
    return vinyls.map { vinyl ->
        val sides = tracksByVinyl[vinyl.vinylId].orEmpty().groupBy { it.vinylSideId }
        VinylSummary(vinyl, sides.map { (sideId, own) ->
            SideSummary(sideId, own.first().sideName, own.mapNotNull { it.duration })
        })
    }
}
