package com.tejasnair.mediaplayer

import com.tejasnair.mediaplayer.data.local.files.parseTrackComponent
import com.tejasnair.mediaplayer.data.local.files.sanitizeFileName
import com.tejasnair.mediaplayer.data.model.Song
import com.tejasnair.mediaplayer.ui.viewmodel.UploadProgress
import com.tejasnair.mediaplayer.ui.viewmodel.sortAlbumSongs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MediaPlayerUnitTest {

    // --- UploadProgress Tests ---

    @Test
    fun uploadProgress_zeroTotal_returnsZeroPercent() {
        val progress = UploadProgress(isUploading = false, completed = 0, total = 0)
        assertEquals(0, progress.percent)
    }

    @Test
    fun uploadProgress_partialAndFullCompletion_calculatesExpectedPercent() {
        assertEquals(0, UploadProgress(isUploading = true, completed = 0, total = 4).percent)
        assertEquals(50, UploadProgress(isUploading = true, completed = 2, total = 4).percent)
        assertEquals(33, UploadProgress(isUploading = true, completed = 1, total = 3).percent)
        assertEquals(100, UploadProgress(isUploading = false, completed = 4, total = 4).percent)
    }

    // --- Metadata Parsing & Filename Sanitization Tests ---

    @Test
    fun parseTrackComponent_handlesStandardSlashAndPaddedNumbers() {
        assertEquals(3, parseTrackComponent("3"))
        assertEquals(4, parseTrackComponent("04/12"))
        assertEquals(12, parseTrackComponent("  12 / 15 "))
    }

    @Test
    fun parseTrackComponent_invalidOrZeroOnlyStrings_returnsNull() {
        assertNull(parseTrackComponent(""))
        assertNull(parseTrackComponent("   "))
        assertNull(parseTrackComponent("00"))
        assertNull(parseTrackComponent("abc"))
    }

    @Test
    fun sanitizeFileName_replacesReservedCharactersWithUnderscore() {
        val result = sanitizeFileName(
            album = "Live: 2024/25",
            title = "Track *1? <Demo>",
            artists = "Artist|Name#1%",
            discNumber = 1,
            trackNumber = 2,
            extension = "flac"
        )
        assertEquals("Live_ 2024_25 - Track _1_ _Demo_ (Artist_Name_1_) 1.2.flac", result)
    }

    // --- Album Sorting Tests ---

    @Test
    fun sortAlbumSongs_ordersByDiscNumberThenTrackNumber() {
        val d2t1 = testSong(id = "1", disc = 2, track = 1)
        val d1t3 = testSong(id = "2", disc = 1, track = 3)
        val d1t1 = testSong(id = "3", disc = 1, track = 1)
        val d2t2 = testSong(id = "4", disc = 2, track = 2)

        val sorted = sortAlbumSongs(listOf(d2t1, d1t3, d1t1, d2t2))

        assertEquals(listOf("3", "2", "1", "4"), sorted.map { it.songId })
    }

    @Test
    fun sortAlbumSongs_emptyList_returnsEmptyList() {
        assertEquals(emptyList<Song>(), sortAlbumSongs(emptyList()))
    }

    private fun testSong(id: String, disc: Int, track: Int) = Song(
        songId = id,
        filePath = "/music/$id.mp3",
        title = "Song $id",
        artists = "Artist",
        album = "Album",
        albumArtists = "Artist",
        duration = 180_000L,
        discNumber = disc,
        trackNumber = track,
        year = "2025",
        songArtUri = null
    )
}