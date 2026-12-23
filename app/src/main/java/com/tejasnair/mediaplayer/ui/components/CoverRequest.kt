package com.tejasnair.mediaplayer.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import coil.request.ImageRequest

internal const val COVER_PX = 800

/** For each picture in a cover made of four. */
internal const val QUARTER_COVER_PX = 400

/**
 * Loads a cover at the same size everywhere. A cover that is already on screen then appears on the
 * next page straight away, instead of being decoded again and arriving a moment late.
 */
@Composable
internal fun rememberCoverRequest(path: String?, size: Int = COVER_PX): ImageRequest {
    val context = LocalContext.current
    return remember(context, path, size) { ImageRequest.Builder(context).data(path).size(size).build() }
}
