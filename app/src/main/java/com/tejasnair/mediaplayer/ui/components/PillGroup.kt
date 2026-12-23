package com.tejasnair.mediaplayer.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

/**
 * A row of choices where the selected one rounds out into a full pill. With [fitLabels], longer
 * labels get wider pills, so more of them fit in a row.
 */
@Composable
fun PillGroup(
    options: List<String>,
    selectedIndex: Int,
    onSelected: (Int) -> Unit,
    modifier: Modifier = Modifier,
    selectedColour: Color = MaterialTheme.colorScheme.primary,
    onSelectedColour: Color = MaterialTheme.colorScheme.onPrimary,
    textStyle: TextStyle = MaterialTheme.typography.labelLarge,
    role: Role = Role.RadioButton,
    fitLabels: Boolean = false
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        options.forEachIndexed { index, label ->
            val isSelected = index == selectedIndex
            val corner by animateDpAsState(if (isSelected) 24.dp else 13.dp, label = "pillCorner")
            val background by animateColorAsState(
                targetValue = if (isSelected) selectedColour else MaterialTheme.colorScheme.surfaceVariant,
                label = "pillBackground"
            )

            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .weight(if (fitLabels) label.length + 2f else 1f)
                    .heightIn(min = 48.dp)
                    .clip(RoundedCornerShape(corner))
                    .background(background)
                    .selectable(
                        selected = isSelected,
                        role = role,
                        onClick = { onSelected(index) }
                    )
                    .padding(horizontal = 8.dp, vertical = 12.dp)
            ) {
                Text(
                    text = label,
                    style = textStyle,
                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                    color = if (isSelected) onSelectedColour else MaterialTheme.colorScheme.onBackground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
