package com.tejasnair.mediaplayer.ui.navigation

import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.AnimatedContentTransitionScope.SlideDirection
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.navigation.NavBackStackEntry

private const val SLIDE_MILLIS = 300
private const val TAB_MILLIS = 280
private const val COVER_FADE_MILLIS = 320
private const val BACK_ENTER_MILLIS = 160

/**
 * Going back builds the page below again, which can hold up the first few frames. Waiting this long
 * first means they aren't taken out of the animation.
 */
internal const val BACK_DELAY_MILLIS = 80

internal enum class PageMove {
    /** One bottom tab to another. */
    TAB,

    /** To or from an album, playlist or vinyl, whose cover flies into place. */
    COVER,

    /** Anything else slides across. */
    SLIDE
}

internal fun pageMove(from: String?, to: String?): PageMove = when {
    BottomTab.fromRoute(from) != null && BottomTab.fromRoute(to) != null -> PageMove.TAB
    from in editRoutes || to in editRoutes -> PageMove.SLIDE
    from in coverRoutes || to in coverRoutes -> PageMove.COVER
    else -> PageMove.SLIDE
}

private val coverRoutes = setOf(ALBUM_ROUTE, PLAYLIST_ROUTE, VINYL_ROUTE)

/** Opened from an album, playlist or vinyl, so its cover stays put. */
private val editRoutes = setOf(PLAYLIST_PICKER_ROUTE, VINYL_EDITOR_ROUTE)

/** 1 when moving to a tab further right in the bottom bar, or -1 for one further left. */
internal fun tabDirection(from: String?, to: String?): Int {
    val fromTab = BottomTab.fromRoute(from)?.ordinal ?: 0
    val toTab = BottomTab.fromRoute(to)?.ordinal ?: 0
    return if (toTab >= fromTab) 1 else -1
}

private typealias PageTransition = AnimatedContentTransitionScope<NavBackStackEntry>

private val PageTransition.from get() = initialState.destination.route
private val PageTransition.to get() = targetState.destination.route

// The new page is usually on top, but not if it was still leaving when it was opened again: then it
// keeps its old place, underneath. So both pages fade, but the old one only starts once the new one is
// mostly there. That looks the same either way up, and the dark window never shows through between them.

/** For a page that something else is replacing. */
private fun fadeAway(newPageMillis: Int): ExitTransition =
    fadeOut(tween(durationMillis = newPageMillis * 2 / 3, delayMillis = newPageMillis / 2))

internal fun PageTransition.openEnter(): EnterTransition = when (pageMove(from, to)) {
    PageMove.TAB -> {
        val direction = tabDirection(from, to)
        fadeIn(tween(TAB_MILLIS)) + slideInHorizontally(tween(TAB_MILLIS)) { width -> direction * width / 10 }
    }
    PageMove.COVER -> fadeIn(tween(COVER_FADE_MILLIS))
    PageMove.SLIDE -> slideIntoContainer(towards = SlideDirection.Left, animationSpec = tween(SLIDE_MILLIS))
}

internal fun PageTransition.openExit(): ExitTransition = when (pageMove(from, to)) {
    PageMove.TAB -> fadeAway(TAB_MILLIS)
    PageMove.COVER -> fadeAway(COVER_FADE_MILLIS)
    PageMove.SLIDE -> slideOutOfContainer(towards = SlideDirection.Left, animationSpec = tween(SLIDE_MILLIS))
}

internal fun PageTransition.backEnter(): EnterTransition = when (pageMove(from, to)) {
    // Ready before the page above has faded much
    PageMove.TAB, PageMove.COVER -> fadeIn(tween(BACK_ENTER_MILLIS))
    PageMove.SLIDE -> slideIntoContainer(towards = SlideDirection.Right, animationSpec = tween(SLIDE_MILLIS))
}

internal fun PageTransition.backExit(): ExitTransition = when (pageMove(from, to)) {
    PageMove.TAB -> {
        val direction = tabDirection(from, to)
        fadeOut(tween(TAB_MILLIS, BACK_DELAY_MILLIS)) +
                slideOutHorizontally(tween(TAB_MILLIS, BACK_DELAY_MILLIS)) { width -> -direction * width / 10 }
    }
    PageMove.COVER -> fadeOut(tween(COVER_FADE_MILLIS, BACK_DELAY_MILLIS))
    PageMove.SLIDE -> slideOutOfContainer(towards = SlideDirection.Right, animationSpec = tween(SLIDE_MILLIS))
}
