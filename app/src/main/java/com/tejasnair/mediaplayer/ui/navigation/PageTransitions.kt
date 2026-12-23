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

/**
 * Going back builds the page below again, which can hold up the first few frames. Waiting this long
 * first means they aren't taken out of the animation.
 */
internal const val BACK_DELAY_MILLIS = 80

internal enum class PageMove {
    /** One bottom tab to another. */
    TAB,

    /** To or from an album or playlist, whose cover flies into place. */
    COVER,

    /** Anything else slides across. */
    SLIDE
}

internal fun pageMove(from: String?, to: String?): PageMove = when {
    BottomTab.fromRoute(from) != null && BottomTab.fromRoute(to) != null -> PageMove.TAB
    from == PLAYLIST_PICKER_ROUTE || to == PLAYLIST_PICKER_ROUTE -> PageMove.SLIDE
    from in coverRoutes || to in coverRoutes -> PageMove.COVER
    else -> PageMove.SLIDE
}

private val coverRoutes = setOf(ALBUM_ROUTE, PLAYLIST_ROUTE)

/** 1 when moving to a tab further right in the bottom bar, or -1 for one further left. */
internal fun tabDirection(from: String?, to: String?): Int {
    val fromTab = BottomTab.fromRoute(from)?.ordinal ?: 0
    val toTab = BottomTab.fromRoute(to)?.ordinal ?: 0
    return if (toTab >= fromTab) 1 else -1
}

private typealias PageTransition = AnimatedContentTransitionScope<NavBackStackEntry>

private val PageTransition.from get() = initialState.destination.route
private val PageTransition.to get() = targetState.destination.route

// Only the page on top fades, over the other one at full strength. Fading both at once would let the
// dark window show through halfway, which looks like a flash. A new page opens on top, and going
// back uncovers the one below.

internal fun PageTransition.openEnter(): EnterTransition = when (pageMove(from, to)) {
    PageMove.TAB -> {
        val direction = tabDirection(from, to)
        fadeIn(tween(TAB_MILLIS)) + slideInHorizontally(tween(TAB_MILLIS)) { width -> direction * width / 10 }
    }
    PageMove.COVER -> fadeIn(tween(COVER_FADE_MILLIS))
    PageMove.SLIDE -> slideIntoContainer(towards = SlideDirection.Left, animationSpec = tween(SLIDE_MILLIS))
}

internal fun PageTransition.openExit(): ExitTransition = when (pageMove(from, to)) {
    PageMove.TAB, PageMove.COVER -> ExitTransition.KeepUntilTransitionsFinished
    PageMove.SLIDE -> slideOutOfContainer(towards = SlideDirection.Left, animationSpec = tween(SLIDE_MILLIS))
}

internal fun PageTransition.backEnter(): EnterTransition = when (pageMove(from, to)) {
    PageMove.TAB, PageMove.COVER -> EnterTransition.None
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
