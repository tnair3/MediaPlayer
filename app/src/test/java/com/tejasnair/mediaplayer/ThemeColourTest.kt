package com.tejasnair.mediaplayer

import com.tejasnair.mediaplayer.data.model.AppColours
import com.tejasnair.mediaplayer.data.model.savedEnum
import com.tejasnair.mediaplayer.ui.theme.ArtSwatch
import com.tejasnair.mediaplayer.ui.theme.DEFAULT_SEED
import com.tejasnair.mediaplayer.ui.theme.GREY_SEED
import com.tejasnair.mediaplayer.ui.theme.chooseSeed
import com.tejasnair.mediaplayer.ui.theme.schemeTones
import com.tejasnair.mediaplayer.ui.theme.toArgb
import com.tejasnair.mediaplayer.ui.theme.toOklch
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs
import kotlin.math.pow

class ThemeColourTest {

    private val teal = 0xFF1FA098.toInt()
    private val white = 0xFFFFFFFF.toInt()
    private val black = 0xFF000000.toInt()
    private val grey = 0xFF777777.toInt()

    private fun channels(argb: Int) = listOf(argb shr 16 and 0xFF, argb shr 8 and 0xFF, argb and 0xFF)

    private fun luminance(argb: Int): Double {
        val (r, g, b) = channels(argb).map {
            val value = it / 255.0
            if (value <= 0.04045) value / 12.92 else ((value + 0.055) / 1.055).pow(2.4)
        }
        return 0.2126 * r + 0.7152 * g + 0.0722 * b
    }

    private fun contrast(first: Int, second: Int): Double {
        val (dark, light) = listOf(luminance(first), luminance(second)).sorted()
        return (light + 0.05) / (dark + 0.05)
    }

    @Test
    fun oklch_roundTrip_keepsTheColour() {
        listOf(DEFAULT_SEED, teal, white, black, grey).forEach { colour ->
            channels(colour).zip(channels(colour.toOklch().toArgb())).forEach { (before, after) ->
                assertTrue(abs(before - after) <= 1)
            }
        }
    }

    @Test
    fun everyHue_givesReadableText() {
        val seeds = (0 until 360 step 15).map { hue ->
            teal.toOklch().copy(hue = Math.toRadians(hue.toDouble())).toArgb()
        } + listOf(DEFAULT_SEED, GREY_SEED)

        for (seed in seeds) for (isBlack in listOf(true, false)) for (tinted in listOf(true, false)) {
            val tones = schemeTones(seed, isBlack, tinted)
            assertTrue(contrast(tones.onPrimary, tones.primary) >= 4.5)
            assertTrue(contrast(tones.onPrimaryContainer, tones.primaryContainer) >= 4.5)
            assertTrue(contrast(tones.onBackground, tones.background) >= 7.0)
            assertTrue(contrast(tones.onBackground, tones.surfaceVariant) >= 7.0)
            assertTrue(contrast(tones.onSurfaceVariant, tones.surface) >= 4.5)
            assertTrue(contrast(tones.onSurfaceVariant, tones.containerHighest) >= 4.5)
            assertTrue(contrast(tones.primary, tones.background) >= 4.5)
        }
    }

    @Test
    fun defaultPalette_usesTheExactPink() {
        assertEquals(DEFAULT_SEED, schemeTones(DEFAULT_SEED, black = false).primary)
    }

    @Test
    fun blackTheme_hasAPureBlackBackground() {
        assertEquals(black, schemeTones(teal, black = true, tinted = true).background)
    }

    @Test
    fun greySeed_givesColourlessAccents() {
        val (r, g, b) = channels(schemeTones(GREY_SEED, black = false).primary)
        assertTrue(maxOf(r, g, b) - minOf(r, g, b) <= 2)
    }

    @Test
    fun chooseSeed_prefersColourOverAMostlyWhiteCover() {
        val swatches = listOf(ArtSwatch(white, 800), ArtSwatch(teal, 150), ArtSwatch(black, 50))
        assertEquals(teal, chooseSeed(swatches))
    }

    @Test
    fun chooseSeed_ignoresSpecksOfColour() {
        assertEquals(GREY_SEED, chooseSeed(listOf(ArtSwatch(grey, 995), ArtSwatch(teal, 5))))
    }

    @Test
    fun chooseSeed_withoutColourOrPixels_givesGrey() {
        assertEquals(GREY_SEED, chooseSeed(listOf(ArtSwatch(white, 10), ArtSwatch(black, 10))))
        assertEquals(GREY_SEED, chooseSeed(emptyList()))
    }

    @Test
    fun savedEnum_unknownOrMissingName_usesTheDefault() {
        assertEquals(AppColours.REACTIVE, savedEnum("REACTIVE", AppColours.DEFAULT))
        assertEquals(AppColours.DEFAULT, savedEnum("RAINBOW", AppColours.DEFAULT))
        assertEquals(AppColours.DEFAULT, savedEnum(null, AppColours.DEFAULT))
    }
}
