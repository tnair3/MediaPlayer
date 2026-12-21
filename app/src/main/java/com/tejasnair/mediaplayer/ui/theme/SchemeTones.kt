package com.tejasnair.mediaplayer.ui.theme

import kotlin.math.sqrt

/** Default pink and for favourites whatever the theme. */
internal const val DEFAULT_SEED: Int = 0xFFF472B6.toInt()

/** A seed with no colour in it, which gives a greyscale palette. */
internal const val GREY_SEED: Int = 0xFF808080.toInt()

/** Below this, a colour looks grey and has no hue worth using. */
private const val GREY_CHROMA = 0.03

/** One palette built from a single seed colour, as ARGB values. */
internal data class SchemeTones(
    val primary: Int,
    val onPrimary: Int,
    val primaryContainer: Int,
    val onPrimaryContainer: Int,
    val secondary: Int,
    val onSecondary: Int,
    val secondaryContainer: Int,
    val onSecondaryContainer: Int,
    val background: Int,
    val onBackground: Int,
    val surface: Int,
    val surfaceVariant: Int,
    val onSurfaceVariant: Int,
    val containerLowest: Int,
    val containerLow: Int,
    val container: Int,
    val containerHigh: Int,
    val containerHighest: Int,
    val outline: Int,
    val outlineVariant: Int
)

/**
 * Builds a palette from [seed].
 * [black] gives a pure black background. [tinted] colours the background too, for the player.
 */
internal fun schemeTones(seed: Int, black: Boolean, tinted: Boolean = false): SchemeTones {
    val source = seed.toOklch()
    val isGrey = source.chroma < GREY_CHROMA
    val accentChroma = if (isGrey) 0.0 else source.chroma.coerceIn(0.09, 0.16)
    val neutralChroma = when {
        isGrey -> 0.0
        tinted -> 0.035
        else -> 0.007
    }

    fun accent(lightness: Double, share: Double = 1.0) =
        Oklch(lightness, accentChroma * share, source.hue).toArgb()

    fun neutral(lightness: Double, share: Double = 1.0) =
        Oklch(lightness, neutralChroma * share, source.hue).toArgb()

    // Black keeps its cards close to the background, because outlines separate them instead
    val lift = if (black) 0.0 else if (tinted) 0.05 else 0.03

    return SchemeTones(
        primary = if (seed == DEFAULT_SEED) DEFAULT_SEED else accent(0.78),
        onPrimary = accent(0.22, 0.45),
        primaryContainer = accent(0.31, 0.4),
        onPrimaryContainer = accent(0.94, 0.3),
        secondary = accent(0.84, 0.65),
        onSecondary = accent(0.22, 0.4),
        secondaryContainer = accent(0.29, 0.28),
        onSecondaryContainer = accent(0.92, 0.25),
        background = if (black) 0xFF000000.toInt() else neutral(if (tinted) 0.19 else 0.141),
        onBackground = neutral(0.98, 0.5),
        surface = neutral(0.165 + lift),
        surfaceVariant = neutral(0.25 + lift),
        onSurfaceVariant = neutral(0.76),
        containerLowest = neutral(0.12 + lift),
        containerLow = neutral(0.17 + lift),
        container = neutral(0.195 + lift),
        containerHigh = neutral(0.225 + lift),
        containerHighest = neutral(0.26 + lift),
        outline = neutral(0.50),
        outlineVariant = neutral(0.32)
    )
}

internal data class ArtSwatch(val argb: Int, val population: Int)

/**
 * Picks the colour that best represents a cover: strong colours win, but only if there is enough
 * of them to notice. Covers with no real colour give [GREY_SEED].
 */
internal fun chooseSeed(swatches: List<ArtSwatch>): Int {
    val total = swatches.sumOf { it.population.toLong() }
    if (total <= 0L) return GREY_SEED

    return swatches
        .map { swatch -> Triple(swatch.argb, swatch.argb.toOklch(), swatch.population / total.toDouble()) }
        .filter { (_, colour, share) ->
            colour.chroma >= GREY_CHROMA + 0.01 && colour.lightness in 0.2..0.96 && share >= 0.02
        }
        .maxByOrNull { (_, colour, share) -> colour.chroma * sqrt(share) }
        ?.first
        ?: GREY_SEED
}
