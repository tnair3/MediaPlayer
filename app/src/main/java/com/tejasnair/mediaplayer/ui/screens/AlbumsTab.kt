package com.tejasnair.mediaplayer.ui.screens

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import coil.compose.AsyncImage
import com.tejasnair.mediaplayer.data.model.AlbumSummary
import com.tejasnair.mediaplayer.data.model.coverUri
import com.tejasnair.mediaplayer.ui.components.AlbumGridCorner
import com.tejasnair.mediaplayer.ui.components.LocalAlbumPeek
import com.tejasnair.mediaplayer.ui.components.LocalDockPadding
import com.tejasnair.mediaplayer.ui.components.albumCoverKey
import com.tejasnair.mediaplayer.ui.components.countOf
import com.tejasnair.mediaplayer.ui.components.coverGlows
import com.tejasnair.mediaplayer.ui.components.rememberCoverFlight
import com.tejasnair.mediaplayer.ui.components.rememberCoverGlows
import com.tejasnair.mediaplayer.ui.components.rememberCoverRequest
import com.tejasnair.mediaplayer.ui.navigation.openAlbum

private val SidePadding = 20.dp
private val Spacing = 16.dp

/** The library's albums tab: covers only, with the details shown while one is held down. */
@Composable
fun AlbumsTab(
    albums: List<AlbumSummary>,
    gridState: LazyGridState,
    headerHeight: Dp,
    navController: NavController
) {
    val covers = remember(albums) { albums.map { it.coverUri } }
    val glows = rememberCoverGlows(covers)

    Box(modifier = Modifier.fillMaxSize()) {
        Box(
            modifier = Modifier
                .matchParentSize()
                .coverGlows(gridState, covers, glows, sidePadding = SidePadding, spacing = Spacing)
        )
        LazyVerticalGrid(
            // Two across on a phone, and more on a wider screen
            columns = GridCells.Adaptive(minSize = 130.dp),
            state = gridState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = SidePadding, end = SidePadding, bottom = LocalDockPadding.current),
            horizontalArrangement = Arrangement.spacedBy(Spacing),
            verticalArrangement = Arrangement.spacedBy(Spacing)
        ) {
            item(span = { GridItemSpan(maxLineSpan) }) { Spacer(Modifier.height(headerHeight)) }
            items(albums) { album ->
                AlbumCover(
                    album = album,
                    onOpen = { navController.openAlbum(album.album, album.albumArtists) }
                )
            }
        }
    }
}

@Composable
private fun AlbumCover(album: AlbumSummary, onOpen: () -> Unit) {
    val peek = LocalAlbumPeek.current
    val haptics = LocalHapticFeedback.current
    val currentOnOpen by rememberUpdatedState(onOpen)

    val flight = rememberCoverFlight(
        key = albumCoverKey(album.album, album.albumArtists),
        corner = AlbumGridCorner,
        otherCorner = PageCoverCorner
    )

    var isPressed by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(if (isPressed) 0.96f else 1f, label = "coverPress")

    Box(
        contentAlignment = Alignment.Center,
        modifier = flight.modifier
            .aspectRatio(1f)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(RoundedCornerShape(flight.corner))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .pointerInput(album) {
                detectTapGestures(
                    onPress = {
                        isPressed = true
                        try {
                            tryAwaitRelease()
                        } finally {
                            // Also runs if the cover leaves the screen while it is held
                            isPressed = false
                            peek.hide()
                        }
                    },
                    onLongPress = {
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        peek.show(album)
                    },
                    onTap = { currentOnOpen() }
                )
            }
            // The cover has no text of its own, so this is all a screen reader has to go on
            .clearAndSetSemantics {
                contentDescription = "${album.album} by ${album.albumArtists}, ${countOf(album.songCount, "song")}"
                role = Role.Button
                onClick(label = "Open album") {
                    currentOnOpen()
                    true
                }
            }
    ) {
        val cover = album.coverUri
        if (cover != null) {
            AsyncImage(
                model = rememberCoverRequest(cover),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Text(
                text = album.album,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                maxLines = 4,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(14.dp)
            )
        }
    }
}
