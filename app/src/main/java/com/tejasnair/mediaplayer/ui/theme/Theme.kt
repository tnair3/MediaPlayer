package com.tejasnair.mediaplayer.ui.theme

import android.content.Context
import android.os.Build
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import com.tejasnair.mediaplayer.data.model.AppColours
import com.tejasnair.mediaplayer.data.model.AppTheme
import com.tejasnair.mediaplayer.data.model.Appearance
import com.tejasnair.mediaplayer.data.model.PlayerColours

/** Favourites stay pink in every theme. */
val FavouritePink = Color(DEFAULT_SEED)

/** Wallpaper colours need Android 12. */
val isWallpaperColourSupported: Boolean
    get() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

val LocalAppearance = staticCompositionLocalOf { Appearance() }

private val LocalSongSeed = compositionLocalOf { GREY_SEED }

private const val FADE_MILLIS = 450

/**
 * The app's theme. [songSeed] is the current song's colour, or null when nothing is playing.
 */
@Composable
fun MediaPlayerTheme(
    appearance: Appearance,
    songSeed: Int?,
    content: @Composable () -> Unit
) {
    val context = LocalContext.current
    val black = appearance.theme == AppTheme.BLACK
    val currentSeed = songSeed ?: GREY_SEED

    val scheme = when (appearance.appColours) {
        AppColours.DEFAULT -> rememberSeedScheme(DEFAULT_SEED, black)
        AppColours.WALLPAPER -> remember(context, black) { wallpaperScheme(context, black) }
        AppColours.REACTIVE -> fadingScheme(rememberSeedScheme(currentSeed, black))
    }

    CompositionLocalProvider(
        LocalAppearance provides appearance,
        LocalSongSeed provides currentSeed
    ) {
        MaterialTheme(
            colorScheme = scheme,
            typography = Typography,
            content = content
        )
    }
}

/** Colours everything inside from one song's artwork. Uses the current song unless given another. */
@Composable
internal fun SongTheme(
    seed: Int = LocalSongSeed.current,
    content: @Composable () -> Unit
) {
    val black = LocalAppearance.current.theme == AppTheme.BLACK
    MaterialTheme(
        colorScheme = fadingScheme(rememberSeedScheme(seed, black, tinted = true)),
        typography = Typography,
        content = content
    )
}

/** The current song's colours, for marking it in a list that keeps the app's colours. */
@Composable
internal fun currentSongColours(): ColorScheme =
    rememberSeedScheme(LocalSongSeed.current, LocalAppearance.current.theme == AppTheme.BLACK, tinted = true)

/** Follows the player colours setting: the current song, or the same colours as the app. */
@Composable
internal fun PlayerTheme(content: @Composable () -> Unit) {
    if (LocalAppearance.current.playerColours == PlayerColours.REACTIVE) {
        SongTheme(content = content)
    } else {
        content()
    }
}

/** A full screen with the theme's background, glow and dots. */
@Composable
fun ThemedScreen(content: @Composable () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(color = MaterialTheme.colorScheme.background)
    ) {
        ScreenBackdrop()
        content()
    }
}

// Colour Schemes

@Composable
private fun rememberSeedScheme(seed: Int, black: Boolean, tinted: Boolean = false): ColorScheme =
    remember(seed, black, tinted) { schemeTones(seed, black, tinted).toColorScheme() }

private fun SchemeTones.toColorScheme(): ColorScheme = darkColorScheme(
    primary = Color(primary),
    onPrimary = Color(onPrimary),
    primaryContainer = Color(primaryContainer),
    onPrimaryContainer = Color(onPrimaryContainer),
    secondary = Color(secondary),
    onSecondary = Color(onSecondary),
    secondaryContainer = Color(secondaryContainer),
    onSecondaryContainer = Color(onSecondaryContainer),
    tertiary = Color(secondary),
    onTertiary = Color(onSecondary),
    tertiaryContainer = Color(secondaryContainer),
    onTertiaryContainer = Color(onSecondaryContainer),
    background = Color(background),
    onBackground = Color(onBackground),
    surface = Color(surface),
    onSurface = Color(onBackground),
    surfaceVariant = Color(surfaceVariant),
    onSurfaceVariant = Color(onSurfaceVariant),
    surfaceTint = Color(outline),
    outline = Color(outline),
    outlineVariant = Color(outlineVariant),
    surfaceContainerLowest = Color(containerLowest),
    surfaceContainerLow = Color(containerLow),
    surfaceContainer = Color(container),
    surfaceContainerHigh = Color(containerHigh),
    surfaceContainerHighest = Color(containerHighest),
    error = Color(0xFFFCA5A5),
    onError = Color(0xFF450A0A)
)

private fun wallpaperScheme(context: Context, black: Boolean): ColorScheme {
    val base = schemeTones(DEFAULT_SEED, black).toColorScheme()
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return base

    val wallpaper = dynamicDarkColorScheme(context)
    return wallpaper.copy(
        background = base.background,
        surface = if (black) base.surface else wallpaper.surfaceContainerLow,
        error = base.error,
        onError = base.onError
    )
}

/** Fades between schemes, so a song change does not snap the whole screen to new colours. */
@Composable
private fun fadingScheme(target: ColorScheme): ColorScheme = target.copy(
    primary = fade(target.primary),
    onPrimary = fade(target.onPrimary),
    primaryContainer = fade(target.primaryContainer),
    onPrimaryContainer = fade(target.onPrimaryContainer),
    secondary = fade(target.secondary),
    secondaryContainer = fade(target.secondaryContainer),
    onSecondaryContainer = fade(target.onSecondaryContainer),
    background = fade(target.background),
    surface = fade(target.surface),
    surfaceVariant = fade(target.surfaceVariant),
    onSurfaceVariant = fade(target.onSurfaceVariant),
    outline = fade(target.outline),
    outlineVariant = fade(target.outlineVariant)
)

@Composable
private fun fade(target: Color): Color {
    val colour by animateColorAsState(
        targetValue = target,
        animationSpec = tween(FADE_MILLIS),
        label = "themeColour"
    )
    return colour
}
