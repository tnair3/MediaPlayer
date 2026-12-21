package com.tejasnair.mediaplayer.ui.theme

import kotlin.math.atan2
import kotlin.math.cbrt
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * A colour as lightness (0 to 1), chroma (0 is grey) and hue (in radians), using the OKLCH model.
 * Equal lightness looks equally bright in any hue, so text stays readable whatever the artwork.
 */
internal data class Oklch(val lightness: Double, val chroma: Double, val hue: Double)

internal fun Int.toOklch(): Oklch {
    val r = channelToLinear(this shr 16 and 0xFF)
    val g = channelToLinear(this shr 8 and 0xFF)
    val b = channelToLinear(this and 0xFF)

    val l = cbrt(0.4122214708 * r + 0.5363325363 * g + 0.0514459929 * b)
    val m = cbrt(0.2119034982 * r + 0.6806995451 * g + 0.1073969566 * b)
    val s = cbrt(0.0883024619 * r + 0.2817188376 * g + 0.6299787005 * b)

    val a = 1.9779984951 * l - 2.4285922050 * m + 0.4505937099 * s
    val bb = 0.0259040371 * l + 0.7827717662 * m - 0.8086757660 * s
    return Oklch(
        lightness = 0.2104542553 * l + 0.7936177850 * m - 0.0040720468 * s,
        chroma = hypot(a, bb),
        hue = atan2(bb, a)
    )
}

/** Converts to an opaque ARGB colour, lowering the chroma until the screen can show it. */
internal fun Oklch.toArgb(): Int {
    var current = chroma
    repeat(40) {
        val rgb = toLinearRgb(current)
        if (rgb.all { it in -0.0001..1.0001 }) return rgb.toArgb()
        current *= 0.92
    }
    return toLinearRgb(0.0).toArgb()
}

private fun Oklch.toLinearRgb(chroma: Double): DoubleArray {
    val a = chroma * cos(hue)
    val b = chroma * sin(hue)
    val l = (lightness + 0.3963377774 * a + 0.2158037573 * b).pow(3)
    val m = (lightness - 0.1055613458 * a - 0.0638541728 * b).pow(3)
    val s = (lightness - 0.0894841775 * a - 1.2914855480 * b).pow(3)
    return doubleArrayOf(
        4.0767416621 * l - 3.3077115913 * m + 0.2309699292 * s,
        -1.2684380046 * l + 2.6097574011 * m - 0.3413193965 * s,
        -0.0041960863 * l - 0.7034186147 * m + 1.7076147010 * s
    )
}

private fun DoubleArray.toArgb(): Int {
    val (r, g, b) = map { linear ->
        val value = linear.coerceIn(0.0, 1.0)
        val encoded = if (value <= 0.0031308) value * 12.92 else 1.055 * value.pow(1 / 2.4) - 0.055
        (encoded * 255).roundToInt()
    }
    return (0xFF shl 24) or (r shl 16) or (g shl 8) or b
}

private fun channelToLinear(channel: Int): Double {
    val value = channel / 255.0
    return if (value <= 0.04045) value / 12.92 else ((value + 0.055) / 1.055).pow(2.4)
}
