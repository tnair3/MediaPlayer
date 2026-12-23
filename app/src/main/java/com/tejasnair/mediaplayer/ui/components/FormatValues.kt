package com.tejasnair.mediaplayer.ui.components

import android.annotation.SuppressLint

@SuppressLint("DefaultLocale")
fun formatBytes(bytes: Long): String {
    val kb = 1024
    val mb = kb * 1024
    val gb = mb * 1024

    return when {
        bytes >= gb -> String.format("%.2f GB", bytes.toFloat() / gb)
        bytes >= mb -> String.format("%.2f MB", bytes.toFloat() / mb)
        bytes >= kb -> String.format("%.2f KB", bytes.toFloat() / kb)
        else -> "$bytes B"
    }
}

fun formatTime(ms: Long): String {
    val totalSeconds = ms / 1000
    val minutes = totalSeconds / 60
    val seconds = if(totalSeconds > 0) totalSeconds % 60 else 0
    return "%02d:%02d".format(minutes, seconds)
}

/** A total running time, such as "2h 05m" or "44m". */
fun formatLongTime(ms: Long): String {
    val minutes = ms / 60_000
    return when {
        minutes >= 60 -> "${minutes / 60}h ${(minutes % 60).toString().padStart(2, '0')}m"
        minutes > 0 || ms <= 0 -> "${minutes}m"
        else -> "<1m"
    }
}
