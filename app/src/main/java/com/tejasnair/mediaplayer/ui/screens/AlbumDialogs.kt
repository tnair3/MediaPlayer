package com.tejasnair.mediaplayer.ui.screens

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Checkbox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableStateSetOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.tejasnair.mediaplayer.data.model.Song
import com.tejasnair.mediaplayer.ui.components.DialogButtons
import com.tejasnair.mediaplayer.ui.components.DialogCard

@Composable
internal fun EditAlbumDialog(
    name: String,
    artist: String,
    year: String,
    onSave: (name: String, artist: String, year: String?) -> Unit,
    onDismiss: () -> Unit
) {
    var newName by remember { mutableStateOf(name) }
    var newArtist by remember { mutableStateOf(artist) }
    var newYear by remember { mutableStateOf(year) }

    DialogCard(path = "~/album> edit", title = "album details", onDismiss = onDismiss) {
        DetailField("Album name", newName, onChange = { newName = it })
        DetailField("Album artist", newArtist, onChange = { newArtist = it })
        DetailField("Year", newYear, onChange = { newYear = it }, keyboard = KeyboardType.Number)
        DialogButtons(
            confirmLabel = "Save",
            enabled = newName.isNotBlank() && newArtist.isNotBlank(),
            onConfirm = { onSave(newName.trim(), newArtist.trim(), newYear.trim().ifEmpty { null }) },
            onDismiss = onDismiss
        )
    }
}

@Composable
private fun DetailField(
    label: String,
    value: String,
    onChange: (String) -> Unit,
    keyboard: KeyboardType = KeyboardType.Text
) {
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        label = { Text(label) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = keyboard),
        shape = RoundedCornerShape(18.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 12.dp)
    )
}

/** Ticks songs to delete from an album. [onDelete] should ask again before deleting anything. */
@Composable
internal fun DeleteSongsDialog(songs: List<Song>, onDelete: (List<Song>) -> Unit, onDismiss: () -> Unit) {
    val ticked = remember { mutableStateSetOf<String>() }
    val chosen = songs.filter { it.songId in ticked }
    val allTicked = chosen.size == songs.size

    DialogCard(path = "~/album> delete", title = "choose songs", onDismiss = onDismiss, scrolls = false) {
        TickRow(
            title = "All songs",
            detail = null,
            isTicked = allTicked,
            onToggle = { if (allTicked) ticked.clear() else ticked.addAll(songs.map { it.songId }) },
            modifier = Modifier.padding(top = 12.dp)
        )
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        LazyColumn(modifier = Modifier.weight(1f, fill = false)) {
            items(songs) { song ->
                TickRow(
                    title = song.title,
                    detail = song.artists,
                    isTicked = song.songId in ticked,
                    onToggle = { if (!ticked.remove(song.songId)) ticked.add(song.songId) }
                )
            }
        }
        DialogButtons(
            confirmLabel = if (chosen.isEmpty()) "Delete" else "Delete (${chosen.size})",
            enabled = chosen.isNotEmpty(),
            onConfirm = { onDelete(chosen) },
            onDismiss = onDismiss,
            isDelete = true
        )
    }
}

@Composable
private fun TickRow(
    title: String,
    detail: String?,
    isTicked: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .clip(RoundedCornerShape(16.dp))
            .toggleable(value = isTicked, role = Role.Checkbox, onValueChange = { onToggle() })
    ) {
        // The whole row is the button, so the box itself does nothing
        Checkbox(checked = isTicked, onCheckedChange = null, modifier = Modifier.padding(horizontal = 12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, style = MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (detail != null) {
                Text(
                    text = detail,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
