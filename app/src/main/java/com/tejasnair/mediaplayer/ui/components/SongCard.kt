package com.tejasnair.mediaplayer.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.lerp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.tejasnair.mediaplayer.R
import com.tejasnair.mediaplayer.data.model.Song
import com.tejasnair.mediaplayer.ui.theme.FavouritePink
import com.tejasnair.mediaplayer.ui.theme.currentSongColours

/**
 * A song in a list. The current song's card rounds out into a pill and takes the song's colours.
 * Leave out [onClick] for a card that can't be tapped, and give [trailing] to replace the details on the right.
 */
@Composable
fun SongCard(
    song: Song,
    isCurrent: Boolean,
    isPlaying: Boolean,
    onClick: (() -> Unit)?,
    modifier: Modifier = Modifier,
    trailing: (@Composable RowScope.() -> Unit)? = null
) {
    // 0 is any other song and 1 is the current one
    val highlight by animateFloatAsState(if (isCurrent) 1f else 0f, label = "currentSong")
    val colours = MaterialTheme.colorScheme
    val songColours = if (highlight > 0f) currentSongColours() else colours
    fun blend(other: Color, current: Color) = lerp(other, current, highlight)

    val shape = RoundedCornerShape(lerp(18.dp, 33.dp, highlight))
    val detailColour = blend(colours.onSurfaceVariant, songColours.onPrimaryContainer.copy(alpha = 0.75f))

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(13.dp),
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 66.dp)
            .clip(shape)
            .background(blend(colours.surfaceContainer.copy(alpha = 0.86f), songColours.primaryContainer))
            .border(1.dp, blend(colours.outlineVariant, songColours.primary.copy(alpha = 0.5f)), shape)
            .then(if (onClick != null) Modifier.clickable(onClickLabel = "Show options", onClick = onClick) else Modifier)
            .padding(start = 9.dp, end = if (trailing == null) 14.dp else 2.dp)
            .padding(vertical = if (trailing == null) 9.dp else 0.dp)
    ) {
        AsyncImage(
            model = song.songArtUri,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .size(48.dp)
                .clip(RoundedCornerShape(lerp(12.dp, 24.dp, highlight)))
                .background(colours.surfaceVariant)
        )

        Column(modifier = Modifier.weight(1f)) {
            CardText(
                text = song.title,
                style = MaterialTheme.typography.labelLarge.copy(fontSize = 15.sp),
                colour = blend(colours.onBackground, songColours.onPrimaryContainer),
                weight = FontWeight.Medium
            )
            CardText(
                text = song.artists,
                style = MaterialTheme.typography.bodySmall,
                colour = detailColour,
                modifier = Modifier.padding(top = 3.dp)
            )
        }

        if (trailing != null) {
            trailing()
        } else {
            if (song.isFavourite) {
                Icon(
                    painter = painterResource(R.drawable.song_favourite_true),
                    contentDescription = "Favourite",
                    tint = FavouritePink,
                    modifier = Modifier.size(16.dp)
                )
            }
            if (isCurrent) {
                PlayingBars(isPlaying = isPlaying, colour = songColours.primary)
            }
            CardText(
                text = formatTime(song.duration),
                style = MaterialTheme.typography.bodySmall,
                colour = detailColour
            )
        }
    }
}

@Composable
private fun CardText(
    text: String,
    style: TextStyle,
    colour: Color,
    modifier: Modifier = Modifier,
    weight: FontWeight? = null
) {
    Text(
        text = text,
        style = style,
        color = colour,
        fontWeight = weight,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = modifier
    )
}
