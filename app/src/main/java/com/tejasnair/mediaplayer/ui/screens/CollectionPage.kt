package com.tejasnair.mediaplayer.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tejasnair.mediaplayer.R
import com.tejasnair.mediaplayer.ui.components.CoverFlight
import com.tejasnair.mediaplayer.ui.components.HeaderButton
import com.tejasnair.mediaplayer.ui.components.rememberCoverFlight
import com.tejasnair.mediaplayer.ui.components.rememberCoverGlows

/** How far a page scrolls before the status bar is fully dimmed. */
internal const val FADE_DISTANCE_PX = 240

internal val PageCoverCorner = 32.dp

/**
 * The top of an album's or playlist's page: its cover over a glow of the same colours, then its details.
 * [glowCovers] is one cover, or four for a glow from each corner. [titleField] replaces the title while editing.
 * The cover flies in from the one in the library with the same [coverKey], which has corners of [listCorner].
 * Use [squareCover] on it, unless it has its own shape.
 */
@Composable
internal fun CollectionHeader(
    title: String,
    subtitle: String,
    details: String,
    glowCovers: List<String>,
    coverKey: String,
    listCorner: Dp,
    buttons: @Composable () -> Unit,
    coverCorner: Dp = PageCoverCorner,
    titleField: (@Composable () -> Unit)? = null,
    cover: @Composable ColumnScope.(CoverFlight) -> Unit
) {
    val background = MaterialTheme.colorScheme.background
    val glows = rememberCoverGlows(glowCovers)
    val flight = rememberCoverFlight(coverKey, corner = coverCorner, otherCorner = listCorner, isOpened = true)

    Box(modifier = Modifier.fillMaxWidth()) {
        Box(
            contentAlignment = Alignment.TopCenter,
            modifier = Modifier
                .matchParentSize()
                .clip(RectangleShape)
                .drawWithContent {
                    drawContent()
                    drawRect(
                        Brush.verticalGradient(
                            0f to background.copy(alpha = 0.2f),
                            0.6f to background.copy(alpha = 0.6f),
                            0.95f to background
                        )
                    )
                }
        ) {
            val isCollage = glowCovers.size >= 4
            glowCovers.take(if (isCollage) 4 else 1).forEachIndexed { index, path ->
                val x = if (!isCollage) 0.dp else if (index % 2 == 0) (-110).dp else 110.dp
                val y = if (!isCollage) 0.dp else if (index < 2) (-90).dp else 90.dp
                glows[path]?.let { glow ->
                    Image(
                        bitmap = glow,
                        contentDescription = null,
                        alpha = 0.75f,
                        modifier = Modifier
                            .offset(x = x, y = y - 60.dp) // Centred on the cover
                            .wrapContentSize(align = Alignment.Center, unbounded = true)
                            .requiredSize(if (isCollage) 600.dp else 1000.dp)
                    )
                }
            }
        }
        Box(modifier = Modifier.matchParentSize().playerDots(MaterialTheme.colorScheme.primary))

        Column(modifier = Modifier.windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top))) {
            buttons()
            cover(flight)
            if (titleField != null) {
                titleField()
            } else {
                Text(
                    text = title,
                    style = MaterialTheme.typography.displaySmall.copy(fontSize = 36.sp, lineHeight = 42.sp),
                    color = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier
                        .padding(start = 20.dp, end = 20.dp, top = 24.dp)
                        .semantics { heading() }
                )
            }
            if (subtitle.isNotEmpty()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 4.dp)
                )
            }
            Text(
                text = details,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 9.dp)
            )
        }
    }
}

/** Puts a square cover in the middle of the page. */
internal fun ColumnScope.squareCover(flight: CoverFlight, size: Dp): Modifier = Modifier
    .align(Alignment.CenterHorizontally)
    .padding(top = 14.dp)
    .then(flight.modifier)
    .size(size)
    .clip(RoundedCornerShape(flight.corner))

/** The round buttons at the top of the page. Every item in [menu] closes it through its `choose`. */
@Composable
internal fun CollectionButtons(
    isPinned: Boolean,
    onBack: () -> Unit,
    onTogglePin: () -> Unit,
    optionsLabel: String,
    moreButtons: @Composable () -> Unit = {},
    menu: @Composable (choose: (action: () -> Unit) -> Unit) -> Unit
) {
    var showMenu by remember { mutableStateOf(false) }

    Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 20.dp, end = 20.dp, top = 8.dp)
    ) {
        HeaderButton(R.drawable.nav_back_arrow, "Back", onBack)
        Spacer(Modifier.weight(1f))
        HeaderButton(
            iconRes = R.drawable.pin,
            contentDescription = if (isPinned) "Unpin from Home" else "Pin to Home",
            onClick = onTogglePin,
            tint = if (isPinned) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onBackground
        )
        moreButtons()
        Box {
            HeaderButton(R.drawable.options, optionsLabel, onClick = { showMenu = true })
            DropdownMenu(
                expanded = showMenu,
                onDismissRequest = { showMenu = false },
                shape = RoundedCornerShape(20.dp),
                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                modifier = Modifier.width(220.dp)
            ) {
                menu { action ->
                    showMenu = false
                    action()
                }
            }
        }
    }
}

/** The line between groups in an options menu. */
@Composable
internal fun MenuDivider() {
    HorizontalDivider(
        modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
        color = MaterialTheme.colorScheme.outlineVariant
    )
}

/** The two big buttons under a [CollectionHeader], in the same order on every page. */
@Composable
internal fun PlayAndShuffle(enabled: Boolean, onPlay: () -> Unit, onShuffle: () -> Unit) {
    val colours = MaterialTheme.colorScheme
    Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 20.dp, bottom = 14.dp)
    ) {
        BigButton(R.drawable.song_play, "Play", onPlay, Modifier.weight(1.3f), enabled)
        BigButton(
            R.drawable.song_shuffle, "Shuffle", onShuffle, Modifier.weight(1f), enabled, RoundedCornerShape(20.dp),
            colours.secondaryContainer, colours.onSecondaryContainer
        )
    }
}

@Composable
internal fun BigButton(
    iconRes: Int,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    shape: Shape = CircleShape,
    colour: Color = MaterialTheme.colorScheme.primary,
    onColour: Color = MaterialTheme.colorScheme.onPrimary
) {
    Button(
        onClick = onClick,
        enabled = enabled,
        shape = shape,
        colors = ButtonDefaults.buttonColors(containerColor = colour, contentColor = onColour),
        modifier = modifier.heightIn(min = 58.dp)
    ) {
        Icon(painterResource(iconRes), null, Modifier.size(19.dp))
        Spacer(Modifier.width(10.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge.copy(fontSize = 15.sp),
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
