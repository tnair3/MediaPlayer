package com.tejasnair.mediaplayer

import com.tejasnair.mediaplayer.data.model.SideDraft
import com.tejasnair.mediaplayer.data.model.Vinyl
import com.tejasnair.mediaplayer.data.model.VinylDraft
import com.tejasnair.mediaplayer.data.model.nextSideName
import com.tejasnair.mediaplayer.data.model.vinylDraftOf
import org.junit.Assert.assertEquals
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
    fun reordering_neverLosesOrAddsSongs() {
        assertEquals(listOf("3", "1", "2"), draft.withOrder("a", listOf("3", "1", "2")).sides[0].songIds)
        assertEquals(listOf("3", "1", "2"), draft.withOrder("a", listOf("3", "9")).sides[0].songIds)
    }

    @Test
    fun blankSideNames_keepTheOldOne() {
        val renamed = draft.withSideNames(mapOf("a" to "  Sunset ", "b" to " "))
        assertEquals(listOf("Sunset", "Side B"), renamed.sides.map { it.name })
    }

    @Test
    fun newSides_neverRepeatAName() {
        assertEquals("Side C", nextSideName(listOf("Side A", "Side B")))
        assertEquals("Side D", nextSideName(listOf("Side A", "Side C")))
        assertEquals("Side 27", nextSideName(('A'..'Z').map { "side $it" }))
        assertEquals("Side C", draft.withNewSide().sides.last().name)
    }
}
