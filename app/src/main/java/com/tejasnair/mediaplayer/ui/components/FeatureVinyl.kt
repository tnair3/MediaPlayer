package com.tejasnair.mediaplayer.ui.components

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.tejasnair.mediaplayer.R
import com.tejasnair.mediaplayer.data.model.Vinyl

/**
 * A star that puts [vinyl] at the top of the library's vinyls. Only one can be there, so it asks
 * before taking the place of [featured].
 */
@Composable
fun FeatureVinylButton(vinyl: Vinyl, featured: Vinyl?, onFeature: (vinylId: String?) -> Unit) {
    var showReplaceDialog by remember { mutableStateOf(false) }
    val isFeatured = featured?.vinylId == vinyl.vinylId

    IconButton(
        onClick = {
            when {
                isFeatured -> onFeature(null)
                featured == null -> onFeature(vinyl.vinylId)
                else -> showReplaceDialog = true
            }
        }
    ) {
        Icon(
            painter = painterResource(if (isFeatured) R.drawable.star_filled else R.drawable.star),
            contentDescription = if (isFeatured) "Stop featuring this vinyl" else "Feature this vinyl",
            tint = if (isFeatured) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
        )
    }

    if (showReplaceDialog && featured != null) {
        DialogCard(
            path = "~/vinyls>",
            title = "Feature ${vinyl.title}?",
            onDismiss = { showReplaceDialog = false }
        ) {
            Text(
                text = "It will replace ${featured.title} at the top of your vinyls. " +
                        "${featured.title} will move down with the others.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 12.dp)
            )
            DialogButtons(
                confirmLabel = "Replace",
                enabled = true,
                onConfirm = {
                    showReplaceDialog = false
                    onFeature(vinyl.vinylId)
                },
                onDismiss = { showReplaceDialog = false }
            )
        }
    }
}
