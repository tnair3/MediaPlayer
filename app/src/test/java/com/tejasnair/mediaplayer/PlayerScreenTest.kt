package com.tejasnair.mediaplayer

import com.tejasnair.mediaplayer.ui.components.seekFraction
import com.tejasnair.mediaplayer.ui.screens.audioDetailsLabel
import com.tejasnair.mediaplayer.ui.screens.audioFormatLabel
import com.tejasnair.mediaplayer.ui.screens.sampleRateLabel
import org.junit.Assert.assertEquals
import org.junit.Test

class PlayerScreenTest {

    @Test
    fun seekFraction_followsTheFinger_andStaysOnTheBar() {
        assertEquals(0.25f, seekFraction(x = 100f, width = 400), 0.0001f)
        assertEquals(0f, seekFraction(x = -30f, width = 400), 0f)
        assertEquals(1f, seekFraction(x = 450f, width = 400), 0f)
        assertEquals(0f, seekFraction(x = 10f, width = 0), 0f)
    }

    @Test
    fun audioFormatLabel_isTheLowercaseFileType() {
        assertEquals("flac", audioFormatLabel("/music/Harbour Lights.FLAC"))
        assertEquals("mp3", audioFormatLabel("/music/a.b/song.mp3"))
        assertEquals("", audioFormatLabel("/music/no-extension"))
        assertEquals("", audioFormatLabel(null))
    }

    @Test
    fun sampleRateLabel_dropsTrailingZeros() {
        assertEquals("44.1 kHz", sampleRateLabel(44_100))
        assertEquals("48 kHz", sampleRateLabel(48_000))
        assertEquals("22.05 kHz", sampleRateLabel(22_050))
        assertEquals(null, sampleRateLabel(0))
        assertEquals(null, sampleRateLabel(null))
    }

    @Test
    fun audioDetailsLabel_showsWhatIsKnown() {
        assertEquals("flac · 44.1 kHz", audioDetailsLabel("/music/a.flac", 44_100))
        assertEquals("flac", audioDetailsLabel("/music/a.flac", null))
        assertEquals("48 kHz", audioDetailsLabel("/music/a", 48_000))
        assertEquals("", audioDetailsLabel(null, null))
    }
}
