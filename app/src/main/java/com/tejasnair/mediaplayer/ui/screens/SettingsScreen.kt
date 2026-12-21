package com.tejasnair.mediaplayer.ui.screens

import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import androidx.navigation.NavController
import com.google.android.gms.oss.licenses.v2.OssLicensesMenuActivity
import com.tejasnair.mediaplayer.BuildConfig
import com.tejasnair.mediaplayer.R
import com.tejasnair.mediaplayer.data.model.AppColours
import com.tejasnair.mediaplayer.data.model.AppTheme
import com.tejasnair.mediaplayer.data.model.Appearance
import com.tejasnair.mediaplayer.data.model.PlayerColours
import com.tejasnair.mediaplayer.ui.components.PageHeader
import com.tejasnair.mediaplayer.ui.components.PillGroup
import com.tejasnair.mediaplayer.ui.components.ShowHelpMessage
import com.tejasnair.mediaplayer.ui.components.formatBytes
import com.tejasnair.mediaplayer.ui.theme.LocalAppearance
import com.tejasnair.mediaplayer.ui.theme.ThemedScreen
import com.tejasnair.mediaplayer.ui.theme.isWallpaperColourSupported
import com.tejasnair.mediaplayer.ui.viewmodel.LibraryViewModel
import com.tejasnair.mediaplayer.ui.viewmodel.SettingsViewModel

@Composable
fun SettingsScreen(
    viewModel: SettingsViewModel,
    libraryViewModel: LibraryViewModel,
    navController: NavController,
) {

    val context = LocalContext.current
    val packageInfo = context.packageManager
        .getPackageInfo(context.packageName, 0)

    // State to manage the visibility of the two warning dialogs
    var showFirstWarning by remember { mutableStateOf(value = false) }
    var showFinalWarning by remember { mutableStateOf(value = false) }
    var showUpcomingFeatures by remember { mutableStateOf(value = false) }

    LaunchedEffect(key1 = Unit) {
        libraryViewModel.loadLibrarySize()
    }
    val librarySize = libraryViewModel.librarySize

    // Warning dialogues
    if (showFirstWarning) {
        AlertDialog(
            onDismissRequest = { showFirstWarning = false },
            title = { Text("Clear Library?") },
            text = { Text("This will remove all indexed media from your local database. Do you want to proceed?") },
            confirmButton = {
                TextButton(onClick = {
                    showFirstWarning = false
                    showFinalWarning = true
                }) {
                    Text(
                        text = "Continue",
                        color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { showFirstWarning = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    if (showFinalWarning) {
        AlertDialog(
            onDismissRequest = { showFinalWarning = false },
            title = { Text("Final Warning") },
            text = { Text("This action is permanent and cannot be undone. Are you absolutely sure?") },
            confirmButton = {
                TextButton(onClick = {
                    showFinalWarning = false
                    libraryViewModel.clearLibrary()
                }) {
                    Text(
                        text = "Clear Everything",
                        color = MaterialTheme.colorScheme.error
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { showFinalWarning = false }) {
                    Text("Go Back")
                }
            }
        )
    }

    if (showUpcomingFeatures) {
        ShowHelpMessage(
            title = "Settings",
            onDismiss = { showUpcomingFeatures = false }
        )
    }

    val appearance = viewModel.appearance.collectAsState().value ?: Appearance()
    val songCount = libraryViewModel.allSongs.collectAsState().value.size

    ThemedScreen {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .verticalScroll(rememberScrollState())
                .padding(top = 8.dp, bottom = 32.dp)
        ) {
            PageHeader(
                path = "~/settings",
                title = "make it yours",
                onBack = { navController.navigateUp() }
            )

            SettingsSection(title = "appearance") {
                AppearanceControls(appearance = appearance, viewModel = viewModel)
            }

            SettingsSection(title = "library") {
                InfoRow(label = "Songs", value = "$songCount")
                InfoRow(label = "Storage used", value = formatBytes(librarySize))
                LinkRow(
                    label = "Clear library",
                    colour = MaterialTheme.colorScheme.error,
                    onClick = { showFirstWarning = true }
                )
            }

            SettingsSection(title = "about") {
                InfoRow(label = "Version", value = packageInfo.versionName ?: "")
                InfoRow(label = "Build", value = "${BuildConfig.BUILD_TYPE} ${BuildConfig.BUILD_DATE}")
                LinkRow(label = "Upcoming features", onClick = { showUpcomingFeatures = true })
                LinkRow(
                    label = "Third-party licences",
                    onClick = { context.startActivity(Intent(context, OssLicensesMenuActivity::class.java)) }
                )
                LinkRow(
                    label = "GitHub",
                    onClick = {
                        context.startActivity(Intent(Intent.ACTION_VIEW, "https://github.com/tnair3/".toUri()))
                    }
                )
            }
        }
    }
}

@Composable
private fun AppearanceControls(appearance: Appearance, viewModel: SettingsViewModel) {
    val appColourChoices = AppColours.entries.filter {
        it != AppColours.WALLPAPER || isWallpaperColourSupported
    }

    AppearanceOption(
        label = "Player colours",
        options = listOf("Reactive", "Match app"),
        selectedIndex = appearance.playerColours.ordinal,
        onSelected = { viewModel.setPlayerColours(PlayerColours.entries[it]) },
        description = when (appearance.playerColours) {
            PlayerColours.REACTIVE -> "The player follows the current song"
            PlayerColours.MATCH_APP -> "The player matches the rest of the app"
        }
    )

    Spacer(Modifier.height(22.dp))

    AppearanceOption(
        label = "App colours",
        options = appColourChoices.map {
            when (it) {
                AppColours.DEFAULT -> "Default"
                AppColours.WALLPAPER -> "Wallpaper"
                AppColours.REACTIVE -> "Reactive"
            }
        },
        selectedIndex = appColourChoices.indexOf(appearance.appColours),
        onSelected = { viewModel.setAppColours(appColourChoices[it]) },
        description = when (appearance.appColours) {
            AppColours.DEFAULT -> "Pink accents"
            AppColours.WALLPAPER -> "Colours from your wallpaper"
            AppColours.REACTIVE -> "Follows the current song, grey when nothing plays"
        }
    )

    Spacer(Modifier.height(22.dp))

    AppearanceOption(
        label = "Theme",
        options = listOf("Dark", "Black"),
        selectedIndex = appearance.theme.ordinal,
        onSelected = { viewModel.setTheme(AppTheme.entries[it]) },
        description = when (appearance.theme) {
            AppTheme.DARK -> "Near-black with colour glows and filled cards"
            AppTheme.BLACK -> "Pure black with outlined cards and no glows"
        }
    )
}

@Composable
private fun AppearanceOption(
    label: String,
    options: List<String>,
    selectedIndex: Int,
    onSelected: (Int) -> Unit,
    description: String
) {
    Text(
        text = label,
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.onBackground
    )
    PillGroup(
        options = options,
        selectedIndex = selectedIndex,
        onSelected = onSelected,
        modifier = Modifier.padding(top = 10.dp, bottom = 8.dp)
    )
    Text(
        text = description,
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
}

@Composable
private fun SettingsSection(title: String, content: @Composable ColumnScope.() -> Unit) {
    val isBlack = LocalAppearance.current.theme == AppTheme.BLACK
    val shape = RoundedCornerShape(26.dp)

    Text(
        text = title,
        style = MaterialTheme.typography.titleMedium,
        color = MaterialTheme.colorScheme.onBackground,
        modifier = Modifier
            .padding(start = 20.dp, end = 20.dp, top = 28.dp, bottom = 12.dp)
            .semantics { heading() }
    )
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp)
            .clip(shape)
            .background(if (isBlack) MaterialTheme.colorScheme.background else MaterialTheme.colorScheme.surface)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, shape)
            .padding(16.dp),
        content = content
    )
}

@Composable
private fun InfoRow(label: String, value: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 40.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onBackground
        )
        Text(
            text = value,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun LinkRow(
    label: String,
    onClick: () -> Unit,
    colour: Color = MaterialTheme.colorScheme.onBackground
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clickable(role = Role.Button, onClick = onClick),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(text = label, style = MaterialTheme.typography.bodyMedium, color = colour)
        Icon(
            painter = painterResource(R.drawable.chevron_right),
            contentDescription = null,
            tint = colour,
            modifier = Modifier.size(18.dp)
        )
    }
}
