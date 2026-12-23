package com.tejasnair.mediaplayer.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.coerceIn
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.tejasnair.mediaplayer.data.model.AlbumSummary
import com.tejasnair.mediaplayer.data.model.coverUri

/** The album being held down in the grid, if any. */
class AlbumPeekState {
    var isShowing by mutableStateOf(false)
        private set

    /** Kept after letting go, so the card still has something to show while it fades. */
    var album by mutableStateOf<AlbumSummary?>(null)
        private set

    fun show(album: AlbumSummary) {
        this.album = album
        isShowing = true
    }

    fun hide() {
        isShowing = false
    }
}

val LocalAlbumPeek = staticCompositionLocalOf { AlbumPeekState() }

/**
 * A closer look at an album while it is held down. This covers the whole app, so it goes above the
 * dock. Screen readers skip it, as the grid already reads out everything on it.
 */
@Composable
fun AlbumPeek(state: AlbumPeekState) {
    AnimatedVisibility(
        visible = state.isShowing,
        enter = fadeIn(tween(160)),
        exit = fadeOut(tween(160))
    ) {
        val album = state.album ?: return@AnimatedVisibility

        BoxWithConstraints(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background.copy(alpha = 0.72f))
                .clearAndSetSemantics {}
        ) {
            // Leaves room for the text when the phone is on its side
            val coverSize = minOf(maxWidth - 84.dp, maxHeight - 200.dp).coerceIn(120.dp, 304.dp)
            val shape = RoundedCornerShape(36.dp)

            rememberCoverGlow(album.coverUri)?.let { glow ->
                Image(
                    bitmap = glow,
                    contentDescription = null,
                    alpha = 0.7f,
                    modifier = Modifier.requiredSize(coverSize * GLOW_SCALE)
                )
            }

            Column(
                modifier = Modifier
                    .animateEnterExit(
                        enter = scaleIn(tween(220), initialScale = 0.9f),
                        exit = scaleOut(tween(160), targetScale = 0.95f)
                    )
                    .clip(shape)
                    .background(MaterialTheme.colorScheme.surfaceContainer)
                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant, shape)
                    .padding(12.dp)
                    .width(coverSize)
            ) {
                AsyncImage(
                    model = album.coverUri,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(coverSize)
                        .clip(RoundedCornerShape(26.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                )
                Text(
                    text = album.album,
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onBackground,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(start = 10.dp, end = 10.dp, top = 18.dp)
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 10.dp, end = 10.dp, top = 6.dp, bottom = 12.dp)
                ) {
                    Text(
                        text = album.albumArtists,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .weight(1f)
                            .alignByBaseline()
                    )
                    Text(
                        text = countOf(album.songCount, "song"),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.alignByBaseline()
                    )
                }
            }
        }
    }
}
