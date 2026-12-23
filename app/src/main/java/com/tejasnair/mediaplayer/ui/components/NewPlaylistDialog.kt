package com.tejasnair.mediaplayer.ui.components

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.tejasnair.mediaplayer.R

/** Asks for a new playlist's name, and a cover if they want to choose one. */
@Composable
fun NewPlaylistDialog(
    onCreate: (name: String, cover: Uri?) -> Unit,
    onDismiss: () -> Unit,
    createLabel: String = "Create"
) {
    var name by remember { mutableStateOf("") }
    var cover by remember { mutableStateOf<Uri?>(null) }

    DialogCard(path = "~/library> new", title = "new playlist", onDismiss = onDismiss) {
        CoverPicker(
            cover = cover,
            // Closing the picker without choosing keeps the cover they had
            onPicked = { picked -> if (picked != null) cover = picked },
            modifier = Modifier
                .align(Alignment.CenterHorizontally)
                .padding(top = 20.dp)
        )
        OutlinedTextField(
            value = name,
            onValueChange = { name = it },
            label = { Text("Name") },
            singleLine = true,
            shape = RoundedCornerShape(18.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 16.dp)
        )
        DialogButtons(
            confirmLabel = createLabel,
            enabled = name.isNotBlank(),
            onConfirm = { onCreate(name.trim(), cover) },
            onDismiss = onDismiss
        )
    }
}

@Composable
private fun CoverPicker(cover: Uri?, onPicked: (Uri?) -> Unit, modifier: Modifier = Modifier) {
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent(), onPicked)

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(128.dp)
            .clip(RoundedCornerShape(30.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .clickable(
                onClickLabel = if (cover == null) "Choose a cover" else "Change the cover",
                role = Role.Button,
                onClick = { picker.launch("image/*") }
            )
    ) {
        if (cover != null) {
            AsyncImage(
                model = cover,
                contentDescription = "Chosen cover",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(
                    painter = painterResource(R.drawable.playlist_cover_add),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(26.dp)
                )
                Text(
                    text = "add cover",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 8.dp)
                )
            }
        }
    }
}
