package com.tejasnair.mediaplayer.data.model

import androidx.room.Embedded

/** Any less than this into a side is as good as its beginning. */
private const val PART_WAY_MS = 1_000L

/** Where a vinyl plays from. [isPartWay] is false at the beginning of a side. */
data class VinylStart(
    val sideId: String,
    val sideName: String,
    val songId: String,
    val positionMs: Long,
    val isPartWay: Boolean
)

/** A vinyl with what the library shows of it. */
data class VinylSummary(
    val vinyl: Vinyl,
    val sides: List<SideSummary> = emptyList()
) {
    val durationMs: Long get() = sides.sumOf { it.durationMs }

    /** The next side with songs, going back to the first after the last. Null when there is no other. */
    fun sideAfter(sideId: String): SideSummary? = othersFrom(sideId).firstOrNull()

    /** The side before, going round to the last from the first. With only two, it is the same as the one after. */
    fun sideBefore(sideId: String): SideSummary? = othersFrom(sideId).lastOrNull()

    private fun othersFrom(sideId: String): List<SideSummary> {
        val current = sides.indexOfFirst { it.sideId == sideId }
        return (sides.drop(current + 1) + sides.take(current.coerceAtLeast(0))).filter { it.songIds.isNotEmpty() }
    }

    /** Where to play from: the place it got to last time, or the beginning. Null when it has no songs. */
    val start: VinylStart?
        get() {
            // The song may have been moved or deleted since
            val last = sides.find { it.sideId == vinyl.lastSideId && vinyl.lastSongId in it.songIds }
            if (last != null && vinyl.lastSongId != null) {
                val isPartWay = vinyl.lastSongId != last.songIds.first() || vinyl.lastPositionMs >= PART_WAY_MS
                return VinylStart(last.sideId, last.name, vinyl.lastSongId, vinyl.lastPositionMs, isPartWay)
            }
            val first = sides.firstOrNull { it.songIds.isNotEmpty() } ?: return null
            return VinylStart(first.sideId, first.name, first.songIds.first(), positionMs = 0L, isPartWay = false)
        }
}

data class SideSummary(
    val sideId: String,
    val name: String,
    /** The songs in the order they play, with how long each one is in [trackLengths]. */
    val songIds: List<String> = emptyList(),
    val trackLengths: List<Long> = emptyList()
) {
    val durationMs: Long get() = trackLengths.sum()
}

/** One track on a side. A side without songs has a single row with no song. */
data class SideTrackInfo(
    val vinylId: String,
    val vinylSideId: String,
    val sideName: String,
    val songId: String?,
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
            SideSummary(sideId, own.first().sideName, own.mapNotNull { it.songId }, own.mapNotNull { it.duration })
        })
    }
}
