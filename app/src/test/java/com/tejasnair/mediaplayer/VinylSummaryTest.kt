package com.tejasnair.mediaplayer

import com.tejasnair.mediaplayer.data.model.SideTrackInfo
import com.tejasnair.mediaplayer.data.model.Vinyl
import com.tejasnair.mediaplayer.data.model.summariseVinyls
import com.tejasnair.mediaplayer.ui.screens.trackLabel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class VinylSummaryTest {

    private val drives = Vinyl("drives", "Late Drives", artist = null, coverArtUri = null)
    private val blank = Vinyl("blank", "Blank", artist = null, coverArtUri = null)

    private fun track(side: String, duration: Long?, vinyl: String = "drives") =
        SideTrackInfo(vinyl, vinylSideId = "$vinyl-$side", sideName = "Side $side", duration = duration)

    @Test
    fun sides_keepTheirOrderAndTracks() {
        val tracks = listOf(track("B", 200), track("B", 100), track("A", 50), track("A", 70, vinyl = "blank"))
        val summary = summariseVinyls(listOf(drives), tracks).single()

        assertEquals(listOf("Side B", "Side A"), summary.sides.map { it.name })
        assertEquals(listOf(200L, 100L), summary.sides[0].trackLengths)
        assertEquals(350L, summary.durationMs)
    }

    @Test
    fun emptySides_areShownButNeverPlayFirst() {
        val (first, second) = summariseVinyls(
            listOf(drives, blank),
            listOf(track("A", null), track("B", 100), track("A", null, vinyl = "blank"))
        )
        assertEquals(2, first.sides.size)
        assertEquals("Side B", first.firstSide?.name)
        assertNull(second.firstSide)
        assertEquals(0L, second.durationMs)
    }

    @Test
    fun tracks_areLabelledByTheirSide() {
        assertEquals("A1", trackLabel(sideIndex = 0, trackIndex = 0))
        assertEquals("C12", trackLabel(sideIndex = 2, trackIndex = 11))
        assertEquals("4", trackLabel(sideIndex = 26, trackIndex = 3))
    }
}
