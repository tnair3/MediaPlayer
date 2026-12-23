package com.tejasnair.mediaplayer

import com.tejasnair.mediaplayer.data.local.files.CoverGlow
import com.tejasnair.mediaplayer.data.local.files.GLOW_COVER_SIZE
import com.tejasnair.mediaplayer.data.local.files.GLOW_SIZE
import com.tejasnair.mediaplayer.data.local.files.glowPixels
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class CoverGlowTest {

    @get:Rule
    val folder = TemporaryFolder()

    private val red = 0xFFFF0000.toInt()
    private val blue = 0xFF0000FF.toInt()

    private fun glowOf(colourAt: (x: Int) -> Int) =
        glowPixels(IntArray(GLOW_COVER_SIZE * GLOW_COVER_SIZE) { colourAt(it % GLOW_COVER_SIZE) })

    private fun alpha(pixel: Int) = pixel ushr 24

    @Test
    fun glow_isStrongInTheMiddleAndClearAtTheEdges() {
        val glow = glowOf { red }
        assertTrue(alpha(glow[GLOW_SIZE / 2 * GLOW_SIZE + GLOW_SIZE / 2]) > 230)
        for (i in 0 until GLOW_SIZE) {
            assertEquals(0, alpha(glow[i]))
            assertEquals(0, alpha(glow[i * GLOW_SIZE]))
            assertEquals(0, alpha(glow[i * GLOW_SIZE + GLOW_SIZE - 1]))
            assertEquals(0, alpha(glow[(GLOW_SIZE - 1) * GLOW_SIZE + i]))
        }
    }

    @Test
    fun glow_doesNotDarkenAsItFades() {
        glowOf { red }.filter { alpha(it) > 0 }.forEach { assertEquals(0xFF0000, it and 0xFFFFFF) }
    }

    @Test
    fun glow_keepsColoursOnTheirOwnSide() {
        val glow = glowOf { x -> if (x < GLOW_COVER_SIZE / 2) red else blue }
        val row = GLOW_SIZE / 2 * GLOW_SIZE
        val left = glow[row + 18]
        val right = glow[row + GLOW_SIZE - 19]
        assertTrue((left shr 16 and 0xFF) > (left and 0xFF))
        assertTrue((right and 0xFF) > (right shr 16 and 0xFF))
    }

    @Test
    fun deletingACover_deletesItsGlowAndNothingElse() {
        val cover = folder.newFile("art_1.jpg")
        val other = folder.newFile("art_12.jpg")
        val glow = CoverGlow.fileFor(cover.path).apply { writeText("glow") }

        CoverGlow.deleteCover(cover.path)

        assertEquals("art_1_glow.png", glow.name)
        assertFalse(cover.exists())
        assertFalse(glow.exists())
        assertTrue(File(other.path).exists())
    }
}
