package com.tejasnair.mediaplayer.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.tejasnair.mediaplayer.R

// Song names, buttons and longer text
private val Sora = FontFamily(
    Font(resId = R.font.sora_regular, weight = FontWeight.Normal),
    Font(resId = R.font.sora_medium, weight = FontWeight.Medium),
    Font(resId = R.font.sora_semibold, weight = FontWeight.SemiBold)
)

// Titles
private val Comfortaa = FontFamily(
    Font(resId = R.font.comfortaa_semibold, weight = FontWeight.SemiBold),
    Font(resId = R.font.comfortaa_bold, weight = FontWeight.Bold)
)

// Paths, artists, times and labels
private val JetBrainsMono = FontFamily(
    Font(resId = R.font.jetbrains_mono_regular, weight = FontWeight.Normal),
    Font(resId = R.font.jetbrains_mono_medium, weight = FontWeight.Medium),
    Font(resId = R.font.jetbrains_mono_semibold, weight = FontWeight.SemiBold)
)

private fun title(size: Int, lineHeight: Int) = TextStyle(
    fontFamily = Comfortaa,
    fontWeight = FontWeight.SemiBold,
    fontSize = size.sp,
    lineHeight = lineHeight.sp
)

private fun text(size: Int, lineHeight: Int, weight: FontWeight = FontWeight.Normal) = TextStyle(
    fontFamily = Sora,
    fontWeight = weight,
    fontSize = size.sp,
    lineHeight = lineHeight.sp
)

private fun mono(size: Int, lineHeight: Int, weight: FontWeight = FontWeight.Normal) = TextStyle(
    fontFamily = JetBrainsMono,
    fontWeight = weight,
    fontSize = size.sp,
    lineHeight = lineHeight.sp
)

val Typography = Typography(
    displayLarge = title(size = 48, lineHeight = 56),
    displayMedium = title(size = 42, lineHeight = 50),
    displaySmall = title(size = 38, lineHeight = 46),
    headlineLarge = title(size = 34, lineHeight = 42),
    headlineMedium = title(size = 29, lineHeight = 36),
    headlineSmall = title(size = 25, lineHeight = 32),
    titleLarge = title(size = 26, lineHeight = 32),
    titleMedium = title(size = 21, lineHeight = 28),
    titleSmall = text(size = 13, lineHeight = 18, weight = FontWeight.Medium),
    bodyLarge = text(size = 16, lineHeight = 23),
    bodyMedium = text(size = 14, lineHeight = 20),
    bodySmall = mono(size = 12, lineHeight = 17),
    labelLarge = text(size = 14, lineHeight = 20, weight = FontWeight.Medium),
    labelMedium = mono(size = 12, lineHeight = 17),
    labelSmall = mono(size = 11, lineHeight = 15)
)
