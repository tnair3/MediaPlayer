package com.tejasnair.mediaplayer.ui.screens

import android.media.MediaExtractor
import android.media.MediaFormat
import android.os.Build
import android.util.Log
import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalActivity
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.surfaceColorAtElevation
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableFloatState
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.media3.common.Player
import coil.compose.AsyncImage
import com.tejasnair.mediaplayer.R
import com.tejasnair.mediaplayer.data.model.Song
import com.tejasnair.mediaplayer.ui.components.SkipIndicator
import com.tejasnair.mediaplayer.ui.components.StyledDropdownItem
import com.tejasnair.mediaplayer.ui.components.WavySlider
import com.tejasnair.mediaplayer.ui.components.formatTime
import com.tejasnair.mediaplayer.ui.theme.FavouritePink
import com.tejasnair.mediaplayer.ui.viewmodel.LibraryViewModel
import com.tejasnair.mediaplayer.ui.viewmodel.PlaybackViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.math.BigDecimal
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.time.Duration.Companion.milliseconds

private const val SKIP_MS = 10_000

/** The file type shown under the seek bar, such as "flac". */
internal fun audioFormatLabel(filePath: String?): String =
    filePath?.substringAfterLast('.', missingDelimiterValue = "")?.lowercase().orEmpty()

/** A sample rate in kilohertz, such as "44.1 kHz", or null when it is not known. */
internal fun sampleRateLabel(hertz: Int?): String? {
    if (hertz == null || hertz <= 0) return null
    val kilohertz = BigDecimal(hertz).divide(BigDecimal(1000)).stripTrailingZeros().toPlainString()
    return "$kilohertz kHz"
}

/** What sits between the times under the seek bar, such as "flac · 44.1 kHz". */
internal fun audioDetailsLabel(filePath: String?, sampleRate: Int?): String =
    listOfNotNull(audioFormatLabel(filePath).ifEmpty { null }, sampleRateLabel(sampleRate))
        .joinToString(" · ")

private val sampleRates = ConcurrentHashMap<String, Int>()

/** Reads the sample rate from the file once, off the main thread. Null until read or if unknown. */
@Composable
internal fun rememberSampleRate(filePath: String?): Int? {
    val rate by produceState(initialValue = filePath?.let { sampleRates[it] }, filePath) {
        if (filePath == null) {
            value = null
            return@produceState
        }
        value = sampleRates[filePath] ?: withContext(Dispatchers.IO) { readSampleRate(filePath) }
            ?.also { sampleRates[filePath] = it }
    }
    return rate
}

private fun readSampleRate(filePath: String): Int? {
    val extractor = MediaExtractor()
    return try {
        extractor.setDataSource(filePath)
        (0 until extractor.trackCount)
            .map(extractor::getTrackFormat)
            .firstOrNull { it.getString(MediaFormat.KEY_MIME)?.startsWith("audio/") == true }
            ?.takeIf { it.containsKey(MediaFormat.KEY_SAMPLE_RATE) }
            ?.getInteger(MediaFormat.KEY_SAMPLE_RATE)
    } catch (e: Exception) {
        Log.w("NowPlayingScreen", "Could not read sample rate", e)
        null
    } finally {
        extractor.release()
    }
}

/** The full player, or a turntable for a vinyl. The queue, or the vinyl's tracks, opens over it and comes back with back or its own back button. */
@Composable
fun NowPlayingScreen(
    libraryViewModel: LibraryViewModel,
    playbackViewModel: PlaybackViewModel,
    cover: String?,
    onBackClick: () -> Unit,
    spin: MutableFloatState,
    artworkAlpha: () -> Float = { 1f },
    onArtworkPositioned: (LayoutCoordinates?) -> Unit = {}
) {
    val allSongs by libraryViewModel.allSongs.collectAsState()
    val currentSong = allSongs.find { it.songId == playbackViewModel.currentSongId }
    var showQueue by rememberSaveable { mutableStateOf(false) }

    val side = playbackViewModel.playingSide
    val vinyls by libraryViewModel.vinylSummaries.collectAsState()
    val vinyl = side?.let { playing -> vinyls.find { it.vinyl.vinylId == playing.vinylId } }
    val songsById = remember(allSongs) { allSongs.associateBy { it.songId } }

    HideStatusBar()
    BackHandler(enabled = showQueue) { showQueue = false }

    // The queue slides up over the player, which stays still underneath until it is covered
    AnimatedContent(
        targetState = showQueue,
        transitionSpec = {
            if (targetState) {
                (slideInVertically { it } togetherWith ExitTransition.KeepUntilTransitionsFinished)
                    .apply { targetContentZIndex = 1f }
            } else {
                (EnterTransition.None togetherWith slideOutVertically { it })
                    .apply { targetContentZIndex = -1f }
            }
        },
        label = "playerOrQueue",
        modifier = Modifier.fillMaxSize()
    ) { isQueue ->
        // Each page draws its own background, so nothing shows through while one slides over the other
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
        ) {
            PlayerBackdrop(artUri = cover)

            if (isQueue && vinyl != null) {
                SideTracksScreen(
                    sideName = vinyl.sides.find { it.sideId == side.sideId }?.name ?: "this side",
                    songsById = songsById,
                    playbackViewModel = playbackViewModel,
                    onBack = { showQueue = false }
                )
            } else if (isQueue) {
                QueueScreen(
                    libraryViewModel = libraryViewModel,
                    playbackViewModel = playbackViewModel,
                    onBack = { showQueue = false }
                )
            } else if (vinyl != null) {
                VinylPlayerPage(
                    summary = vinyl,
                    songsById = songsById,
                    cover = cover,
                    playbackViewModel = playbackViewModel,
                    onClose = onBackClick,
                    onOpenTracks = { showQueue = true },
                    spin = spin,
                    labelAlpha = artworkAlpha,
                    onLabelPositioned = onArtworkPositioned
                )
            } else {
                PlayerPage(
                    song = currentSong,
                    libraryViewModel = libraryViewModel,
                    playbackViewModel = playbackViewModel,
                    onClose = onBackClick,
                    onOpenQueue = { showQueue = true },
                    artworkAlpha = artworkAlpha,
                    onArtworkPositioned = onArtworkPositioned
                )
            }
        }
    }
}

@Composable
private fun HideStatusBar() {
    val window = LocalActivity.current?.window ?: return
    DisposableEffect(window) {
        val controller = WindowCompat.getInsetsController(window, window.decorView)
        controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        controller.hide(WindowInsetsCompat.Type.statusBars())
        onDispose { controller.show(WindowInsetsCompat.Type.statusBars()) }
    }
}

/**
 * A blurred copy of the cover fading into the background. Blur needs Android 12, so older phones
 * get a glow in the song's colour instead.
 */
@Composable
private fun PlayerBackdrop(artUri: String?) {
    val background = MaterialTheme.colorScheme.background
    val glow = MaterialTheme.colorScheme.primary

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        if (artUri != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            // Wider than the screen, so the blur's faded edges fall outside it.
            // The fade goes inside the blur: outside, it would cut the blur off at the image's edges
            AsyncImage(
                model = artUri,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .wrapContentSize(Alignment.TopStart, unbounded = true)
                    .offset(x = -maxWidth * 0.18f, y = -maxHeight * 0.07f)
                    .size(width = maxWidth * 1.36f, height = maxHeight * 0.73f)
                    .blur(64.dp, BlurredEdgeTreatment.Unbounded)
                    .alpha(0.62f)
            )
        } else {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .drawBehind {
                        drawRect(
                            Brush.radialGradient(
                                colors = listOf(glow.copy(alpha = 0.32f), Color.Transparent),
                                center = Offset(size.width / 2, size.height * 0.3f),
                                radius = size.width
                            )
                        )
                    }
            )
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0f to background.copy(alpha = 0.25f),
                        0.45f to background.copy(alpha = 0.6f),
                        0.72f to background
                    )
                )
        )

        Box(
            modifier = Modifier
                .fillMaxSize()
                .playerDots(MaterialTheme.colorScheme.primary)
        )
    }
}

/** Dots that fade out from behind the cover, drawn over the backdrop. */
internal fun Modifier.playerDots(colour: Color): Modifier = drawWithCache {
    val spacing = 18.dp.toPx()
    val radius = 1.1.dp.toPx()
    val centre = Offset(size.width / 2, 230.dp.toPx())
    val reachX = size.width * 0.85f
    val reachY = 380.dp.toPx()
    val width = size.width

    // Each dot with its opacity: solid near the cover, gone at the edge of the oval
    val dots = buildList {
        var y = spacing / 2
        while (y < centre.y + reachY) {
            var x = spacing / 2
            while (x < width) {
                val distance = hypot((x - centre.x) / reachX, (y - centre.y) / reachY)
                val fade = ((1f - distance) / 0.7f).coerceIn(0f, 1f)
                if (fade > 0.02f) add(Offset(x, y) to 0.6f * fade)
                x += spacing
            }
            y += spacing
        }
    }

    onDrawBehind {
        dots.forEach { (position, alpha) -> drawCircle(colour, radius, position, alpha) }
    }
}

@Composable
private fun PlayerPage(
    song: Song?,
    libraryViewModel: LibraryViewModel,
    playbackViewModel: PlaybackViewModel,
    onClose: () -> Unit,
    onOpenQueue: () -> Unit,
    artworkAlpha: () -> Float,
    onArtworkPositioned: (LayoutCoordinates?) -> Unit
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .fillMaxSize()
            .safeDrawingPadding()
            .padding(start = 24.dp, end = 24.dp, top = 8.dp, bottom = 16.dp)
    ) {
        var showDetails by remember { mutableStateOf(false) }
        if (showDetails && song != null) {
            SongDetailsDialog(song = song, onDismiss = { showDetails = false })
        }

        TopRow(
            album = song?.album.orEmpty(),
            onClose = onClose,
            onShowDetails = { showDetails = true },
            onClearQueue = {
                playbackViewModel.dismissQueue()
                onClose()
            }
        )

        // Sits right under the top row, with any spare height left at the bottom
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) {
            Artwork(
                song = song,
                playbackViewModel = playbackViewModel,
                artworkAlpha = artworkAlpha,
                onPositioned = onArtworkPositioned
            )

            SongInfo(
                song = song,
                onToggleFavourite = { song?.songId?.let(libraryViewModel::toggleFavourite) },
                modifier = Modifier.padding(top = 24.dp)
            )

            SeekBar(
                song = song,
                playbackViewModel = playbackViewModel,
                modifier = Modifier.padding(top = 8.dp)
            )

            MainButtons(
                playbackViewModel = playbackViewModel,
                modifier = Modifier.padding(top = 12.dp)
            )

            ToggleButtons(
                playbackViewModel = playbackViewModel,
                onOpenQueue = onOpenQueue,
                modifier = Modifier.padding(top = 12.dp)
            )
        }
    }
}

// Top

@Composable
private fun TopRow(
    album: String,
    onClose: () -> Unit,
    onShowDetails: () -> Unit,
    onClearQueue: () -> Unit
) {
    var showMenu by remember { mutableStateOf(false) }

    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
        PlayerRoundButton(iconRes = R.drawable.chevron_down, contentDescription = "Close player", onClick = onClose)

        Text(
            text = album,
            style = MaterialTheme.typography.labelLarge.copy(fontSize = 15.sp),
            color = MaterialTheme.colorScheme.onBackground,
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = 12.dp)
        )

        Box {
            PlayerRoundButton(iconRes = R.drawable.options, contentDescription = "More options", onClick = { showMenu = true })

            DropdownMenu(
                expanded = showMenu,
                onDismissRequest = { showMenu = false },
                offset = DpOffset(x = (-10).dp, y = 0.dp),
                shape = RoundedCornerShape(20.dp),
                containerColor = MaterialTheme.colorScheme.surfaceColorAtElevation(8.dp)
            ) {
                StyledDropdownItem(
                    icon = R.drawable.info,
                    label = "Song details",
                    tint = MaterialTheme.colorScheme.onSurface
                ) {
                    showMenu = false
                    onShowDetails()
                }
                StyledDropdownItem(
                    icon = R.drawable.options_delete,
                    label = "Clear queue",
                    tint = MaterialTheme.colorScheme.error
                ) {
                    showMenu = false
                    onClearQueue()
                }
            }
        }
    }
}

@Composable
internal fun PlayerRoundButton(iconRes: Int, contentDescription: String, onClick: () -> Unit) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(48.dp)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.8f))
            .clickable(role = Role.Button, onClick = onClick)
    ) {
        Icon(
            painter = painterResource(iconRes),
            contentDescription = contentDescription,
            tint = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.size(22.dp)
        )
    }
}

// Artwork

/** Double tap either side to skip 10 seconds. Swipe sideways to change song. */
@Composable
private fun ColumnScope.Artwork(
    song: Song?,
    playbackViewModel: PlaybackViewModel,
    artworkAlpha: () -> Float,
    onPositioned: (LayoutCoordinates?) -> Unit
) {
    val scope = rememberCoroutineScope()

    // While the queue is open the cover is gone, so there is nothing for it to fly to
    val reportPosition by rememberUpdatedState(onPositioned)
    DisposableEffect(Unit) { onDispose { reportPosition(null) } }
    val swipeThreshold = with(LocalDensity.current) { 96.dp.toPx() }
    var offsetX by remember { mutableFloatStateOf(0f) }
    var showSkipBack by remember { mutableStateOf(false) }
    var showSkipForward by remember { mutableStateOf(false) }

    LaunchedEffect(showSkipBack) {
        if (showSkipBack) {
            delay(600.milliseconds)
            showSkipBack = false
        }
    }
    LaunchedEffect(showSkipForward) {
        if (showSkipForward) {
            delay(600.milliseconds)
            showSkipForward = false
        }
    }

    val shape = RoundedCornerShape(32.dp)

    Box(
        modifier = Modifier
            .padding(top = 16.dp)
            // Shrinks on short screens so the buttons always fit
            .weight(1f, fill = false)
            .aspectRatio(1f, matchHeightConstraintsFirst = true)
            .onGloballyPositioned { reportPosition(it) }
            .graphicsLayer {
                translationX = offsetX
                alpha = artworkAlpha() * (1f - (abs(offsetX) / (swipeThreshold * 4f)).coerceAtMost(0.5f))
            }
            .shadow(elevation = 18.dp, shape = shape)
            .clip(shape)
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .pointerInput(Unit) {
                detectTapGestures(
                    onDoubleTap = { offset ->
                        if (offset.x < size.width / 2) {
                            playbackViewModel.incrementSong(-SKIP_MS)
                            showSkipBack = true
                        } else {
                            playbackViewModel.incrementSong(SKIP_MS)
                            showSkipForward = true
                        }
                    }
                )
            }
            .pointerInput(playbackViewModel.canSkip) {
                if (!playbackViewModel.canSkip) return@pointerInput
                detectHorizontalDragGestures(
                    onDragEnd = {
                        if (offsetX > swipeThreshold) playbackViewModel.skipToPreviousForce()
                        else if (offsetX < -swipeThreshold) playbackViewModel.skipToNext()
                        scope.launch { animate(offsetX, 0f) { value, _ -> offsetX = value } }
                    }
                ) { change, dragAmount ->
                    change.consume()
                    offsetX += dragAmount
                }
            }
            .semantics {
                contentDescription = song?.let { "${it.album} cover" } ?: "Cover"
                customActions = listOf(
                    CustomAccessibilityAction("Back 10 seconds") { playbackViewModel.incrementSong(-SKIP_MS); true },
                    CustomAccessibilityAction("Forward 10 seconds") { playbackViewModel.incrementSong(SKIP_MS); true }
                )
            }
    ) {
        AsyncImage(
            model = song?.songArtUri,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )
        SkipIndicator(visible = showSkipBack, text = "-10s", alignment = Alignment.CenterStart)
        SkipIndicator(visible = showSkipForward, text = "+10s", alignment = Alignment.CenterEnd)
    }
}

// Song details and seek bar

@Composable
private fun SongInfo(song: Song?, onToggleFavourite: () -> Unit, modifier: Modifier = Modifier) {
    val isFavourite = song?.isFavourite == true

    Row(verticalAlignment = Alignment.CenterVertically, modifier = modifier.fillMaxWidth()) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = song?.title.orEmpty(),
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 1,
                modifier = Modifier.basicMarquee()
            )
            Text(
                text = song?.artists.orEmpty(),
                style = MaterialTheme.typography.bodyLarge.copy(fontSize = 15.sp),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 4.dp)
            )
        }

        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .padding(start = 12.dp)
                .size(50.dp)
                .clip(RoundedCornerShape(18.dp))
                .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                .clickable(role = Role.Button, onClick = onToggleFavourite)
        ) {
            Icon(
                painter = painterResource(
                    if (isFavourite) R.drawable.song_favourite_true else R.drawable.song_favourite
                ),
                contentDescription = if (isFavourite) "Remove from favourites" else "Add to favourites",
                tint = if (isFavourite) FavouritePink else MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.size(23.dp)
            )
        }
    }
}

@Composable
private fun SeekBar(song: Song?, playbackViewModel: PlaybackViewModel, modifier: Modifier = Modifier) {
    val position = playbackViewModel.currentPosition
    val duration = playbackViewModel.duration
    val labelStyle = MaterialTheme.typography.labelMedium
    val labelColour = MaterialTheme.colorScheme.onSurfaceVariant
    val sampleRate = rememberSampleRate(song?.filePath)

    Column(modifier = modifier.fillMaxWidth()) {
        WavySlider(
            positionMs = position,
            durationMs = duration,
            isPlaying = playbackViewModel.isPlaying,
            onSeek = playbackViewModel::seekTo,
            colour = MaterialTheme.colorScheme.primary,
            trackColour = MaterialTheme.colorScheme.outlineVariant
        )

        Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
            Text(formatTime(position), style = labelStyle, color = labelColour)
            Text(audioDetailsLabel(song?.filePath, sampleRate), style = labelStyle, color = labelColour)
            Text(formatTime(duration), style = labelStyle, color = labelColour)
        }
    }
}

// Buttons

@Composable
private fun MainButtons(playbackViewModel: PlaybackViewModel, modifier: Modifier = Modifier) {
    val isPlaying = playbackViewModel.isPlaying
    val duration = playbackViewModel.duration
    val hasFinished = !isPlaying && duration in 1..playbackViewModel.currentPosition
    val hasNext = playbackViewModel.canSkip &&
            (playbackViewModel.currentQueueIndex < playbackViewModel.currentQueue.lastIndex ||
                    playbackViewModel.repeatMode == Player.REPEAT_MODE_ALL)

    // The play button is a rounded square while playing and a circle while paused
    val playCorner by animateDpAsState(if (isPlaying) 26.dp else 41.dp, label = "playCorner")
    val sideColour = MaterialTheme.colorScheme.secondaryContainer
    val onSideColour = MaterialTheme.colorScheme.onSecondaryContainer

    Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = modifier
            .fillMaxWidth()
            .height(82.dp)
    ) {
        PlayerButton(
            iconRes = R.drawable.song_previous,
            contentDescription = "Previous song",
            onClick = playbackViewModel::skipToPrevious,
            enabled = playbackViewModel.canSkip,
            shape = CircleShape,
            colour = sideColour,
            contentColour = onSideColour,
            iconSize = 28,
            modifier = Modifier.weight(1f)
        )
        PlayerButton(
            iconRes = when {
                isPlaying -> R.drawable.song_pause
                hasFinished -> R.drawable.song_restart
                else -> R.drawable.song_play
            },
            contentDescription = when {
                isPlaying -> "Pause"
                hasFinished -> "Play again"
                else -> "Play"
            },
            onClick = playbackViewModel::togglePlayPause,
            shape = RoundedCornerShape(playCorner),
            colour = MaterialTheme.colorScheme.primary,
            contentColour = MaterialTheme.colorScheme.onPrimary,
            iconSize = 32,
            modifier = Modifier.weight(1.35f)
        )
        PlayerButton(
            iconRes = R.drawable.song_next,
            contentDescription = "Next song",
            onClick = playbackViewModel::skipToNext,
            enabled = hasNext,
            shape = CircleShape,
            colour = sideColour,
            contentColour = onSideColour,
            iconSize = 28,
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun ToggleButtons(
    playbackViewModel: PlaybackViewModel,
    onOpenQueue: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isShuffleOn = playbackViewModel.isShuffleOn
    val repeatMode = playbackViewModel.repeatMode
    val outer = 29.dp
    val inner = 8.dp

    Row(
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        modifier = modifier
            .fillMaxWidth()
            .height(58.dp)
    ) {
        ToggleButton(
            iconRes = R.drawable.song_shuffle,
            contentDescription = "Shuffle",
            state = if (isShuffleOn) "On" else "Off",
            isOn = isShuffleOn,
            onClick = playbackViewModel::toggleShuffle,
            enabled = playbackViewModel.canSkip,
            shape = RoundedCornerShape(topStart = outer, bottomStart = outer, topEnd = inner, bottomEnd = inner),
            modifier = Modifier.weight(1f)
        )
        ToggleButton(
            iconRes = when (repeatMode) {
                Player.REPEAT_MODE_ALL -> R.drawable.song_repeat_all
                Player.REPEAT_MODE_ONE -> R.drawable.song_repeat_one
                else -> R.drawable.song_repeat_off
            },
            contentDescription = "Loop",
            state = when (repeatMode) {
                Player.REPEAT_MODE_ALL -> "All songs"
                Player.REPEAT_MODE_ONE -> "This song"
                else -> "Off"
            },
            isOn = repeatMode != Player.REPEAT_MODE_OFF,
            onClick = playbackViewModel::toggleRepeatMode,
            enabled = playbackViewModel.canSkip,
            shape = RoundedCornerShape(inner),
            modifier = Modifier.weight(1f)
        )
        ToggleButton(
            iconRes = R.drawable.song_queue,
            contentDescription = "Queue",
            state = null,
            isOn = false,
            onClick = onOpenQueue,
            shape = RoundedCornerShape(topStart = inner, bottomStart = inner, topEnd = outer, bottomEnd = outer),
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun ToggleButton(
    iconRes: Int,
    contentDescription: String,
    state: String?,
    isOn: Boolean,
    onClick: () -> Unit,
    shape: Shape,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    val colour by animateColorAsState(
        if (isOn) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHigh,
        label = "toggleColour"
    )
    val contentColour by animateColorAsState(
        if (isOn) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
        label = "toggleContent"
    )

    PlayerButton(
        iconRes = iconRes,
        contentDescription = contentDescription,
        onClick = onClick,
        shape = shape,
        colour = colour,
        contentColour = contentColour,
        iconSize = 23,
        enabled = enabled,
        modifier = modifier.semantics { if (state != null) stateDescription = state }
    )
}

@Composable
private fun PlayerButton(
    iconRes: Int,
    contentDescription: String,
    onClick: () -> Unit,
    shape: Shape,
    colour: Color,
    contentColour: Color,
    iconSize: Int,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .fillMaxHeight()
            .clip(shape)
            .background(colour)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
    ) {
        Icon(
            painter = painterResource(iconRes),
            contentDescription = contentDescription,
            tint = contentColour.copy(alpha = if (enabled) 1f else 0.35f),
            modifier = Modifier.size(iconSize.dp)
        )
    }
}
