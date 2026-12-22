package com.tejasnair.mediaplayer.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import com.tejasnair.mediaplayer.R
import com.tejasnair.mediaplayer.ui.components.HeaderButton
import com.tejasnair.mediaplayer.ui.components.LocalDockPadding
import com.tejasnair.mediaplayer.ui.components.PageHeader
import com.tejasnair.mediaplayer.ui.theme.ThemedScreen
import com.tejasnair.mediaplayer.ui.viewmodel.LibraryViewModel
import kotlinx.coroutines.delay
import java.util.Calendar
import kotlin.time.Duration.Companion.minutes

internal enum class DayPart(val greetings: List<String>) {
    MORNING(listOf("good morning", "morning", "fresh start", "new day")),
    AFTERNOON(listOf("good afternoon", "afternoon", "hey there", "welcome back")),
    EVENING(listOf("good evening", "evening", "winding down", "welcome back")),
    NIGHT(listOf("still up?", "late night", "night owl", "quiet hours"))
}

internal fun dayPartFor(hour: Int): DayPart = when (hour) {
    in 5..11 -> DayPart.MORNING
    in 12..17 -> DayPart.AFTERNOON
    in 18..21 -> DayPart.EVENING
    else -> DayPart.NIGHT
}

private fun currentHour() = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)

@Composable
fun HomeScreen(
    libraryViewModel: LibraryViewModel,
    navController: NavController
) {
    val songs by libraryViewModel.allSongs.collectAsState()
    val albums by libraryViewModel.albums.collectAsState()

    var hour by remember { mutableIntStateOf(currentHour()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(1.minutes)
            hour = currentHour()
        }
    }

    // Picked once for each part of the day, so it stays put until morning turns into afternoon
    val dayPart = dayPartFor(hour)
    val greeting = rememberSaveable(dayPart) { dayPart.greetings.random() }

    ThemedScreen {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(
                    WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)
                )
                .verticalScroll(rememberScrollState())
                .padding(top = 8.dp, bottom = LocalDockPadding.current)
        ) {
            PageHeader(
                path = "~/home",
                title = greeting,
                actions = {
                    HeaderButton(
                        iconRes = R.drawable.nav_upload,
                        contentDescription = "Upload music",
                        onClick = { navController.navigate("upload") }
                    )
                    HeaderButton(
                        iconRes = R.drawable.nav_settings,
                        contentDescription = "Settings",
                        onClick = { navController.navigate("settings") }
                    )
                }
            )

            Column(
                verticalArrangement = Arrangement.spacedBy(20.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 12.dp)
            ) {
                Text(
                    text = if (songs.isEmpty()) "no music yet"
                    else "${counted(songs.size, "song")} · ${counted(albums.size, "album")}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                if (songs.isEmpty()) {
                    Button(onClick = { navController.navigate("upload") }) {
                        Text("Upload music")
                    }
                }
            }
        }
    }
}

private fun counted(count: Int, noun: String) = if (count == 1) "1 $noun" else "$count ${noun}s"
