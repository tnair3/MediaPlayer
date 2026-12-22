package com.tejasnair.mediaplayer.ui.screens

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.tejasnair.mediaplayer.R
import com.tejasnair.mediaplayer.data.model.Song
import com.tejasnair.mediaplayer.ui.components.MetadataRow
import com.tejasnair.mediaplayer.ui.components.SongRow
import com.tejasnair.mediaplayer.ui.components.formatBytes
import com.tejasnair.mediaplayer.ui.components.formatTime
import com.tejasnair.mediaplayer.ui.viewmodel.LibraryViewModel
import com.tejasnair.mediaplayer.ui.viewmodel.PlaybackViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.time.Duration.Companion.milliseconds

// A queued song with its real position in the player's queue
private data class QueuedSong(val queueIndex: Int, val entryId: String, val song: Song)

/** The queue and song details, opened from the player. */
@Composable
fun QueueScreen(
    libraryViewModel: LibraryViewModel,
    playbackViewModel: PlaybackViewModel,
    onBack: () -> Unit
) {
    val allSongs by libraryViewModel.allSongs.collectAsState()
    val currentSong = allSongs.find { it.songId == playbackViewModel.currentSongId }
    val queue = playbackViewModel.currentQueue.mapIndexedNotNull { index, entry ->
        allSongs.find { it.songId == entry.songId }?.let { QueuedSong(index, entry.entryId, it) }
    }
    val fileSizeString = remember(currentSong?.filePath) {
        val size = getFileSize(currentSong?.filePath)
        if (size > 0) formatBytes(size) else "Unknown"
    }
    val scope = rememberCoroutineScope()
    val queueListState = rememberLazyListState()
    val detailsScrollState = rememberScrollState()

    var selectedTab by remember { mutableIntStateOf(0) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .safeDrawingPadding()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp, vertical = 4.dp)
                .padding(top = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            IconButton(onClick = onBack) {
                Icon(
                    painter = painterResource(R.drawable.chevron_left),
                    contentDescription = "Back to player",
                    tint = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.7f)
                )
            }

            Row {
                listOf("Up next", "Details").forEachIndexed { index, title ->
                    TextButton(onClick = { selectedTab = index }) {
                        Text(
                            text = title,
                            color = if (selectedTab == index) MaterialTheme.colorScheme.onBackground else MaterialTheme.colorScheme.onBackground.copy(alpha = 0.4f),
                            fontWeight = if (selectedTab == index) FontWeight.Bold else FontWeight.Normal
                        )
                    }
                }
            }

            Spacer(Modifier.size(48.dp))
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(MaterialTheme.colorScheme.onBackground.copy(alpha = 0.1f))
        )

        Crossfade(targetState = selectedTab, label = "TabTransition") { tab ->
            when (tab) {
                0 -> {
                    LazyColumn(state = queueListState, modifier = Modifier.fillMaxSize()) {
                        itemsIndexed(items = queue, key = { _, item -> item.entryId }) { index, item ->
                            val song = item.song
                            val isCurrent = item.queueIndex == playbackViewModel.currentQueueIndex
                            val upEnabled = index > 0
                            val downEnabled = index < queue.size - 1

                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 4.dp)
                                    .animateItem(
                                        placementSpec = spring(stiffness = Spring.StiffnessMediumLow),
                                        fadeInSpec = null,
                                        fadeOutSpec = spring(stiffness = Spring.StiffnessLow)
                                    )
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(
                                        if (isCurrent) MaterialTheme.colorScheme.onBackground.copy(alpha = 0.2f)
                                        else MaterialTheme.colorScheme.onBackground.copy(alpha = 0.07f)
                                    )
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(
                                        modifier = Modifier.padding(start = 8.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally
                                    ) {
                                        IconButton(
                                            onClick = {
                                                if (upEnabled) {
                                                    val firstVisible = queueListState.firstVisibleItemIndex
                                                    val firstOffset = queueListState.firstVisibleItemScrollOffset
                                                    playbackViewModel.moveQueueItem(item.queueIndex, queue[index - 1].queueIndex)
                                                    scope.launch {
                                                        delay(300.milliseconds)
                                                        queueListState.scrollToItem(firstVisible, firstOffset)
                                                    }
                                                }
                                            },
                                            modifier = Modifier.size(28.dp),
                                            enabled = upEnabled
                                        ) {
                                            Icon(
                                                painterResource(R.drawable.chevron_up), null,
                                                tint = if (upEnabled) MaterialTheme.colorScheme.onBackground else MaterialTheme.colorScheme.onBackground.copy(alpha = 0.2f),
                                                modifier = Modifier.size(20.dp)
                                            )
                                        }
                                        IconButton(
                                            onClick = {
                                                if (downEnabled) {
                                                    val firstVisible = queueListState.firstVisibleItemIndex
                                                    val firstOffset = queueListState.firstVisibleItemScrollOffset
                                                    playbackViewModel.moveQueueItem(item.queueIndex, queue[index + 1].queueIndex)
                                                    scope.launch {
                                                        delay(300.milliseconds)
                                                        queueListState.scrollToItem(firstVisible, firstOffset)
                                                    }
                                                }
                                            },
                                            modifier = Modifier.size(28.dp),
                                            enabled = downEnabled
                                        ) {
                                            Icon(
                                                painterResource(R.drawable.chevron_down), null,
                                                tint = if (downEnabled) MaterialTheme.colorScheme.onBackground else MaterialTheme.colorScheme.onBackground.copy(alpha = 0.2f),
                                                modifier = Modifier.size(20.dp)
                                            )
                                        }
                                    }

                                    Box(modifier = Modifier.weight(1f)) {
                                        SongRow(
                                            song = song,
                                            onClick = { playbackViewModel.playFromQueue(item.queueIndex) },
                                            showTrackNumbers = false
                                        )
                                    }

                                    IconButton(
                                        onClick = { playbackViewModel.removeFromQueue(item.queueIndex) },
                                        modifier = Modifier
                                            .padding(end = 8.dp)
                                            .size(40.dp)
                                    ) {
                                        Icon(
                                            painterResource(R.drawable.options_delete),
                                            contentDescription = "Remove",
                                            tint = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.5f),
                                            modifier = Modifier.size(24.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
                1 -> {
                    SelectionContainer {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .verticalScroll(detailsScrollState)
                                .padding(24.dp)
                        ) {
                            Text("Title: ${currentSong?.title ?: "Unknown"}", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onBackground)
                            Text("Album: ${currentSong?.album ?: "Unknown"} • ${currentSong?.albumArtists ?: "Unknown"}", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onBackground)
                            Text("Artist: ${currentSong?.artists ?: "Unknown"}", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onBackground)
                            Spacer(Modifier.height(4.dp))
                            MetadataRow("Year", currentSong?.year ?: "N/A")
                            MetadataRow("Duration", formatTime(currentSong?.duration ?: 0L))
                            MetadataRow("Disc", "${currentSong?.discNumber ?: 1}")
                            MetadataRow("Track", "${currentSong?.trackNumber ?: 1}")
                            Spacer(Modifier.height(16.dp))
                            Text("Technical Details", color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.5f), style = MaterialTheme.typography.labelMedium)
                            Spacer(Modifier.height(4.dp))
                            Text("Size: $fileSizeString", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.5f))
                            Text("Path: ${currentSong?.filePath}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.5f))
                        }
                    }
                }
            }
        }
    }
}

fun getFileSize(path: String?): Long {
    if (path == null) return 0L
    val file = java.io.File(path)
    return if (file.exists()) file.length() else 0L
}
