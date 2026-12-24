package com.tejasnair.mediaplayer.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import com.tejasnair.mediaplayer.R
import com.tejasnair.mediaplayer.data.model.PinType
import com.tejasnair.mediaplayer.data.model.SideSummary
import com.tejasnair.mediaplayer.data.model.Song
import com.tejasnair.mediaplayer.data.model.VinylSummary
import com.tejasnair.mediaplayer.ui.components.DeleteConfirmationDialog
import com.tejasnair.mediaplayer.ui.components.FeatureVinylButton
import com.tejasnair.mediaplayer.ui.components.HeaderButton
import com.tejasnair.mediaplayer.ui.components.LocalDockPadding
import com.tejasnair.mediaplayer.ui.components.SongSheet
import com.tejasnair.mediaplayer.ui.components.StatusBarFade
import com.tejasnair.mediaplayer.ui.components.StyledDropdownItem
import com.tejasnair.mediaplayer.ui.components.TrackRow
import com.tejasnair.mediaplayer.ui.components.VinylPageCorner
import com.tejasnair.mediaplayer.ui.components.VinylSleeve
import com.tejasnair.mediaplayer.ui.components.VinylSleeveCorner
import com.tejasnair.mediaplayer.ui.components.countOf
import com.tejasnair.mediaplayer.ui.components.formatLongTime
import com.tejasnair.mediaplayer.ui.components.formatTime
import com.tejasnair.mediaplayer.ui.components.headerScroll
import com.tejasnair.mediaplayer.ui.components.vinylCoverKey
import com.tejasnair.mediaplayer.ui.navigation.openAlbum
import com.tejasnair.mediaplayer.ui.navigation.openVinylEditor
import com.tejasnair.mediaplayer.ui.theme.SongTheme
import com.tejasnair.mediaplayer.ui.theme.rememberArtworkSeed
import com.tejasnair.mediaplayer.ui.viewmodel.LibraryViewModel
import com.tejasnair.mediaplayer.ui.viewmodel.PlaybackViewModel
import com.tejasnair.mediaplayer.ui.viewmodel.QueueSource

@Composable
fun VinylScreen(
    vinylId: String,
    libraryViewModel: LibraryViewModel,
    playbackViewModel: PlaybackViewModel,
    navController: NavController,
    onOpenPlayer: () -> Unit
) {
    val summaries by libraryViewModel.vinylSummaries.collectAsState()
    val summary = summaries.find { it.vinyl.vinylId == vinylId }
    val songsBySide by remember(vinylId) { libraryViewModel.getSongsBySide(vinylId) }
        .collectAsState(initial = emptyMap())

    // Leaves once the vinyl has been deleted
    var hasLoaded by remember { mutableStateOf(false) }
    LaunchedEffect(summary == null) {
        if (summary != null) hasLoaded = true
        else if (hasLoaded) navController.navigateUp()
    }

    SongTheme(seed = rememberArtworkSeed(summary?.vinyl?.coverArtUri)) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
        ) {
            if (summary != null) {
                VinylPage(summary, songsBySide, libraryViewModel, playbackViewModel, navController, onOpenPlayer)
            }
        }
    }
}

@Composable
private fun VinylPage(
    summary: VinylSummary,
    songsBySide: Map<String, List<Song>>,
    libraryViewModel: LibraryViewModel,
    playbackViewModel: PlaybackViewModel,
    navController: NavController,
    onOpenPlayer: () -> Unit
) {
    val vinyl = summary.vinyl
    val firstSide = summary.firstSide
    val listState = rememberLazyListState()
    var openSong by remember { mutableStateOf<Song?>(null) }
    var openSongSide by remember { mutableStateOf<List<Song>>(emptyList()) }
    var showDelete by remember { mutableStateOf(false) }

    /** Plays a side from [song] to its end, or all of it. */
    fun play(side: SideSummary, song: Song? = null) {
        val songs = songsBySide[side.sideId].orEmpty()
        val start = song ?: songs.firstOrNull() ?: return
        playbackViewModel.playSong(start, songs, source = QueueSource.vinyl(vinyl.vinylId))
        onOpenPlayer()
    }

    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = LocalDockPadding.current)
    ) {
        item(key = "header") {
            CollectionHeader(
                title = vinyl.title,
                subtitle = vinyl.artist.orEmpty(),
                details = listOf(
                    countOf(summary.sides.size, "side"),
                    countOf(summary.sides.sumOf { it.trackLengths.size }, "song"),
                    formatLongTime(summary.durationMs)
                ).joinToString(" · "),
                glowCovers = listOfNotNull(vinyl.coverArtUri),
                coverKey = vinylCoverKey(vinyl.vinylId),
                listCorner = VinylSleeveCorner,
                coverCorner = VinylPageCorner,
                buttons = {
                    VinylButtons(summary, libraryViewModel, navController, onDelete = { showDelete = true })
                }
            ) { flight ->
                VinylSleeve(
                    cover = vinyl.coverArtUri,
                    discShowing = 0.4f,
                    corner = flight.corner,
                    flight = flight.modifier,
                    modifier = Modifier
                        .padding(start = 20.dp, end = 20.dp, top = 18.dp)
                        .widthIn(max = 347.dp)
                        .fillMaxWidth()
                )
            }
        }

        item(key = "play") {
            val buttonModifier = Modifier
                .padding(start = 14.dp, end = 14.dp, top = 20.dp, bottom = 14.dp)
                .fillMaxWidth()
            if (firstSide == null) {
                BigButton(
                    iconRes = R.drawable.add,
                    label = "Add songs",
                    onClick = { navController.openVinylEditor(vinyl.vinylId) },
                    modifier = buttonModifier
                )
            } else {
                BigButton(
                    iconRes = R.drawable.song_play,
                    label = "Play ${firstSide.name}",
                    enabled = !songsBySide[firstSide.sideId].isNullOrEmpty(),
                    onClick = { play(firstSide) },
                    modifier = buttonModifier
                )
            }
        }

        summary.sides.forEachIndexed { sideIndex, side ->
            val songs = songsBySide[side.sideId].orEmpty()
            item(key = "side/${side.sideId}") {
                SideHeader(
                    side = side,
                    isMain = side == firstSide,
                    canPlay = songs.isNotEmpty(),
                    onPlay = { play(side) },
                    modifier = Modifier.sideCard(isTop = true, isBottom = songs.isEmpty())
                )
            }
            itemsIndexed(songs, key = { _, song -> "${side.sideId}/${song.songId}" }) { index, song ->
                TrackRow(
                    song = song,
                    albumArtist = "",
                    isCurrent = song.songId == playbackViewModel.currentSongId,
                    isPlaying = playbackViewModel.isPlaying,
                    onClick = { play(side, song) },
                    clickLabel = "Play from here",
                    onLongClick = {
                        openSong = song
                        openSongSide = songs
                    },
                    number = trackLabel(sideIndex, index),
                    showCover = true,
                    modifier = Modifier
                        .sideCard(isTop = false, isBottom = index == songs.lastIndex)
                        .padding(start = 8.dp, end = 8.dp, bottom = if (index == songs.lastIndex) 8.dp else 0.dp)
                )
            }
        }
    }

    StatusBarFade(amount = { listState.headerScroll(FADE_DISTANCE_PX) / FADE_DISTANCE_PX.toFloat() })

    if (showDelete) {
        DeleteConfirmationDialog(
            primaryText = "Delete vinyl?",
            secondaryText = "\"${vinyl.title}\" can't be brought back. Its songs stay in your library.",
            onConfirm = {
                showDelete = false
                libraryViewModel.deleteVinyl(vinyl.vinylId)
            },
            onDismiss = { showDelete = false }
        )
    }

    openSong?.let { song ->
        SongSheet(
            song = song,
            playlist = openSongSide,
            source = QueueSource.vinyl(vinyl.vinylId),
            playbackViewModel = playbackViewModel,
            libraryViewModel = libraryViewModel,
            onDelete = { libraryViewModel.deleteSong(it) },
            onDismiss = { openSong = null },
            onOpenPlayer = onOpenPlayer,
            onGoToAlbum = { navController.openAlbum(song.album, song.albumArtists) }
        )
    }
}

@Composable
private fun VinylButtons(
    summary: VinylSummary,
    libraryViewModel: LibraryViewModel,
    navController: NavController,
    onDelete: () -> Unit
) {
    val vinyl = summary.vinyl
    val featured by libraryViewModel.featuredVinyl.collectAsState()
    val isPinned by remember(vinyl.vinylId) { libraryViewModel.isPinned(PinType.VINYL, vinyl.vinylId) }
        .collectAsState(initial = false)

    CollectionButtons(
        isPinned = isPinned,
        onBack = { navController.navigateUp() },
        onTogglePin = { libraryViewModel.togglePin(PinType.VINYL, vinyl.vinylId) },
        optionsLabel = "Vinyl options",
        moreButtons = {
            FeatureVinylButton(vinyl, featured?.vinyl, onFeature = libraryViewModel::setFeaturedVinyl)
            HeaderButton(
                iconRes = R.drawable.options_edit,
                contentDescription = "Edit vinyl",
                onClick = { navController.openVinylEditor(vinyl.vinylId) }
            )
        }
    ) { choose ->
        StyledDropdownItem(R.drawable.options_delete, "Delete vinyl", tint = MaterialTheme.colorScheme.error) {
            choose(onDelete)
        }
    }
}

@Composable
private fun SideHeader(
    side: SideSummary,
    isMain: Boolean,
    canPlay: Boolean,
    onPlay: () -> Unit,
    modifier: Modifier
) {
    val colours = MaterialTheme.colorScheme
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 68.dp)
            .padding(start = 20.dp, end = 12.dp, top = 11.dp, bottom = 8.dp)
    ) {
        Text(
            text = side.name,
            style = MaterialTheme.typography.titleMedium,
            color = colours.onBackground,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .weight(1f)
                .semantics { heading() }
        )
        Text(
            text = if (side.trackLengths.isEmpty()) "empty" else formatTime(side.durationMs),
            style = MaterialTheme.typography.bodySmall,
            color = colours.onSurfaceVariant
        )
        if (canPlay) {
            FilledIconButton(
                onClick = onPlay,
                shape = if (isMain) RoundedCornerShape(16.dp) else CircleShape,
                colors = IconButtonDefaults.filledIconButtonColors(
                    containerColor = if (isMain) colours.primary else colours.secondaryContainer,
                    contentColor = if (isMain) colours.onPrimary else colours.onSecondaryContainer
                ),
                modifier = Modifier.size(48.dp)
            ) {
                Icon(painterResource(R.drawable.song_play), "Play ${side.name}", Modifier.size(20.dp))
            }
        }
    }
}

/**
 * Draws one slice of a side's card, so a long side is still loaded row by row. The card reaches past
 * the slice, except at its top and bottom, and is cut off there.
 */
@Composable
private fun Modifier.sideCard(isTop: Boolean, isBottom: Boolean): Modifier {
    val fill = MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.72f)
    val line = MaterialTheme.colorScheme.outlineVariant
    return padding(start = 14.dp, end = 14.dp, bottom = if (isBottom) 10.dp else 0.dp)
        .clipToBounds()
        .drawBehind { drawCardSlice(fill, line, isTop, isBottom) }
}

private fun DrawScope.drawCardSlice(
    fill: Color,
    line: Color,
    isTop: Boolean,
    isBottom: Boolean
) {
    val corner = CornerRadius(28.dp.toPx())
    val above = if (isTop) 0f else 60.dp.toPx()
    val below = if (isBottom) 0f else 60.dp.toPx()
    val stroke = 1.dp.toPx()

    drawRoundRect(fill, Offset(0f, -above), Size(size.width, size.height + above + below), corner)
    drawRoundRect(
        color = line,
        topLeft = Offset(stroke / 2, stroke / 2 - above),
        size = Size(size.width - stroke, size.height + above + below - stroke),
        cornerRadius = corner,
        style = Stroke(stroke)
    )
}

/** A track's place on the record, such as A1 or B3. Sides past Z only have the number. */
internal fun trackLabel(sideIndex: Int, trackIndex: Int): String =
    (if (sideIndex < 26) "${'A' + sideIndex}" else "") + (trackIndex + 1)
