package com.tejasnair.mediaplayer

import com.tejasnair.mediaplayer.data.model.SideTrackInfo
import com.tejasnair.mediaplayer.data.model.Vinyl
import com.tejasnair.mediaplayer.data.model.VinylStart
import com.tejasnair.mediaplayer.data.model.summariseVinyls
import com.tejasnair.mediaplayer.ui.components.NowPlaying
import com.tejasnair.mediaplayer.ui.components.nowPlaying
import com.tejasnair.mediaplayer.ui.screens.playLabel
import com.tejasnair.mediaplayer.ui.screens.trackLabel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class VinylSummaryTest {

    private val drives = Vinyl("drives", "Late Drives", artist = null, coverArtUri = null)
    private val blank = Vinyl("blank", "Blank", artist = null, coverArtUri = null)

    private fun track(side: String, duration: Long?, vinyl: String = "drives", song: String = "$side$duration") =
        SideTrackInfo(vinyl, "$vinyl-$side", "Side $side", song.takeIf { duration != null }, duration)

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
        assertEquals("Side B", first.start?.sideName)
        assertNull(second.start)
        assertEquals(0L, second.durationMs)
    }

    @Test
    fun vinyls_continueWhereTheyGotTo() {
        val tracks = listOf(track("A", 1, song = "1"), track("A", 1, song = "2"), track("B", 1, song = "3"))
        fun start(side: String?, song: String?, position: Long = 0L) = summariseVinyls(
            listOf(drives.copy(lastSideId = side?.let { "drives-$it" }, lastSongId = song, lastPositionMs = position)),
            tracks
        ).single().start!!

        assertEquals(VinylStart("drives-A", "Side A", "1", 0L, isPartWay = false), start(null, null))
        assertEquals(VinylStart("drives-A", "Side A", "2", 9_000L, isPartWay = true), start("A", "2", 9_000L))
        assertEquals(VinylStart("drives-B", "Side B", "3", 0L, isPartWay = false), start("B", "3"))
        assertEquals("Side A", start("B", "deleted", 9_000L).sideName)
    }

    @Test
    fun flipping_goesRoundAndSkipsEmptySides() {
        val tracks = listOf(track("A", 1), track("B", null), track("C", 1), track("A", 1, vinyl = "blank"))
        val (three, one) = summariseVinyls(listOf(drives, blank), tracks)
        assertEquals("Side C", three.sideAfter("drives-A")?.name)
        assertEquals("Side A", three.sideAfter("drives-C")?.name)
        assertNull(one.sideAfter("blank-A"))
    }

    @Test
    fun flippingBack_goesTheOtherWay() {
        val tracks = listOf("A", "B", "C", "D").map { track(it, 1) }
        val vinyl = summariseVinyls(listOf(drives), tracks).single()
        assertEquals("Side B", vinyl.sideBefore("drives-C")?.name)
        assertEquals("Side D", vinyl.sideBefore("drives-A")?.name)

        val two = summariseVinyls(listOf(drives), tracks.take(2)).single()
        assertEquals(two.sideAfter("drives-A"), two.sideBefore("drives-A"))
    }

    @Test
    fun miniPlayer_showsTheVinylAndItsSide() {
        val vinyl = summariseVinyls(listOf(drives), listOf(track("A", 1), track("B", 1))).single()
        assertEquals(NowPlaying("Late Drives", "Side B", null), nowPlaying(null, vinyl, "drives-B"))
        assertNull(nowPlaying(null, null, null))
    }

    @Test
    fun bigButton_saysWhatItWillDo() {
        assertEquals("Play Side B", playLabel("Side B", isOnTurntable = false, isPlaying = true, isPartWay = false))
        assertEquals("Continue Side A", playLabel("Side A", isOnTurntable = false, isPlaying = false, isPartWay = true))
        assertEquals("Continue Side A", playLabel("Side A", isOnTurntable = true, isPlaying = false, isPartWay = false))
        assertEquals("Playing Side A", playLabel("Side A", isOnTurntable = true, isPlaying = true, isPartWay = false))
    }

    @Test
    fun tracks_areLabelledByTheirSide() {
        assertEquals("A1", trackLabel(sideIndex = 0, trackIndex = 0))
        assertEquals("C12", trackLabel(sideIndex = 2, trackIndex = 11))
        assertEquals("4", trackLabel(sideIndex = 26, trackIndex = 3))
    }
}
