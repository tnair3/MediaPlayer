package com.tejasnair.mediaplayer.ui.screens

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import com.tejasnair.mediaplayer.R
import com.tejasnair.mediaplayer.data.model.PinType
import com.tejasnair.mediaplayer.data.model.SideDraft
import com.tejasnair.mediaplayer.data.model.Song
import com.tejasnair.mediaplayer.data.model.Vinyl
import com.tejasnair.mediaplayer.data.model.VinylDraft
import com.tejasnair.mediaplayer.data.model.VinylSummary
import com.tejasnair.mediaplayer.ui.components.DeleteConfirmationDialog
import com.tejasnair.mediaplayer.ui.components.DialogButtons
import com.tejasnair.mediaplayer.ui.components.DialogCard
import com.tejasnair.mediaplayer.ui.components.FeatureVinylButton
import com.tejasnair.mediaplayer.ui.components.HeaderButton
import com.tejasnair.mediaplayer.ui.components.SongSheet
import com.tejasnair.mediaplayer.ui.components.StatusBarFade
import com.tejasnair.mediaplayer.ui.components.StyledDropdownItem
import com.tejasnair.mediaplayer.ui.components.countOf
import com.tejasnair.mediaplayer.ui.components.formatLongTime
import com.tejasnair.mediaplayer.ui.components.headerScroll
import com.tejasnair.mediaplayer.ui.navigation.openAlbum
import com.tejasnair.mediaplayer.ui.navigation.openVinyl
import com.tejasnair.mediaplayer.ui.theme.SongTheme
import com.tejasnair.mediaplayer.ui.theme.rememberArtworkSeed
import com.tejasnair.mediaplayer.ui.viewmodel.LibraryViewModel
import com.tejasnair.mediaplayer.ui.viewmodel.PlaybackViewModel
import com.tejasnair.mediaplayer.ui.viewmodel.QueueSource
import kotlinx.coroutines.launch

private const val EDIT_MILLIS = 440

/**
 * How far the page has changed from showing the vinyl, at 0, to editing it, at 1. Read [value] while
 * drawing or laying out, and the others while composing, as those only change at the ends.
 */
internal class EditProgress(val isEditing: Boolean, val value: () -> Float, showsPage: () -> Boolean, showsEditor: () -> Boolean) {
    val showsPage by derivedStateOf(showsPage)
    val showsEditor by derivedStateOf(showsEditor)
    val isDone get() = isEditing && !showsPage
}

/**
 * A vinyl's page, which changes in place to edit it. Nothing is saved until Save is pressed.
 * [vinylId] is null for a new vinyl. With [opensInEditor], it closes when the editing is finished.
 */
@Composable
fun VinylScreen(
    vinylId: String?,
    libraryViewModel: LibraryViewModel,
    playbackViewModel: PlaybackViewModel,
    navController: NavController,
    onOpenPlayer: () -> Unit,
    opensInEditor: Boolean = vinylId == null,
    onEditingChange: (Boolean) -> Unit = {}
) {
    val summaries by libraryViewModel.vinylSummaries.collectAsState()
    val summary = summaries.find { it.vinyl.vinylId == vinylId }
    val songsBySide by remember(vinylId) { libraryViewModel.getSongsBySide(vinylId.orEmpty()) }
        .collectAsState(initial = emptyMap())

    // These survive the app being closed in the background, so unsaved changes aren't lost.
    // There is only a draft while editing, and until the page has finished changing back
    var isEditing by rememberSaveable { mutableStateOf(opensInEditor) }
    var saved by rememberSaveable { mutableStateOf(if (vinylId == null) VinylDraft(title = "") else null) }
    var draft by rememberSaveable { mutableStateOf(saved) }

    val progress = remember { Animatable(if (isEditing) 1f else 0f) }
    val edit = remember(isEditing) {
        EditProgress(
            isEditing = isEditing,
            value = { progress.value },
            showsPage = { !isEditing || progress.value < 1f },
            showsEditor = { isEditing || progress.value > 0f }
        )
    }
    LaunchedEffect(isEditing) {
        progress.animateTo(if (isEditing) 1f else 0f, tween(EDIT_MILLIS, easing = FastOutSlowInEasing))
        if (!isEditing) {
            draft = null
            saved = null
        }
    }

    val reportEditing by rememberUpdatedState(onEditingChange)
    LaunchedEffect(isEditing) { reportEditing(isEditing) }
    DisposableEffect(Unit) { onDispose { reportEditing(false) } }

    suspend fun loadDraft() {
        if (vinylId == null || saved != null) return
        val loaded = libraryViewModel.getVinylDraft(vinylId)
        saved = loaded
        draft = loaded
    }
    if (opensInEditor) LaunchedEffect(Unit) { loadDraft() }

    // Leaves once the vinyl has been deleted
    var hasLoaded by remember { mutableStateOf(false) }
    LaunchedEffect(summary == null) {
        if (summary != null) hasLoaded = true
        else if (hasLoaded) navController.navigateUp()
    }

    val scope = rememberCoroutineScope()
    val asSaved = remember(summary, songsBySide) { summary?.asDraft(songsBySide) }
    val shown = draft ?: asSaved
    // A picture that was just picked isn't in the app yet, so it can't be read for its colour
    val cover = shown?.cover?.takeUnless { shown.hasPickedCover } ?: saved?.cover

    SongTheme(seed = rememberArtworkSeed(cover)) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
        ) {
            if (shown != null) {
                VinylPage(
                    vinyl = shown,
                    summary = summary,
                    isDraft = draft != null,
                    edit = edit,
                    isNew = vinylId == null,
                    hasChanges = draft != saved,
                    onChange = { if (draft != null) draft = it },
                    onEdit = {
                        scope.launch {
                            loadDraft()
                            isEditing = draft != null
                        }
                    },
                    onDiscard = {
                        if (opensInEditor) navController.navigateUp()
                        else {
                            draft = saved
                            isEditing = false
                        }
                    },
                    onSaved = {
                        if (opensInEditor) navController.popBackStack()
                        else {
                            draft = draft?.tidied()
                            saved = draft
                            isEditing = false
                        }
                        if (vinylId == null) navController.openVinyl(shown.vinylId)
                    },
                    libraryViewModel = libraryViewModel,
                    playbackViewModel = playbackViewModel,
                    navController = navController,
                    onOpenPlayer = onOpenPlayer
                )
            }
        }
    }
}

private fun VinylSummary.asDraft(songsBySide: Map<String, List<Song>>) = VinylDraft(
    vinylId = vinyl.vinylId,
    title = vinyl.title,
    artist = vinyl.artist,
    cover = vinyl.coverArtUri,
    sides = sides.map { side ->
        SideDraft(side.sideId, side.name, songsBySide[side.sideId].orEmpty().map { it.songId })
    }
)

@Composable
private fun VinylPage(
    vinyl: VinylDraft,
    summary: VinylSummary?,
    isDraft: Boolean,
    edit: EditProgress,
    isNew: Boolean,
    hasChanges: Boolean,
    onChange: (VinylDraft) -> Unit,
    onEdit: () -> Unit,
    onDiscard: () -> Unit,
    onSaved: () -> Unit,
    libraryViewModel: LibraryViewModel,
    playbackViewModel: PlaybackViewModel,
    navController: NavController,
    onOpenPlayer: () -> Unit
) {
    val songs by libraryViewModel.allSongs.collectAsState()
    val songsById = remember(songs) { songs.associateBy { it.songId } }
    val sides = remember(vinyl.sides, songsById, summary?.sides, isDraft) {
        vinyl.sides.map { side ->
            val own = side.songIds.mapNotNull { songsById[it] }
            // The saved lengths are known before the songs have loaded
            val known = summary?.sides?.takeIf { !isDraft }?.find { it.sideId == side.sideId }
            ShownSide(
                side = side,
                songs = own,
                songCount = known?.trackLengths?.size ?: own.size,
                durationMs = known?.durationMs ?: own.sumOf { it.duration }
            )
        }
    }
    val start = summary?.start
    val isOnTurntable = playbackViewModel.isOnTurntable(vinyl.vinylId)
    val mainSideId = if (isOnTurntable) playbackViewModel.playingSide?.sideId else start?.sideId
    // The one that the big button plays
    val mainSide = sides.find { it.side.sideId == mainSideId && it.songCount > 0 } ?: sides.firstOrNull { it.songCount > 0 }

    val listState = rememberLazyListState()
    var pickingForSide by rememberSaveable { mutableStateOf<String?>(null) }
    var openSong by remember { mutableStateOf<Pair<Song, ShownSide>?>(null) }
    var sideToRemove by remember { mutableStateOf<SideDraft?>(null) }
    var showDiscard by remember { mutableStateOf(false) }
    var showDelete by remember { mutableStateOf(false) }
    var isSaving by remember { mutableStateOf(false) }

    /** Plays a side from [song] to its end, or all of it. */
    fun play(side: ShownSide, song: Song? = side.songs.firstOrNull(), positionMs: Long = 0L) {
        if (song == null) return
        playbackViewModel.playSong(song, side.songs, QueueSource.vinyl(vinyl.vinylId, side.side.sideId), positionMs)
        onOpenPlayer()
    }

    /** Carries on from where the vinyl got to. */
    fun playMainSide(side: ShownSide) {
        if (isOnTurntable) {
            playbackViewModel.resume()
            onOpenPlayer()
            return
        }
        val song = side.songs.find { it.songId == start?.songId }
        if (song != null) play(side, song, start?.positionMs ?: 0L) else play(side)
    }

    fun stopEditing() {
        when {
            isSaving -> {}
            hasChanges -> showDiscard = true
            else -> onDiscard()
        }
    }

    fun save() {
        if (!hasChanges) return stopEditing()
        isSaving = true
        libraryViewModel.saveVinyl(vinyl.tidied()) {
            isSaving = false
            onSaved()
        }
    }

    val coverPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { picked ->
        when {
            picked == null -> {}
            edit.isEditing -> onChange(vinyl.copy(cover = picked.toString()))
            else -> libraryViewModel.setVinylCover(vinyl.vinylId, picked)
        }
    }

    BackHandler(enabled = edit.isEditing && pickingForSide == null, onBack = ::stopEditing)
    BackHandler(enabled = pickingForSide != null) { pickingForSide = null }

    AnimatedContent(
        targetState = pickingForSide,
        transitionSpec = { fadeIn() togetherWith fadeOut() },
        label = "songPicker"
    ) { sideId ->
        if (sideId != null) {
            SongPickerScreen(
                destination = vinyl.sides.find { it.sideId == sideId }?.name.orEmpty(),
                songs = songs,
                alreadyAdded = remember(vinyl) { vinyl.sides.flatMap { it.songIds }.toSet() },
                onAdd = { songIds ->
                    onChange(vinyl.withSongs(sideId, songIds))
                    pickingForSide = null
                },
                onClose = { pickingForSide = null }
            )
        } else {
            Box(modifier = Modifier.fillMaxSize()) {
                VinylList(
                    vinyl = vinyl,
                    sides = sides,
                    mainSide = mainSide,
                    edit = edit,
                    listState = listState,
                    currentSongId = playbackViewModel.currentSongId,
                    isPlaying = playbackViewModel.isPlaying,
                    onChange = onChange,
                    onPlay = { side, song -> play(side, song) },
                    onOpenSong = { side, song -> openSong = song to side },
                    onAddSongs = { pickingForSide = it.sideId },
                    onRemoveSide = { side ->
                        if (side.songIds.isEmpty()) onChange(vinyl.withoutSide(side.sideId)) else sideToRemove = side
                    },
                    onDelete = if (isNew) null else ({ showDelete = true })
                ) {
                    VinylHeader(
                        vinyl = vinyl,
                        details = listOf(
                            countOf(sides.size, "side"),
                            countOf(sides.sumOf { it.songCount }, "song"),
                            formatLongTime(sides.sumOf { it.durationMs })
                        ).joinToString(" · "),
                        edit = edit,
                        onChange = onChange,
                        onPickCover = { coverPicker.launch("image/*") },
                        buttons = {
                            if (summary != null) VinylButtons(
                                vinyl = summary.vinyl,
                                libraryViewModel = libraryViewModel,
                                navController = navController,
                                onEdit = onEdit,
                                onPickCover = { coverPicker.launch("image/*") },
                                onDelete = { showDelete = true }
                            )
                        },
                        playButton = {
                            val modifier = Modifier
                                .padding(start = 14.dp, end = 14.dp, top = 20.dp, bottom = 14.dp)
                                .fillMaxWidth()
                            if (mainSide == null) {
                                BigButton(R.drawable.add, "Add songs", onClick = onEdit, modifier = modifier)
                            } else {
                                BigButton(
                                    iconRes = R.drawable.song_play,
                                    label = playLabel(
                                        side = mainSide.side.name,
                                        isOnTurntable = isOnTurntable,
                                        isPlaying = playbackViewModel.isPlaying,
                                        isPartWay = start?.isPartWay == true
                                    ),
                                    onClick = { playMainSide(mainSide) },
                                    modifier = modifier,
                                    enabled = mainSide.songs.isNotEmpty()
                                )
                            }
                        }
                    )
                }

                fun scrolled() = listState.headerScroll(FADE_DISTANCE_PX) / FADE_DISTANCE_PX.toFloat()
                StatusBarFade(amount = ::scrolled)
                if (edit.showsEditor) {
                    EditorBar(
                        command = if (isNew) "new" else "edit",
                        canSave = edit.isEditing && vinyl.title.isNotBlank() && !isSaving,
                        edit = edit,
                        scrolled = ::scrolled,
                        onCancel = ::stopEditing,
                        onSave = ::save
                    )
                }
            }
        }
    }

    openSong?.let { (song, side) ->
        SongSheet(
            song = song,
            playlist = side.songs,
            source = QueueSource.vinyl(vinyl.vinylId, side.side.sideId),
            playbackViewModel = playbackViewModel,
            libraryViewModel = libraryViewModel,
            onDelete = { libraryViewModel.deleteSong(it) },
            onDismiss = { openSong = null },
            onOpenPlayer = onOpenPlayer,
            onGoToAlbum = { navController.openAlbum(song.album, song.albumArtists) }
        )
    }

    sideToRemove?.let { side ->
        DeleteConfirmationDialog(
            primaryText = "Remove ${side.name}?",
            secondaryText = "Its ${countOf(side.songIds.size, "song")} will come off the vinyl, but stay in your library.",
            confirmLabel = "Remove",
            onConfirm = {
                onChange(vinyl.withoutSide(side.sideId))
                sideToRemove = null
            },
            onDismiss = { sideToRemove = null }
        )
    }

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

    if (showDiscard) {
        DialogCard(
            path = "~/vinyls>",
            title = if (isNew) "discard this vinyl?" else "discard changes?",
            onDismiss = { showDiscard = false }
        ) {
            Text(
                text = if (isNew) "It hasn't been saved yet." else "The vinyl will stay as it was before.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 12.dp)
            )
            DialogButtons(
                confirmLabel = "Discard",
                enabled = true,
                onConfirm = {
                    showDiscard = false
                    onDiscard()
                },
                onDismiss = { showDiscard = false },
                isDelete = true,
                dismissLabel = "Keep editing"
            )
        }
    }
}

/** What a vinyl's big button says. */
internal fun playLabel(side: String, isOnTurntable: Boolean, isPlaying: Boolean, isPartWay: Boolean): String = when {
    isOnTurntable && isPlaying -> "Playing $side"
    isOnTurntable || isPartWay -> "Continue $side"
    else -> "Play $side"
}

@Composable
private fun VinylButtons(
    vinyl: Vinyl,
    libraryViewModel: LibraryViewModel,
    navController: NavController,
    onEdit: () -> Unit,
    onPickCover: () -> Unit,
    onDelete: () -> Unit
) {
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
            HeaderButton(R.drawable.options_edit, "Edit vinyl", onEdit)
        }
    ) { choose ->
        StyledDropdownItem(
            icon = R.drawable.playlist_cover_add,
            label = if (vinyl.coverArtUri == null) "Add image" else "Replace image"
        ) {
            choose(onPickCover)
        }
        StyledDropdownItem(R.drawable.options_delete, "Delete vinyl", tint = MaterialTheme.colorScheme.error) {
            choose(onDelete)
        }
    }
}
