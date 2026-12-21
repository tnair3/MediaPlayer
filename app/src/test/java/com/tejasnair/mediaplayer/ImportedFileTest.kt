package com.tejasnair.mediaplayer

import com.tejasnair.mediaplayer.data.local.files.placeImportedFile
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class ImportedFileTest {

    @get:Rule
    val folder = TemporaryFolder()

    private fun file(name: String, content: String) = File(folder.root, name).apply { writeText(content) }

    @Test
    fun duplicateUpload_keepsTheOriginalAudio() {
        val original = file("Album - Song.mp3", "original")
        val temp = file("temp_1.mp3", "new copy")

        val result = placeImportedFile(temp, desired = original, existingFile = original)

        assertNull(result)
        assertEquals("original", original.readText())
        assertFalse(temp.exists())
    }

    @Test
    fun newSong_isMovedToItsFinalName() {
        val temp = file("temp_1.mp3", "new")
        val desired = File(folder.root, "Album - Song.mp3")

        assertEquals(desired, placeImportedFile(temp, desired, existingFile = null))
        assertEquals("new", desired.readText())
        assertFalse(temp.exists())
    }

    @Test
    fun differentSongWithTheSameFileName_getsANumberedName() {
        val other = file("Album - Song.mp3", "other")
        val temp = file("temp_1.mp3", "new")

        val result = placeImportedFile(temp, desired = other, existingFile = null)

        assertEquals("Album - Song (2).mp3", result?.name)
        assertEquals("other", other.readText())
        assertEquals("new", result?.readText())
    }

    @Test
    fun listedSongWithMissingAudio_isRestored() {
        val missing = File(folder.root, "Album - Song.mp3")
        val temp = file("temp_1.mp3", "new copy")

        val result = placeImportedFile(temp, desired = missing, existingFile = missing)

        assertEquals(missing, result)
        assertTrue(missing.exists())
    }
}
