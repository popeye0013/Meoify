package com.meoify.music.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.meoify.music.R
import com.meoify.music.data.remote.Artwork

/**
 * Artwork that always shows the sharpest version available.
 *
 * Video stills can be served at several sizes; this tries the largest one and
 * quietly drops to the size YouTube always generates if it is missing, so
 * artwork is never blurry when a big frame exists and never blank when it does
 * not. When no artwork is available, the Meoify logo is shown instead.
 */
@Composable
fun ArtworkImage(
    url: String?,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    contentScale: ContentScale = ContentScale.Crop,
    fallbackUrl: String? = null,
) {
    val candidates = remember(url, fallbackUrl) {
        (Artwork.candidates(url) + Artwork.candidates(fallbackUrl)).distinct()
    }
    var index by remember(url, fallbackUrl) { mutableIntStateOf(0) }
    var exhausted by remember(url, fallbackUrl) { mutableStateOf(false) }
    val model = candidates.getOrNull(index)
    if (model == null || exhausted) {
        MissingArtwork(modifier = modifier)
        return
    }
    AsyncImage(
        model = model,
        contentDescription = contentDescription,
        contentScale = contentScale,
        modifier = modifier,
        onError = {
            if (index < candidates.lastIndex) index++ else exhausted = true
        },
    )
}

@Composable
private fun MissingArtwork(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier.background(MaterialTheme.colorScheme.surfaceContainerHigh),
        contentAlignment = Alignment.Center,
    ) {
        Image(
            painter = painterResource(R.drawable.ic_missing_artwork),
            contentDescription = null,
            modifier = Modifier.fillMaxSize(0.45f).padding(4.dp),
            colorFilter = ColorFilter.tint(Color(0xFFD62828)),
        )
    }
}
