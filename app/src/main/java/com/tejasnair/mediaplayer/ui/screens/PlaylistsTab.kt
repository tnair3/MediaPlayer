package com.tejasnair.mediaplayer.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import com.tejasnair.mediaplayer.data.model.PlaylistSummary
import com.tejasnair.mediaplayer.ui.components.LocalDockPadding
import com.tejasnair.mediaplayer.ui.components.PlaylistCover
import com.tejasnair.mediaplayer.ui.components.PlaylistRowCorner
import com.tejasnair.mediaplayer.ui.components.countOf
import com.tejasnair.mediaplayer.ui.components.formatLongTime
import com.tejasnair.mediaplayer.ui.components.playlistCoverKey
import com.tejasnair.mediaplayer.ui.components.rememberCoverFlight

/** The library's playlists tab. */
@Composable
fun PlaylistsTab(
    playlists: List<PlaylistSummary>,
    listState: LazyListState,
    headerHeight: Dp,
    navController: NavController
) {
    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 14.dp, end = 14.dp, bottom = LocalDockPadding.current),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        item { Spacer(Modifier.height(headerHeight)) }
        items(playlists) { summary ->
            PlaylistCard(
                summary = summary,
                onClick = { navController.navigate("playlist/${summary.playlist.playlistId}") }
            )
        }
    }
}

@Composable
private fun PlaylistCard(summary: PlaylistSummary, onClick: () -> Unit) {
    val shape = RoundedCornerShape(24.dp)
    val flight = rememberCoverFlight(
        key = playlistCoverKey(summary.playlist.playlistId),
        corner = PlaylistRowCorner,
        otherCorner = PageCoverCorner
    )

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.86f))
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, shape)
            .clickable(onClickLabel = "Open playlist", onClick = onClick)
            .padding(10.dp)
    ) {
        PlaylistCover(
            summary = summary,
            modifier = flight.modifier
                .size(76.dp)
                .clip(RoundedCornerShape(flight.corner))
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = summary.playlist.playlistName,
                style = MaterialTheme.typography.titleMedium.copy(fontSize = 18.sp, lineHeight = 24.sp),
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = if (summary.songCount == 0) "no songs yet"
                else "${countOf(summary.songCount, "song")} · ${formatLongTime(summary.durationMs)}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 6.dp)
            )
        }
    }
}
