package com.tejasnair.mediaplayer.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog

/** A rounded card over the page, with a "~/path>" line and a title. Set [scrolls] to false when it holds a list. */
@Composable
fun DialogCard(
    path: String,
    title: String,
    onDismiss: () -> Unit,
    scrolls: Boolean = true,
    content: @Composable ColumnScope.() -> Unit
) {
    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(32.dp),
            color = MaterialTheme.colorScheme.surfaceContainer,
            contentColor = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 24.dp)
        ) {
            Column(
                modifier = (if (scrolls) Modifier.verticalScroll(rememberScrollState()) else Modifier).padding(20.dp)
            ) {
                Text(
                    text = path,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.secondary
                )
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier
                        .padding(top = 6.dp)
                        .semantics { heading() }
                )
                content()
            }
        }
    }
}

/** A button to go back, and the one that goes ahead. It turns red with [isDelete]. */
@Composable
fun DialogButtons(
    confirmLabel: String,
    enabled: Boolean,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    isDelete: Boolean = false,
    dismissLabel: String = "Cancel"
) {
    val colours = MaterialTheme.colorScheme
    Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 20.dp)
    ) {
        TextButton(
            onClick = onDismiss,
            modifier = Modifier
                .weight(1f)
                .heightIn(min = 52.dp)
        ) {
            Text(dismissLabel)
        }
        Button(
            onClick = onConfirm,
            enabled = enabled,
            shape = CircleShape,
            colors = ButtonDefaults.buttonColors(
                containerColor = if (isDelete) colours.error else colours.primary,
                contentColor = if (isDelete) colours.onError else colours.onPrimary
            ),
            modifier = Modifier
                .weight(1.4f)
                .heightIn(min = 52.dp)
        ) {
            Text(confirmLabel)
        }
    }
}
