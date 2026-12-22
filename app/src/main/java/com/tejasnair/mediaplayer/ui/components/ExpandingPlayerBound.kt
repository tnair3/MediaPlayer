package com.tejasnair.mediaplayer.ui.components

import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.tejasnair.mediaplayer.ui.screens.NowPlayingScreen
import com.tejasnair.mediaplayer.ui.theme.PlayerTheme
import com.tejasnair.mediaplayer.ui.viewmodel.LibraryViewModel
import com.tejasnair.mediaplayer.ui.viewmodel.PlaybackViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/** The full player, which slides up over everything else. [BottomDock] shows the small one. */
@Composable
fun ExpandingPlayerBound(
    state: PlayerSheetState,
    onClose: () -> Unit,
    playbackViewModel: PlaybackViewModel,
    libraryViewModel: LibraryViewModel
) {
    val scope = rememberCoroutineScope()
    val isVisible by remember(state) { derivedStateOf { state.expansion > 0f } }

    // Only added while open, so it comes before any back handling on the page underneath
    if (state.target == PlayerPosition.OPEN) {
        PredictiveBackHandler { gesture ->
            try {
                gesture.collect { event -> state.previewBack(event.progress) }
                onClose()
            } catch (e: CancellationException) {
                scope.launch { state.moveTo(PlayerPosition.OPEN) }
                throw e
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .onSizeChanged { state.travelPx = it.height.toFloat().coerceAtLeast(1f) }
    ) {
        if (isVisible) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .offset { IntOffset(0, ((1f - state.expansion) * state.travelPx).roundToInt()) }
                    .playerDrag(state, onDismiss = {})
                    .graphicsLayer {
                        val corner = (32.dp * (1f - state.expansion)).coerceAtLeast(0.dp)
                        shape = RoundedCornerShape(topStart = corner, topEnd = corner)
                        clip = true
                    }
            ) {
                PlayerTheme {
                    NowPlayingScreen(
                        libraryViewModel = libraryViewModel,
                        playbackViewModel = playbackViewModel,
                        onBackClick = onClose,
                        expansionFraction = state.expansion
                    )
                }
            }
        }
    }
}
