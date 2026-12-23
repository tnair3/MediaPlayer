package com.tejasnair.mediaplayer.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.tejasnair.mediaplayer.R

/** What a library tab is sorted by, and which way round. */
data class LibrarySort(val option: SortOption, val ascending: Boolean = true)

/** Such as "1 song" or "12 songs". */
fun countOf(number: Int, noun: String): String = if (number == 1) "1 $noun" else "$number ${noun}s"

/** The row under the library's tabs: how many items there are, then the tab's buttons. */
@Composable
fun LibraryBar(
    count: String,
    modifier: Modifier = Modifier,
    actions: @Composable RowScope.() -> Unit = {}
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 64.dp)
            .padding(start = 20.dp, end = 14.dp, top = 8.dp, bottom = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = count,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f)
        )
        actions()
    }
}

/** The main button for a tab, such as Shuffle. */
@Composable
fun ActionPill(iconRes: Int, label: String, onClick: () -> Unit) {
    Button(
        onClick = onClick,
        shape = CircleShape,
        contentPadding = PaddingValues(start = 14.dp, end = 16.dp),
        modifier = Modifier.heightIn(min = 44.dp)
    ) {
        Icon(painterResource(iconRes), null, Modifier.size(18.dp))
        Spacer(Modifier.width(8.dp))
        Text(label)
    }
}

/** Shows what the tab is sorted by, and opens a menu to change it. */
@Composable
fun SortPill(
    sort: LibrarySort,
    options: List<SortOption>,
    onSort: (LibrarySort) -> Unit
) {
    var showMenu by remember { mutableStateOf(false) }
    val direction = if (sort.ascending) "Ascending" else "Descending"
    val directionIcon = if (sort.ascending) R.drawable.sort_modeasc else R.drawable.sort_modedesc

    Box {
        OutlinedButton(
            onClick = { showMenu = true },
            shape = CircleShape,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            colors = ButtonDefaults.outlinedButtonColors(
                containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.7f),
                contentColor = MaterialTheme.colorScheme.onBackground
            ),
            contentPadding = PaddingValues(horizontal = 14.dp),
            modifier = Modifier
                .heightIn(min = 44.dp)
                .semantics { contentDescription = "Sort by ${sort.option.label}, $direction" }
        ) {
            Icon(painterResource(directionIcon), null, Modifier.size(17.dp))
            Spacer(Modifier.width(8.dp))
            Text(sort.option.shortLabel, style = MaterialTheme.typography.labelMedium)
        }

        DropdownMenu(
            expanded = showMenu,
            onDismissRequest = { showMenu = false },
            shape = RoundedCornerShape(20.dp),
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            modifier = Modifier.width(210.dp)
        ) {
            StyledDropdownItem(
                icon = directionIcon,
                label = direction,
                tint = MaterialTheme.colorScheme.primary,
                onClick = { onSort(sort.copy(ascending = !sort.ascending)) }
            )
            HorizontalDivider(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                color = MaterialTheme.colorScheme.outlineVariant
            )
            options.forEach { option ->
                StyledDropdownItem(
                    icon = option.iconRes,
                    label = option.label,
                    tint = if (option == sort.option) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.onSurfaceVariant,
                    onClick = {
                        onSort(sort.copy(option = option))
                        showMenu = false
                    }
                )
            }
        }
    }
}

/** A search box. It opens the keyboard straight away unless [focusOnOpen] is false. */
@Composable
fun LibrarySearchField(
    query: String,
    onQueryChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    focusOnOpen: Boolean = true
) {
    val focusRequester = remember { FocusRequester() }
    LaunchedEffect(Unit) { if (focusOnOpen) focusRequester.requestFocus() }

    OutlinedTextField(
        value = query,
        onValueChange = onQueryChange,
        placeholder = { Text(placeholder, style = MaterialTheme.typography.labelMedium) },
        singleLine = true,
        shape = CircleShape,
        colors = OutlinedTextFieldDefaults.colors(
            unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
            focusedBorderColor = MaterialTheme.colorScheme.primary,
            unfocusedContainerColor = MaterialTheme.colorScheme.surface,
            focusedContainerColor = MaterialTheme.colorScheme.surface
        ),
        leadingIcon = { Icon(painterResource(R.drawable.search), null, Modifier.size(20.dp)) },
        trailingIcon = {
            if (query.isNotEmpty()) {
                IconButton(onClick = { onQueryChange("") }) {
                    Icon(painterResource(R.drawable.close), "Clear", Modifier.size(20.dp))
                }
            }
        },
        modifier = modifier
            .fillMaxWidth()
            .focusRequester(focusRequester)
    )
}
