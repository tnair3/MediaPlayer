package com.tejasnair.mediaplayer.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.lerp
import com.tejasnair.mediaplayer.R
import com.tejasnair.mediaplayer.data.model.VinylDraft
import com.tejasnair.mediaplayer.ui.components.HeaderButton
import com.tejasnair.mediaplayer.ui.components.Morph
import com.tejasnair.mediaplayer.ui.components.VinylPageCorner
import com.tejasnair.mediaplayer.ui.components.VinylSleeve
import com.tejasnair.mediaplayer.ui.components.VinylSleeveCorner
import com.tejasnair.mediaplayer.ui.components.arriving
import com.tejasnair.mediaplayer.ui.components.between
import com.tejasnair.mediaplayer.ui.components.leaving
import com.tejasnair.mediaplayer.ui.components.rememberCoverFlight
import com.tejasnair.mediaplayer.ui.components.vinylCoverKey

/** The height of the buttons at the top of the page, below the status bar. */
internal val BarHeight = 64.dp

private const val DISC_SHOWING = 0.4f
private val PageSleeve = 347.dp
private val EditorCover = 128.dp

/**
 * The top of a vinyl's page: a large sleeve above its title and [playButton]. While it is edited the
 * record goes into the sleeve, which shrinks to make room for the fields beside it.
 */
@Composable
internal fun VinylHeader(
    vinyl: VinylDraft,
    details: String,
    edit: EditProgress,
    onChange: (VinylDraft) -> Unit,
    onPickCover: () -> Unit,
    buttons: @Composable () -> Unit,
    playButton: @Composable () -> Unit
) {
    Box(modifier = Modifier.fillMaxWidth()) {
        PageGlow(listOfNotNull(vinyl.cover?.takeUnless { vinyl.hasPickedCover }))

        BoxWithConstraints(
            modifier = Modifier.windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top))
        ) {
            val sleeveWidth = minOf(maxWidth - 40.dp, PageSleeve)
            Morph(
                progress = edit.value,
                from = if (!edit.showsPage) null else {
                    {
                        Column(modifier = Modifier.leaving(edit.value)) {
                            Box(modifier = Modifier.height(BarHeight)) { buttons() }
                            Spacer(Modifier.height(10.dp + sleeveWidth / (1f + DISC_SHOWING)))
                            PageTitle(vinyl.title)
                            PageDetails(vinyl.artist.orEmpty(), details)
                            playButton()
                        }
                    }
                },
                to = if (!edit.showsEditor) null else {
                    { VinylFields(vinyl, onChange, modifier = Modifier.arriving(edit.value)) }
                }
            )
            MovingSleeve(vinyl, sleeveWidth, edit, onPickCover)
        }
    }
}

@Composable
private fun MovingSleeve(vinyl: VinylDraft, pageWidth: Dp, edit: EditProgress, onPickCover: () -> Unit) {
    val colours = MaterialTheme.colorScheme
    val progress = edit.value()
    val flight = rememberCoverFlight(
        key = vinylCoverKey(vinyl.vinylId),
        corner = VinylPageCorner,
        otherCorner = VinylSleeveCorner,
        isOpened = true
    )

    Box(
        modifier = Modifier
            .offset(x = lerp(20.dp, 14.dp, progress), y = BarHeight + lerp(10.dp, 14.dp, progress))
            .width(lerp(pageWidth, EditorCover, progress))
            .then(
                if (!edit.isEditing) Modifier else Modifier.clickable(
                    onClickLabel = if (vinyl.cover == null) "Choose a cover" else "Change the cover",
                    role = Role.Button,
                    onClick = onPickCover
                )
            )
    ) {
        VinylSleeve(
            cover = vinyl.cover,
            discShowing = between(DISC_SHOWING, 0f, progress),
            corner = flight.corner,
            flight = flight.modifier,
            modifier = Modifier.fillMaxWidth()
        )
        if (edit.showsEditor) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(8.dp)
                    .arriving(edit.value)
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(colours.primary)
            ) {
                Icon(painterResource(R.drawable.options_edit), "Vinyl cover", Modifier.size(18.dp), tint = colours.onPrimary)
            }
        }
    }
}

@Composable
private fun VinylFields(vinyl: VinylDraft, onChange: (VinylDraft) -> Unit, modifier: Modifier) {
    Column(
        verticalArrangement = Arrangement.spacedBy(6.dp),
        modifier = modifier
            .fillMaxWidth()
            // The top lines the field's box up with the cover, as its label sticks out above
            .padding(start = 28.dp + EditorCover, end = 14.dp, top = BarHeight + 6.dp, bottom = 18.dp)
            .heightIn(min = EditorCover + 8.dp)
    ) {
        OutlinedTextField(
            value = vinyl.title,
            onValueChange = { onChange(vinyl.copy(title = it)) },
            label = { Text("Title") },
            singleLine = true,
            shape = RoundedCornerShape(20.dp),
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = vinyl.artist.orEmpty(),
            onValueChange = { onChange(vinyl.copy(artist = it.ifEmpty { null })) },
            label = { Text("Artist (optional)") },
            singleLine = true,
            shape = RoundedCornerShape(20.dp),
            modifier = Modifier.fillMaxWidth()
        )
    }
}

/** Cancel and Save, which stay at the top while editing. [scrolled] is from 0 to 1. */
@Composable
internal fun EditorBar(
    command: String,
    canSave: Boolean,
    edit: EditProgress,
    scrolled: () -> Float,
    onCancel: () -> Unit,
    onSave: () -> Unit
) {
    val colours = MaterialTheme.colorScheme
    Box(modifier = Modifier.arriving(edit.value)) {
        Box(
            modifier = Modifier
                .matchParentSize()
                .graphicsLayer { alpha = scrolled() }
                .background(Brush.verticalGradient(0f to colours.background, 0.8f to colours.background, 1f to Color.Transparent))
        )
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top))
                .padding(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 8.dp)
        ) {
            HeaderButton(R.drawable.close, "Cancel", onCancel)
            Text(
                text = buildAnnotatedString {
                    append("~/vinyls>")
                    withStyle(SpanStyle(color = colours.onBackground)) { append(" $command") }
                },
                style = MaterialTheme.typography.labelMedium,
                color = colours.secondary,
                textAlign = TextAlign.Center,
                modifier = Modifier.weight(1f)
            )
            Button(
                onClick = onSave,
                enabled = canSave,
                shape = CircleShape,
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text("Save")
            }
        }
    }
}
