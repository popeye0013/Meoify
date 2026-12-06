package com.meoify.music.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import coil3.compose.AsyncImagePainter
import coil3.compose.rememberAsyncImagePainter
import coil3.request.ImageRequest
import com.meoify.music.R
import com.meoify.music.data.remote.Artwork

/**
 * Artwork that always shows the sharpest version available.
 *
 * Video stills can be served at several sizes; this tries the largest one and
 * quietly drops to the size YouTube always generates if it is missing, so
 * artwork is never blurry when a big frame exists and never blank when it does
 * not. While a new track image is loading, any cached fallback thumbnail or
 * the Meoify placeholder stays visible so skipping never flashes blank.
 */
@Composable
fun ArtworkImage(
    url: String?,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    contentScale: ContentScale = ContentScale.Crop,
    fallbackUrl: String? = null,
) {
    val context = LocalContext.current
    val candidates = remember(url, fallbackUrl) {
        (Artwork.candidates(url) + Artwork.candidates(fallbackUrl) + listOfNotNull(fallbackUrl, url))
            .filter { it.isNotBlank() }
            .distinct()
    }
    var index by remember(candidates) { mutableIntStateOf(0) }
    var exhausted by remember(candidates) { mutableStateOf(false) }
    val model = candidates.getOrNull(index)
    if (model == null || exhausted) {
        MissingArtwork(modifier = modifier)
        return
    }

    val request = remember(context, model, fallbackUrl) {
        ImageRequest.Builder(context)
            .data(model)
            .apply {
                if (!fallbackUrl.isNullOrBlank() && fallbackUrl != model) {
                    placeholderMemoryCacheKey(fallbackUrl)
                }
            }
            .build()
    }
    val painter = rememberAsyncImagePainter(
        model = request,
        onError = {
            if (index < candidates.lastIndex) index++ else exhausted = true
        },
    )
    val painterState by painter.state.collectAsState()
    val isLoading = painterState is AsyncImagePainter.State.Loading

    Box(modifier = modifier) {
        if (isLoading) {
            if (!fallbackUrl.isNullOrBlank() && fallbackUrl != model) {
                AsyncImage(
                    model = fallbackUrl,
                    contentDescription = null,
                    contentScale = contentScale,
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                MissingArtwork(modifier = Modifier.fillMaxSize())
            }
        }
        Image(
            painter = painter,
            contentDescription = contentDescription,
            contentScale = contentScale,
            modifier = Modifier.fillMaxSize(),
        )
    }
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
