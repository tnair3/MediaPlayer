package com.tejasnair.mediaplayer.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.tejasnair.mediaplayer.R
import com.tejasnair.mediaplayer.data.model.PlaylistSummary

/** The playlist's own cover, or else four covers from its songs, or one if there aren't enough. */
@Composable
fun PlaylistCover(summary: PlaylistSummary, modifier: Modifier = Modifier) {
    val ownCover = summary.playlist.playlistArtUri
    val covers = summary.covers

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier.background(MaterialTheme.colorScheme.surfaceVariant)
    ) {
        when {
            ownCover != null -> CoverImage(ownCover, Modifier.fillMaxSize())
            covers.size >= 4 -> Column {
                covers.take(4).chunked(2).forEach { pair ->
                    Row(modifier = Modifier.weight(1f)) {
                        pair.forEach { cover -> CoverImage(cover, Modifier.weight(1f).fillMaxSize(), QUARTER_COVER_PX) }
                    }
                }
            }
            covers.isNotEmpty() -> CoverImage(covers.first(), Modifier.fillMaxSize())
            else -> Icon(
                painter = painterResource(R.drawable.song_list),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(28.dp)
            )
        }
    }
}

@Composable
private fun CoverImage(path: String, modifier: Modifier, size: Int = COVER_PX) {
    AsyncImage(
        model = rememberCoverRequest(path, size),
        contentDescription = null,
        contentScale = ContentScale.Crop,
        modifier = modifier
    )
}
