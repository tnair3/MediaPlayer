package com.tejasnair.mediaplayer

import com.tejasnair.mediaplayer.data.model.SideDraft
import com.tejasnair.mediaplayer.data.model.Vinyl
import com.tejasnair.mediaplayer.data.model.VinylDraft
import com.tejasnair.mediaplayer.data.model.nextSideName
import com.tejasnair.mediaplayer.data.model.vinylDraftOf
import com.tejasnair.mediaplayer.ui.screens.RowHeights
import com.tejasnair.mediaplayer.ui.screens.dragSong
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.ObjectInputStream
import java.io.ObjectOutputStream
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class VinylDraftTest {

    private val draft = VinylDraft(
        vinylId = "vinyl",
        title = "Late Drives",
        sides = listOf(
            SideDraft("a", "Side A", listOf("1", "2", "3")),
            SideDraft("b", "Side B", listOf("4"))
        )
    )

    private fun songsOn(draft: VinylDraft) = draft.sides.map { it.songIds }

    @Test
    fun rows_turnBackIntoTheSameDraft() {
        val vinyl = Vinyl("vinyl", "Late Drives", artist = null, coverArtUri = null)
        assertEquals(draft, vinylDraftOf(vinyl, draft.sideRows().reversed(), draft.songRows().reversed()))
    }

    @Test
    fun songs_areOnlyAddedOnce() {
        val added = draft.withSongs("b", listOf("5", "1", "5", "4", "6"))
        assertEquals(listOf(listOf("1", "2", "3"), listOf("4", "5", "6")), songsOn(added))
    }

    @Test
    fun removing_onlyChangesItsOwnSide() {
        assertEquals(listOf(listOf("1", "3"), listOf("4")), songsOn(draft.withoutSong("a", "2")))
        assertEquals(listOf(listOf("1", "2", "3")), songsOn(draft.withoutSide("b")))
    }

    @Test
    fun moving_goesOnToTheNextSide() {
        val down = draft.withSongMoved("3", isDown = true)!!
        assertEquals(listOf(listOf("1", "2"), listOf("3", "4")), songsOn(down))
        assertEquals(draft, down.withSongMoved("3", isDown = false))
        assertEquals(listOf("2", "1", "3"), songsOn(draft.withSongMoved("1", isDown = true)!!)[0])
        assertNull(draft.withSongMoved("1", isDown = false))
        assertNull(draft.withSongMoved("4", isDown = true))
    }

    @Test
    fun dragging_passesRowsOnceHalfwayOver() {
        val heights = RowHeights(song = 60, sideTop = 56, sideBottom = 84)
        assertEquals(draft to 30f, dragSong(draft, "2", 30f, heights))

        val (oneDown, left) = dragSong(draft, "2", 40f, heights)
        assertEquals(listOf("1", "3", "2"), songsOn(oneDown)[0])
        assertEquals(-20f, left)

        // From the end of side A, side B is 140 away
        assertEquals(draft to 100f, dragSong(draft, "3", 100f, heights))
        val (nextSide, rest) = dragSong(draft, "3", 120f, heights)
        assertEquals(listOf(listOf("1", "2"), listOf("3", "4")), songsOn(nextSide))
        assertEquals(-20f, rest)
        assertEquals(draft to 0f, dragSong(nextSide, "3", rest - 120f, heights))
    }

    @Test
    fun dragging_stopsAtTheEndsOfTheVinyl() {
        val heights = RowHeights(song = 60, sideTop = 56, sideBottom = 84)
        val (top, _) = dragSong(draft, "4", -5000f, heights)
        assertEquals(listOf(listOf("4", "1", "2", "3"), listOf()), songsOn(top))
        val (bottom, _) = dragSong(draft, "1", 5000f, heights)
        assertEquals(listOf(listOf("2", "3"), listOf("4", "1")), songsOn(bottom))
    }

    @Test
    fun flipping_skipsEmptySides() {
        val vinyl = draft.copy(sides = draft.sides + SideDraft("c", "Side C") + SideDraft("d", "Side D", listOf("5")))
        assertEquals("b", vinyl.sideAfter("a")?.sideId)
        assertEquals("d", vinyl.sideAfter("b")?.sideId)
        assertNull(vinyl.sideAfter("d"))
        assertNull(vinyl.sideAfter("deleted"))
    }

    @Test
    fun tidying_trimsNamesAndFillsInBlankOnes() {
        val messy = draft.copy(title = " Late Drives ", artist = "  ").withSideName("a", " Sunset ").withSideName("b", " ")
        assertEquals(draft.withSideName("a", "Sunset"), messy.tidied())
    }

    @Test
    fun unsavedChanges_surviveTheAppBeingClosed() {
        val bytes = ByteArrayOutputStream().also { ObjectOutputStream(it).writeObject(draft.withNewSide()) }
        val restored = ObjectInputStream(ByteArrayInputStream(bytes.toByteArray())).readObject() as VinylDraft
        assertEquals("Side C", restored.sides.last().name)
        assertEquals(draft, restored.withoutSide(restored.sides.last().sideId))
    }

    @Test
    fun newSides_neverRepeatAName() {
        assertEquals("Side C", nextSideName(listOf("Side A", "Side B")))
        assertEquals("Side D", nextSideName(listOf("Side A", "Side C")))
        assertEquals("Side 27", nextSideName(('A'..'Z').map { "side $it" }))
        assertEquals("Side C", draft.withNewSide().sides.last().name)
    }
}
