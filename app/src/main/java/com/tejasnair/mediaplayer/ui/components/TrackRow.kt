package com.tejasnair.mediaplayer.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.tejasnair.mediaplayer.R
import com.tejasnair.mediaplayer.data.model.Song
import com.tejasnair.mediaplayer.ui.theme.FavouritePink

/**
 * A numbered song on its album's page, or on a side of a vinyl. The artist is only shown when it isn't
 * [albumArtist].
 */
@Composable
fun TrackRow(
    song: Song,
    albumArtist: String,
    isCurrent: Boolean,
    isPlaying: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    number: String = song.trackNumber.toString(),
    showCover: Boolean = false,
    clickLabel: String = "Show options",
    onLongClick: (() -> Unit)? = null
) {
    val colours = MaterialTheme.colorScheme
    val detailColour = if (isCurrent) colours.onPrimaryContainer.copy(alpha = 0.75f) else colours.onSurfaceVariant

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 58.dp)
            .clip(RoundedCornerShape(if (isCurrent) 29.dp else 16.dp))
            .background(if (isCurrent) colours.primaryContainer else Color.Transparent)
            .combinedClickable(
                onClickLabel = clickLabel,
                onLongClickLabel = "Show options",
                onLongClick = onLongClick,
                onClick = onClick
            )
            .padding(horizontal = 16.dp, vertical = 8.dp)
    ) {
        Text(
            text = number,
            style = MaterialTheme.typography.labelMedium.copy(fontSize = 13.sp),
            color = detailColour,
            modifier = Modifier.widthIn(min = 24.dp)
        )
        if (showCover) {
            AsyncImage(
                model = rememberCoverRequest(song.songArtUri, QUARTER_COVER_PX),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(11.dp))
                    .background(colours.surfaceVariant)
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = song.title,
                style = MaterialTheme.typography.labelLarge.copy(fontSize = 15.sp),
                color = if (isCurrent) colours.onPrimaryContainer else colours.onBackground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (song.artists != albumArtist) {
                Text(
                    text = song.artists,
                    style = MaterialTheme.typography.bodySmall,
                    color = detailColour,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 2.dp)
                )
            }
        }
        if (song.isFavourite) {
            Icon(
                painter = painterResource(R.drawable.song_favourite_true),
                contentDescription = "Favourite",
                tint = FavouritePink,
                modifier = Modifier.size(16.dp)
            )
        }
        if (isCurrent) PlayingBars(isPlaying = isPlaying, colour = colours.primary)
        Text(text = formatTime(song.duration), style = MaterialTheme.typography.bodySmall, color = detailColour)
    }
}
