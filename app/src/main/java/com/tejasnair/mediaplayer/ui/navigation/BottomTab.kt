package com.tejasnair.mediaplayer.ui.navigation

import android.net.Uri
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.AnimatedContentTransitionScope.SlideDirection
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavController
import com.tejasnair.mediaplayer.R

enum class BottomTab(val route: String, val label: String, val iconRes: Int) {
    HOME("home", "Home", R.drawable.nav_home),
    LIBRARY("library", "Library", R.drawable.nav_library),
    FAVOURITES("favourites", "Favourites", R.drawable.nav_favourites);

    companion object {
        fun fromRoute(route: String?): BottomTab? = entries.find { it.route == route }
    }
}

const val PLAYLIST_PICKER_ROUTE = "playlist/{playlistId}/add"

/** Pages with their own controls at the bottom, or nothing to do with playback. */
private val routesWithoutDock = setOf("settings", "upload", PLAYLIST_PICKER_ROUTE)

fun showsDock(route: String?): Boolean = route != null && route !in routesWithoutDock

/**
 * Switches tab, keeping the page that was open in the tab being left. Home stays at the bottom of
 * the stack, so back always leads to it. Choosing [current] again goes to that tab's first page.
 */
fun NavController.openTab(tab: BottomTab, current: BottomTab) {
    when (tab) {
        current -> popBackStack(tab.route, inclusive = false)
        BottomTab.HOME -> popBackStack(tab.route, inclusive = false, saveState = true)
        else -> navigate(tab.route) {
            popUpTo(BottomTab.HOME.route) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }
}

/** Opens an album's page. Albums have no ID, so the name and artist go in the address. */
fun NavController.openAlbum(name: String, artist: String) {
    navigate("album/${Uri.encode(name)}/${Uri.encode(artist)}") { launchSingleTop = true }
}

/** Opens the list of songs to add to a playlist. */
fun NavController.openPlaylistPicker(playlistId: String) {
    navigate("playlist/$playlistId/add") { launchSingleTop = true }
}

// Tabs fade into each other, and other pages slide

private const val SLIDE_MILLIS = 300
private const val FADE_MILLIS = 220

private typealias PageTransition = AnimatedContentTransitionScope<NavBackStackEntry>

private fun PageTransition.isBetweenTabs() =
    BottomTab.fromRoute(initialState.destination.route) != null &&
            BottomTab.fromRoute(targetState.destination.route) != null

internal fun PageTransition.pageEnter(direction: SlideDirection): EnterTransition =
    if (isBetweenTabs()) fadeIn(tween(FADE_MILLIS))
    else slideIntoContainer(towards = direction, animationSpec = tween(SLIDE_MILLIS))

internal fun PageTransition.pageExit(direction: SlideDirection): ExitTransition =
    if (isBetweenTabs()) fadeOut(tween(FADE_MILLIS))
    else slideOutOfContainer(towards = direction, animationSpec = tween(SLIDE_MILLIS))
