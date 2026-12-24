package com.tejasnair.mediaplayer.ui.navigation

import android.net.Uri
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

const val ALBUM_ROUTE = "album/{albumName}/{albumArtist}"
const val PLAYLIST_ROUTE = "playlist/{playlistId}"
const val PLAYLIST_PICKER_ROUTE = "playlist/{playlistId}/add"
const val VINYL_ROUTE = "vinyl/{vinylId}"
const val VINYL_EDITOR_ROUTE = "vinyl/{vinylId}/edit"
const val NEW_VINYL_ROUTE = "new-vinyl"

/** Pages with their own controls at the bottom, or nothing to do with playback. */
private val routesWithoutDock = setOf("settings", "upload", PLAYLIST_PICKER_ROUTE, VINYL_EDITOR_ROUTE, NEW_VINYL_ROUTE)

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

fun NavController.openVinyl(vinylId: String) {
    navigate("vinyl/$vinylId") { launchSingleTop = true }
}

/** Opens a vinyl's page ready to edit, and leaves it again afterwards. */
fun NavController.openVinylEditor(vinylId: String) {
    navigate("vinyl/$vinylId/edit") { launchSingleTop = true }
}

fun NavController.openNewVinyl() {
    navigate(NEW_VINYL_ROUTE) { launchSingleTop = true }
}
