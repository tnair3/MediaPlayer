package com.tejasnair.mediaplayer.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tejasnair.mediaplayer.R
import com.tejasnair.mediaplayer.data.model.SideSummary
import com.tejasnair.mediaplayer.data.model.Song
import com.tejasnair.mediaplayer.data.model.VinylSummary
import com.tejasnair.mediaplayer.ui.components.PlayingBars
import com.tejasnair.mediaplayer.ui.components.countOf
import com.tejasnair.mediaplayer.ui.components.formatTime
import com.tejasnair.mediaplayer.ui.viewmodel.PlaybackViewModel
import com.tejasnair.mediaplayer.ui.viewmodel.QueueSource

/**
 * The sides of the vinyl that is playing, each opening to show its tracks. The [playingSideId] one starts
 * open. Tracks are numbered instead of having covers, as they stay in order on the record.
 */
@Composable
internal fun SideTracksScreen(
    vinyl: VinylSummary,
    playingSideId: String,
    songsById: Map<String, Song>,
    playbackViewModel: PlaybackViewModel,
    onBack: () -> Unit
) {
    var openSides by rememberSaveable { mutableStateOf(listOf(playingSideId)) }
    // Another side can start playing while this is open
    LaunchedEffect(playingSideId) {
        if (playingSideId !in openSides) openSides = openSides + playingSideId
    }
    val listState = rememberLazyListState(
        initialFirstVisibleItemIndex = vinyl.sides.indexOfFirst { it.sideId == playingSideId }.coerceAtLeast(0)
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .safeDrawingPadding()
    ) {
        ListHeader(
            title = vinyl.vinyl.title,
            details = "${countOf(vinyl.sides.size, "side")} · ${formatTime(vinyl.durationMs)}",
            onBack = onBack
        )
        LazyColumn(
            state = listState,
            contentPadding = listPadding(),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            itemsIndexed(vinyl.sides, key = { _, side -> side.sideId }) { sideIndex, side ->
                val isPlayingSide = side.sideId == playingSideId
                // The vinyl may have been edited since this side started, so what is playing comes from the queue
                val songIds = if (isPlayingSide) playbackViewModel.currentQueue.map { it.songId } else side.songIds
                val songs = songIds.mapNotNull { songsById[it] }
                val currentSongId = playbackViewModel.currentSongId
                    .takeIf { isPlayingSide && !playbackViewModel.hasFinished }

                SideCard(
                    side = side,
                    songs = songs,
                    isPlayingSide = isPlayingSide,
                    isOpen = side.sideId in openSides,
                    onToggle = {
                        openSides = if (side.sideId in openSides) openSides - side.sideId else openSides + side.sideId
                    }
                ) {
                    songs.forEachIndexed { index, song ->
                        val isCurrent = song.songId == currentSongId
                        SideTrack(
                            song = song,
                            label = trackLabel(sideIndex, index),
                            isPlayingSide = isPlayingSide,
                            isCurrent = isCurrent,
                            isPlaying = isCurrent && playbackViewModel.isPlaying,
                            onClick = {
                                when {
                                    isCurrent -> playbackViewModel.togglePlayPause()
                                    isPlayingSide -> playbackViewModel.playFromQueue(songIds.indexOf(song.songId))
                                    else -> playbackViewModel.playSong(
                                        song, songs, QueueSource.vinyl(vinyl.vinyl.vinylId, side.sideId)
                                    )
                                }
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SideCard(
    side: SideSummary,
    songs: List<Song>,
    isPlayingSide: Boolean,
    isOpen: Boolean,
    onToggle: () -> Unit,
    tracks: @Composable () -> Unit
) {
    val colours = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(28.dp)
    val fill by animateColorAsState(
        targetValue = if (isPlayingSide) colours.primaryContainer else colours.surfaceContainer,
        label = "sideFill"
    )
    val outline by animateColorAsState(
        targetValue = if (isPlayingSide) colours.primary.copy(alpha = 0.5f) else colours.outlineVariant,
        label = "sideOutline"
    )
    val onFill = if (isPlayingSide) colours.onPrimaryContainer else colours.onBackground
    val turn by animateFloatAsState(targetValue = if (isOpen) 180f else 0f, label = "chevron")

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(fill)
            .border(BorderStroke(1.dp, outline), shape)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .clickable(
                    enabled = songs.isNotEmpty(),
                    onClickLabel = if (isOpen) "Hide tracks" else "Show tracks",
                    role = Role.Button,
                    onClick = onToggle
                )
                .heightIn(min = 68.dp)
                .padding(start = 20.dp, end = 20.dp, top = 10.dp, bottom = 10.dp)
                .semantics {
                    heading()
                    if (songs.isNotEmpty()) stateDescription = if (isOpen) "Expanded" else "Collapsed"
                }
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = side.name,
                    style = MaterialTheme.typography.titleMedium,
                    color = onFill,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                val length = if (songs.isEmpty()) "empty"
                else "${countOf(songs.size, "song")} · ${formatTime(songs.sumOf { it.duration })}"
                Text(
                    text = if (isPlayingSide) "on the turntable · $length" else length,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (isPlayingSide) onFill.copy(alpha = 0.75f) else colours.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 3.dp)
                )
            }
            if (songs.isNotEmpty()) {
                Icon(
                    painter = painterResource(R.drawable.chevron_down),
                    contentDescription = null,
                    tint = onFill,
                    modifier = Modifier
                        .size(24.dp)
                        .graphicsLayer { rotationZ = turn }
                )
            }
        }
        AnimatedVisibility(visible = isOpen && songs.isNotEmpty()) {
            Column(modifier = Modifier.padding(start = 8.dp, end = 8.dp, bottom = 8.dp)) { tracks() }
        }
    }
}

@Composable
private fun SideTrack(
    song: Song,
    label: String,
    isPlayingSide: Boolean,
    isCurrent: Boolean,
    isPlaying: Boolean,
    onClick: () -> Unit
) {
    val colours = MaterialTheme.colorScheme
    val colour = when {
        isCurrent -> colours.onPrimary
        isPlayingSide -> colours.onPrimaryContainer
        else -> colours.onBackground
    }
    val detailColour = if (isPlayingSide) colour.copy(alpha = 0.78f) else colours.onSurfaceVariant

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(if (isCurrent) 28.dp else 18.dp))
            .background(if (isCurrent) colours.primary else Color.Transparent)
            .clickable(
                onClickLabel = if (!isCurrent) "Play from here" else if (isPlaying) "Pause" else "Play",
                onClick = onClick
            )
            .heightIn(min = 56.dp)
            .padding(start = 14.dp, end = 16.dp, top = 6.dp, bottom = 6.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium.copy(fontSize = 13.sp),
            color = detailColour,
            maxLines = 1,
            modifier = Modifier.widthIn(min = 28.dp)
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = song.title,
                style = MaterialTheme.typography.labelLarge.copy(fontSize = 15.sp),
                color = colour,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = song.artists,
                style = MaterialTheme.typography.bodySmall,
                color = detailColour,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 2.dp)
            )
        }
        if (isCurrent) PlayingBars(isPlaying = isPlaying, colour = colours.onPrimary)
        Text(text = formatTime(song.duration), style = MaterialTheme.typography.bodySmall, color = detailColour)
    }
}
