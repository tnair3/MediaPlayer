package com.tejasnair.mediaplayer.data.model

/** Where the app's accent colours come from. */
enum class AppColours { DEFAULT, WALLPAPER, REACTIVE }

/** Whether the full player follows the current song or matches the rest of the app. */
enum class PlayerColours { REACTIVE, MATCH_APP }

/** Dark has colour glows and filled cards. Black is pure black, with outlined cards and no glows. */
enum class AppTheme { DARK, BLACK }

data class Appearance(
    val appColours: AppColours = AppColours.DEFAULT,
    val playerColours: PlayerColours = PlayerColours.REACTIVE,
    val theme: AppTheme = AppTheme.DARK
)

/** Reads a saved enum name, falling back to [default] if it is missing or no longer exists. */
internal inline fun <reified T : Enum<T>> savedEnum(name: String?, default: T): T =
    enumValues<T>().firstOrNull { it.name == name } ?: default
