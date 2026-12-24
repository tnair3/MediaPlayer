package com.tejasnair.mediaplayer.ui.screens

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableFloatState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tejasnair.mediaplayer.R
import com.tejasnair.mediaplayer.data.model.SideSummary
import com.tejasnair.mediaplayer.data.model.Song
import com.tejasnair.mediaplayer.data.model.VinylSummary
import com.tejasnair.mediaplayer.ui.components.formatTime
import com.tejasnair.mediaplayer.ui.viewmodel.PlaybackViewModel
import com.tejasnair.mediaplayer.ui.viewmodel.QueueSource

/** How fast the record turns while it is wound along, compared to playing. */
private const val WIND_SPIN = 6f

/** The time into a side, from the time into one of its tracks. */
internal fun timeIntoSide(lengths: List<Long>, track: Int, positionMs: Long): Long =
    lengths.take(track.coerceAtLeast(0)).sum() + positionMs.coerceIn(0L, lengths.getOrElse(track) { 0L })

/** The player while a side of a vinyl plays: a turntable, with flip and restart in place of skipping. */
@Composable
internal fun VinylPlayerPage(
    summary: VinylSummary,
    songsById: Map<String, Song>,
    cover: String?,
    playbackViewModel: PlaybackViewModel,
    onClose: () -> Unit,
    onOpenTracks: () -> Unit,
    spin: MutableFloatState,
    labelAlpha: () -> Float,
    onLabelPositioned: (LayoutCoordinates?) -> Unit
) {
    val flipping = playbackViewModel.flippingTo
    val flip = rememberFlip(isFlipping = flipping != null)
    val isPastHalfway by remember { derivedStateOf { flip.value >= 0.5f } }

    // The new side's details come in as it turns to face the front
    val next = flipping.takeIf { isPastHalfway }
    val queue = playbackViewModel.currentQueue
    val songs = next?.songs ?: remember(queue, songsById) { queue.mapNotNull { songsById[it.songId] } }
    val lengths = songs.map { it.duration }
    val length = lengths.sum()

    val winder = remember { SideWinder() }
    var playsAfterWinding by remember { mutableStateOf(false) }
    val hasFinished = playbackViewModel.hasFinished && next == null && !winder.isWinding
    // The music pauses while winding, but the buttons shouldn't flicker
    val isPlaying = if (winder.isWinding) playsAfterWinding else playbackViewModel.isPlaying && flipping == null

    val playingTrack = playbackViewModel.currentQueueIndex.coerceAtLeast(0)
    val time = when {
        next != null -> 0L
        winder.isWinding -> winder.timeMs
        hasFinished -> length
        else -> timeIntoSide(lengths, playingTrack, playbackViewModel.currentPosition)
    }
    val progress = if (length > 0) time / length.toFloat() else 0f
    val track = when {
        next != null -> 0
        winder.isWinding -> trackAt(lengths, time).first
        else -> playingTrack
    }

    val sideId = next?.source?.sideId ?: playbackViewModel.playingSide?.sideId
    val sideName = summary.sides.find { it.sideId == sideId }?.name ?: "this side"
    fun songsOn(side: SideSummary?) = side?.songIds.orEmpty().mapNotNull { songsById[it] }
    val nextSide = sideId?.let(summary::sideAfter)?.takeIf { songsOn(it).isNotEmpty() }
    // With two sides, flipping either way gives the same one
    val previousSide = sideId?.let(summary::sideBefore)?.takeIf { it != nextSide && songsOn(it).isNotEmpty() }

    fun endWinding(timeMs: Long, play: Boolean) {
        val (newTrack, position) = trackAt(lengths, timeMs)
        playbackViewModel.endWinding(newTrack, position, play)
    }

    suspend fun wind(direction: Int) {
        if (winder.isWinding) return // The other button is already held
        playsAfterWinding = playbackViewModel.startWinding()
        winder.wind(direction, fromMs = time, lengthMs = length) { endWinding(it, playsAfterWinding) }
    }

    fun step(deltaMs: Long) =
        endWinding(windTime(time.toFloat(), deltaMs.toFloat(), length).toLong(), playbackViewModel.startWinding())

    fun flipTo(side: SideSummary, isBack: Boolean) = playbackViewModel.flipTo(
        songs = songsOn(side),
        source = QueueSource.vinyl(summary.vinyl.vinylId, side.sideId),
        isBack = isBack
    )

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .fillMaxSize()
            .safeDrawingPadding()
            .padding(start = 24.dp, end = 24.dp, top = 8.dp, bottom = 16.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            PlayerRoundButton(R.drawable.chevron_down, "Close player", onClose)
            Text(
                text = summary.vinyl.title,
                style = MaterialTheme.typography.labelLarge.copy(fontSize = 15.sp),
                color = MaterialTheme.colorScheme.onBackground,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 12.dp)
            )
            PlayerRoundButton(R.drawable.song_list, "Track list", onOpenTracks)
        }

        Box(
            modifier = Modifier
                .padding(top = 14.dp)
                // Shrinks on short screens so the buttons always fit
                .weight(1f, fill = false)
                .aspectRatio(1f, matchHeightConstraintsFirst = true)
        ) {
            Turntable(
                cover = cover,
                speed = if (winder.isWinding) winder.direction * WIND_SPIN else if (isPlaying) 1f else 0f,
                isDown = isPlaying || winder.isWinding,
                progress = progress,
                flip = flip,
                isFlippingBack = flipping?.isBack == true,
                spin = spin,
                labelAlpha = labelAlpha,
                onLabelPositioned = onLabelPositioned,
                modifier = Modifier.fillMaxSize()
            )
            // In the corners that the round record leaves free
            WindButton(
                isForward = false,
                enabled = flipping == null,
                onWind = { wind(-1) },
                onStep = { step(-WIND_STEP_MS) },
                modifier = Modifier.align(Alignment.BottomStart)
            )
            WindButton(
                isForward = true,
                enabled = flipping == null && !hasFinished,
                onWind = { wind(1) },
                onStep = { step(WIND_STEP_MS) },
                modifier = Modifier.align(Alignment.BottomEnd)
            )
        }

        val song = songs.getOrNull(track)
        SideInfo(
            place = if (hasFinished) "${summary.vinyl.title} · ${songs.size} of ${songs.size} played"
            else "$sideName · track ${track + 1} of ${songs.size}",
            title = if (hasFinished) "end of $sideName" else song?.title.orEmpty(),
            detail = when {
                !hasFinished -> song?.artists.orEmpty()
                nextSide == null -> "That's the whole record"
                else -> "Up next: ${songsOn(nextSide).first().title}"
            },
            modifier = Modifier.padding(top = 18.dp)
        )
        SideProgressBar(
            lengths = lengths,
            timeMs = time,
            sideName = sideName,
            modifier = Modifier.padding(top = 20.dp)
        )
        SideButtons(
            isPlaying = isPlaying,
            hasFinished = hasFinished,
            sideName = sideName,
            previousSide = previousSide,
            nextSide = nextSide,
            onRestart = { playbackViewModel.playFromQueue(0) },
            onTogglePlay = playbackViewModel::togglePlayPause,
            onFlip = ::flipTo,
            enabled = flipping == null && !winder.isWinding,
            modifier = Modifier.padding(top = 20.dp)
        )
    }
}

@Composable
private fun SideInfo(place: String, title: String, detail: String, modifier: Modifier) {
    val colours = MaterialTheme.colorScheme
    Column(modifier = modifier.fillMaxWidth()) {
        Text(
            text = place,
            style = MaterialTheme.typography.labelMedium.copy(fontSize = 13.sp),
            color = colours.primary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = title,
            style = MaterialTheme.typography.headlineMedium,
            color = colours.onBackground,
            maxLines = 1,
            modifier = Modifier
                .padding(top = 6.dp)
                .basicMarquee()
        )
        Text(
            text = detail,
            style = MaterialTheme.typography.bodyLarge.copy(fontSize = 15.sp),
            color = colours.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 4.dp)
        )
    }
}

/** The side as one bar, split into its tracks. It only shows the progress, as a side plays straight through. */
@Composable
private fun SideProgressBar(
    lengths: List<Long>,
    timeMs: Long,
    sideName: String,
    modifier: Modifier
) {
    val colours = MaterialTheme.colorScheme
    val length = lengths.sum()

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            // Long sides have too many tracks for wide gaps
            horizontalArrangement = Arrangement.spacedBy(if (lengths.size > 20) 1.dp else 4.dp),
            modifier = Modifier
                .fillMaxWidth()
                .semantics {
                    contentDescription = "Progress through $sideName"
                    stateDescription = "${formatTime(timeMs)} of ${formatTime(length)}"
                    progressBarRangeInfo = ProgressBarRangeInfo(if (length > 0) timeMs / length.toFloat() else 0f, 0f..1f)
                }
        ) {
            var start = 0L
            lengths.forEach { track ->
                val played = if (track > 0) ((timeMs - start) / track.toFloat()).coerceIn(0f, 1f) else 0f
                start += track
                Box(
                    modifier = Modifier
                        .weight(track.coerceAtLeast(1L).toFloat())
                        .height(12.dp)
                        .clip(CircleShape)
                        .background(colours.outlineVariant)
                ) {
                    Box(modifier = Modifier.fillMaxWidth(played).fillMaxHeight().background(colours.primary, CircleShape))
                }
            }
        }
        Row(
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 9.dp)
        ) {
            val style = MaterialTheme.typography.labelMedium
            Text("${formatTime(timeMs)} into $sideName", style = style, color = colours.onSurfaceVariant)
            Text(formatTime(length), style = style, color = colours.onSurfaceVariant)
        }
    }
}

/**
 * Restart, play and flip. With more than two sides there is a flip each way, and restart moves below.
 * At the end of a side play goes away, as there is nothing left to play on it.
 */
@Composable
private fun SideButtons(
    isPlaying: Boolean,
    hasFinished: Boolean,
    sideName: String,
    previousSide: SideSummary?,
    nextSide: SideSummary?,
    onRestart: () -> Unit,
    onTogglePlay: () -> Unit,
    onFlip: (side: SideSummary, isBack: Boolean) -> Unit,
    enabled: Boolean,
    modifier: Modifier
) {
    val colours = MaterialTheme.colorScheme
    val hasBothWays = previousSide != null
    // The play button is a rounded square while playing and a circle while paused
    val playCorner by animateDpAsState(if (isPlaying) 26.dp else 41.dp, label = "playCorner")

    @Composable
    fun Restart(showLabel: Boolean, modifier: Modifier) = SideButton(
        iconRes = R.drawable.song_restart,
        label = "Restart $sideName",
        showLabel = showLabel,
        shape = RoundedCornerShape(26.dp),
        colour = colours.surfaceContainerHigh,
        contentColour = colours.onSurface,
        onClick = onRestart,
        enabled = enabled,
        modifier = modifier
    )

    Column(verticalArrangement = Arrangement.spacedBy(12.dp), modifier = modifier.fillMaxWidth()) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(82.dp)
        ) {
            if (previousSide != null) {
                SideButton(
                    iconRes = R.drawable.song_flip,
                    label = "Flip back to ${previousSide.name}",
                    shownLabel = previousSide.name,
                    showLabel = true,
                    isMirrored = true,
                    shape = CircleShape,
                    colour = colours.secondaryContainer,
                    contentColour = colours.onSecondaryContainer,
                    onClick = { onFlip(previousSide, true) },
                    enabled = enabled,
                    modifier = Modifier.weight(1f)
                )
            } else {
                Restart(showLabel = hasFinished, Modifier.weight(if (hasFinished) 1f else 0.8f))
            }
            if (!hasFinished) {
                SideButton(
                    iconRes = if (isPlaying) R.drawable.song_pause else R.drawable.song_play,
                    label = if (isPlaying) "Lift the needle" else "Drop the needle",
                    showLabel = false,
                    shape = RoundedCornerShape(playCorner),
                    colour = colours.primary,
                    contentColour = colours.onPrimary,
                    onClick = onTogglePlay,
                    enabled = enabled,
                    iconSize = 32,
                    modifier = Modifier.weight(if (hasBothWays) 1f else 1.35f)
                )
            }
            if (nextSide != null) {
                SideButton(
                    iconRes = R.drawable.song_flip,
                    label = "Flip to ${nextSide.name}",
                    shownLabel = if (hasBothWays) nextSide.name else "Flip to ${nextSide.name}",
                    showLabel = true,
                    shape = CircleShape,
                    colour = if (hasFinished) colours.primary else colours.secondaryContainer,
                    contentColour = if (hasFinished) colours.onPrimary else colours.onSecondaryContainer,
                    onClick = { onFlip(nextSide, false) },
                    enabled = enabled,
                    modifier = Modifier.weight(if (hasBothWays || hasFinished) 1f else 2f)
                )
            }
        }
        if (hasBothWays) Restart(showLabel = true, Modifier.fillMaxWidth().height(58.dp))
    }
}

/** [label] is what screen readers say. Give [shownLabel] when there is only room for less. */
@Composable
private fun SideButton(
    iconRes: Int,
    label: String,
    showLabel: Boolean,
    shape: Shape,
    colour: Color,
    contentColour: Color,
    onClick: () -> Unit,
    enabled: Boolean,
    modifier: Modifier,
    shownLabel: String = label,
    isMirrored: Boolean = false,
    iconSize: Int = 23
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
        modifier = modifier
            .fillMaxHeight()
            .clip(shape)
            .background(colour)
            .clickable(enabled = enabled, onClickLabel = label, role = Role.Button, onClick = onClick)
            .padding(horizontal = 12.dp)
    ) {
        Icon(
            painter = painterResource(iconRes),
            contentDescription = if (showLabel) null else label,
            tint = contentColour,
            modifier = Modifier
                .size(iconSize.dp)
                .graphicsLayer { scaleX = if (isMirrored) -1f else 1f }
        )
        if (showLabel) {
            Spacer(Modifier.width(9.dp))
            Text(
                text = shownLabel,
                style = MaterialTheme.typography.labelLarge.copy(fontSize = 15.sp),
                fontWeight = FontWeight.SemiBold,
                color = contentColour,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false)
            )
        }
    }
}
