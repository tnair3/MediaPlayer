package com.tejasnair.mediaplayer.ui.components

import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.BoundsTransform
import androidx.compose.animation.EnterExitState
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateDp
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ProvidedValue
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.tejasnair.mediaplayer.ui.navigation.BACK_DELAY_MILLIS

// Opening an album, playlist or vinyl moves its cover from the library to the top of its page, and closing
// it moves the cover back. The two covers are matched by their key.

val AlbumGridCorner = 20.dp
val PlaylistRowCorner = 16.dp
val VinylSleeveCorner = 14.dp
val VinylPageCorner = 18.dp

fun albumCoverKey(name: String, artist: String) = "album/$name/$artist"
fun playlistCoverKey(playlistId: String) = "playlist/$playlistId"
fun vinylCoverKey(vinylId: String) = "vinyl/$vinylId"

private const val FLIGHT_MILLIS = 440

private val LocalFlights = staticCompositionLocalOf<Flights?> { null }
private val LocalFlightPage = staticCompositionLocalOf<AnimatedVisibilityScope?> { null }

@OptIn(ExperimentalSharedTransitionApi::class)
private val FlightPath = BoundsTransform { from, to -> flightTiming(isGoingBack = from.width > to.width) }

/** Going back starts together with the page's fade, which waits a moment. */
private fun <T> flightTiming(isGoingBack: Boolean) = tween<T>(
    durationMillis = FLIGHT_MILLIS,
    delayMillis = if (isGoingBack) BACK_DELAY_MILLIS else 0,
    easing = FastOutSlowInEasing
)

/** The covers' shared layout, and which cover was opened last. */
@OptIn(ExperimentalSharedTransitionApi::class)
private class Flights(val scope: SharedTransitionScope) {
    var openedKey: String? = null
}

/** Goes around the app's pages, so covers can move between them. [values] are provided to the pages too. */
@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun CoverFlights(vararg values: ProvidedValue<*>, content: @Composable () -> Unit) {
    SharedTransitionLayout {
        val flights = remember(this) { Flights(this) }
        CompositionLocalProvider(LocalFlights provides flights, *values, content = content)
    }
}

/** Goes around one page whose covers can move to or from another. */
@Composable
fun AnimatedVisibilityScope.CoverFlightPage(content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalFlightPage provides this, content = content)
}

/** Whether this page is still arriving, so it can leave work that isn't on screen until afterwards. */
@Composable
internal fun isPageArriving(): Boolean = LocalFlightPage.current?.transition?.currentState == EnterExitState.PreEnter

/** What a cover needs in order to fly. Put [modifier] before the cover's size, and round it by [corner]. */
class CoverFlight(val modifier: Modifier, val corner: Dp)

/**
 * [corner] is this cover's own corner, and [otherCorner] is the corner it has on the other page.
 * [isOpened] is for the cover on the album's or playlist's own page.
 */
@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun rememberCoverFlight(key: String, corner: Dp, otherCorner: Dp, isOpened: Boolean = false): CoverFlight {
    val flights = LocalFlights.current
    val page = LocalFlightPage.current
    if (flights == null || page == null) return CoverFlight(Modifier, corner)
    if (isOpened) SideEffect { flights.openedKey = key }

    // Only the cover that is moving changes its corners, not the rest of the library
    val transition = page.transition
    val isMoving = isOpened || flights.openedKey == key
    if (!isOpened && isMoving && transition.currentState == transition.targetState) {
        SideEffect { flights.openedKey = null } // It has landed
    }
    val movingCorner by transition.animateDp(
        // The page counts as changing until everything on it is done, so covers staying put take no time
        transitionSpec = { if (isMoving) flightTiming(isGoingBack = !isOpened) else snap() },
        label = "coverCorner"
    ) { state -> if (isMoving && state == EnterExitState.PreEnter) otherCorner else corner }

    val modifier = with(flights.scope) {
        Modifier.sharedElement(rememberSharedContentState(key), page, boundsTransform = FlightPath)
    }
    return CoverFlight(modifier, movingCorner)
}
