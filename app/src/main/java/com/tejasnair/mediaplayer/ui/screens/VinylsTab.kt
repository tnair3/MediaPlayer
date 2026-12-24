package com.tejasnair.mediaplayer.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import com.tejasnair.mediaplayer.R
import com.tejasnair.mediaplayer.data.model.AppTheme
import com.tejasnair.mediaplayer.data.model.SideSummary
import com.tejasnair.mediaplayer.data.model.VinylSummary
import com.tejasnair.mediaplayer.ui.components.HeaderButton
import com.tejasnair.mediaplayer.ui.components.LocalDockPadding
import com.tejasnair.mediaplayer.ui.components.VinylPageCorner
import com.tejasnair.mediaplayer.ui.components.VinylSleeve
import com.tejasnair.mediaplayer.ui.components.VinylSleeveCorner
import com.tejasnair.mediaplayer.ui.components.countOf
import com.tejasnair.mediaplayer.ui.components.formatLongTime
import com.tejasnair.mediaplayer.ui.components.formatTime
import com.tejasnair.mediaplayer.ui.components.rememberCoverFlight
import com.tejasnair.mediaplayer.ui.components.vinylCoverKey
import com.tejasnair.mediaplayer.ui.navigation.openVinyl
import com.tejasnair.mediaplayer.ui.navigation.openVinylEditor
import com.tejasnair.mediaplayer.ui.theme.LocalAppearance
import com.tejasnair.mediaplayer.ui.theme.SongTheme
import com.tejasnair.mediaplayer.ui.theme.glowAndDots
import com.tejasnair.mediaplayer.ui.theme.rememberArtworkSeed
import com.tejasnair.mediaplayer.ui.viewmodel.PlaybackViewModel

private const val MAX_FEATURED_SIDES = 4

/** The library's vinyls tab, with the [featured] vinyl in a large card above the others. */
@Composable
fun VinylsTab(
    vinyls: List<VinylSummary>,
    featured: VinylSummary?,
    gridState: LazyGridState,
    headerHeight: Dp,
    navController: NavController,
    playbackViewModel: PlaybackViewModel,
    onPlay: (VinylSummary) -> Unit
) {
    val others = if (featured == null) vinyls else vinyls.filter { it.vinyl.vinylId != featured.vinyl.vinylId }

    fun open(summary: VinylSummary) = navController.openVinyl(summary.vinyl.vinylId)

    LazyVerticalGrid(
        columns = GridCells.Fixed(2),
        state = gridState,
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 14.dp, end = 14.dp, bottom = LocalDockPadding.current)
    ) {
        item(span = { GridItemSpan(maxLineSpan) }) { Spacer(Modifier.height(headerHeight)) }
        if (featured != null) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                SongTheme(seed = rememberArtworkSeed(featured.vinyl.coverArtUri)) {
                    FeaturedVinyl(
                        summary = featured,
                        onOpen = { open(featured) },
                        onEdit = { navController.openVinylEditor(featured.vinyl.vinylId) },
                        playbackViewModel = playbackViewModel,
                        onPlay = { onPlay(featured) }
                    )
                }
            }
        }
        items(others) { summary -> VinylCell(summary, onClick = { open(summary) }) }
    }
}

@Composable
private fun rememberSleeveFlight(summary: VinylSummary) = rememberCoverFlight(
    key = vinylCoverKey(summary.vinyl.vinylId),
    corner = VinylSleeveCorner,
    otherCorner = VinylPageCorner
)

@Composable
private fun VinylCell(summary: VinylSummary, onClick: () -> Unit) {
    val flight = rememberSleeveFlight(summary)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .clickable(onClickLabel = "Open vinyl", onClick = onClick)
            .padding(horizontal = 6.dp, vertical = 12.dp)
    ) {
        VinylSleeve(
            cover = summary.vinyl.coverArtUri,
            discShowing = 0.32f,
            corner = flight.corner,
            flight = flight.modifier,
            modifier = Modifier.fillMaxWidth()
        )
        Text(
            text = summary.vinyl.title,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onBackground,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 11.dp)
        )
        Text(
            text = "${countOf(summary.sides.size, "side")} · ${formatLongTime(summary.durationMs)}",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 3.dp)
        )
    }
}

@Composable
private fun FeaturedVinyl(
    summary: VinylSummary,
    onOpen: () -> Unit,
    onEdit: () -> Unit,
    playbackViewModel: PlaybackViewModel,
    onPlay: () -> Unit
) {
    val colours = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(28.dp)
    val start = summary.start
    val isOnTurntable = playbackViewModel.isOnTurntable(summary.vinyl.vinylId)
    val playingSide = summary.sides.find { isOnTurntable && it.sideId == playbackViewModel.playingSide?.sideId }
    val flight = rememberSleeveFlight(summary)
    // The Black theme keeps its cards plain
    val glow = if (LocalAppearance.current.theme == AppTheme.BLACK) colours.surfaceContainer else colours.primaryContainer

    Column(
        modifier = Modifier
            .padding(bottom = 14.dp)
            .fillMaxWidth()
            .clip(shape)
            .background(Brush.linearGradient(0f to glow, 0.7f to colours.surfaceContainer))
            .glowAndDots(colours.primary, showGlow = false)
            .border(1.dp, colours.outlineVariant, shape)
            .clickable(onClickLabel = "Open vinyl", onClick = onOpen)
            .padding(20.dp)
    ) {
        VinylSleeve(
            cover = summary.vinyl.coverArtUri,
            discShowing = 0.46f,
            corner = flight.corner,
            flight = flight.modifier,
            modifier = Modifier
                .widthIn(max = 257.dp)
                .fillMaxWidth()
        )
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.padding(top = 14.dp)
        ) {
            Text(
                text = summary.vinyl.title,
                style = MaterialTheme.typography.headlineSmall,
                color = colours.onBackground,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            HeaderButton(R.drawable.options_edit, "Edit ${summary.vinyl.title}", onEdit)
        }
        summary.vinyl.artist?.let { artist ->
            Text(
                text = artist,
                style = MaterialTheme.typography.bodyMedium,
                color = colours.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 4.dp)
            )
        }

        if (start == null) {
            Text(
                text = "no songs yet",
                style = MaterialTheme.typography.bodySmall,
                color = colours.onSurfaceVariant,
                modifier = Modifier.padding(top = 12.dp)
            )
        } else {
            SideBars(summary.sides, modifier = Modifier.padding(top = 18.dp, bottom = 18.dp))
            Button(
                onClick = onPlay,
                shape = CircleShape,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 52.dp)
            ) {
                Icon(painterResource(R.drawable.song_play), null, Modifier.size(20.dp))
                Spacer(Modifier.width(10.dp))
                Text(
                    text = playLabel(
                        side = playingSide?.name ?: start.sideName,
                        isOnTurntable = isOnTurntable,
                        isPlaying = playbackViewModel.isPlaying,
                        isPartWay = start.isPartWay
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

/** A row for each side, split into its tracks. The longest side fills the width. */
@Composable
private fun SideBars(sides: List<SideSummary>, modifier: Modifier = Modifier) {
    val longest = sides.maxOf { it.durationMs }.coerceAtLeast(1)
    val hidden = sides.size - MAX_FEATURED_SIDES

    Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = modifier) {
        sides.take(MAX_FEATURED_SIDES).forEach { side -> SideBar(side, longest) }
        if (hidden > 0) {
            Text(
                text = "+ ${countOf(hidden, "more side")}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun SideBar(side: SideSummary, longest: Long) {
    val description = "${side.name}, ${countOf(side.trackLengths.size, "song")}, ${formatTime(side.durationMs)}"

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.clearAndSetSemantics { contentDescription = description }
    ) {
        Text(
            text = side.name,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.width(56.dp)
        )
        Box(modifier = Modifier.weight(1f)) {
            Row(
                // Long sides have too many tracks for wide gaps
                horizontalArrangement = Arrangement.spacedBy(if (side.trackLengths.size > 20) 1.dp else 3.dp),
                modifier = Modifier.fillMaxWidth(side.durationMs.toFloat() / longest)
            ) {
                side.trackLengths.forEach { length ->
                    Box(
                        modifier = Modifier
                            .weight(length.coerceAtLeast(1).toFloat())
                            .height(10.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primary)
                    )
                }
            }
        }
        Text(
            text = if (side.trackLengths.isEmpty()) "empty" else formatTime(side.durationMs),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
