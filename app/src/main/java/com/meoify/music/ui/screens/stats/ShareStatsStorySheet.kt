package com.meoify.music.ui.screens.stats

import com.meoify.music.ui.components.MeoifyIcons

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.net.Uri
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.core.content.res.ResourcesCompat
import coil3.ImageLoader
import coil3.request.ImageRequest
import coil3.request.allowHardware
import coil3.toBitmap
import com.meoify.music.R
import com.meoify.music.data.remote.Artwork
import com.meoify.music.ui.components.ArtworkImage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import kotlin.math.min

private const val INSTAGRAM_PKG = "com.instagram.android"
private const val FB_APP_ID = "[YOUR_FB_APP_ID]"

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ShareStatsStorySheet(
    state: ListeningStatsUiState,
    range: StatsRange,
    onDismiss: () -> Unit,
    onFeedback: (String) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scheme = MaterialTheme.colorScheme

    val topArtist = state.topArtists.firstOrNull()
    val topTrack = state.topTracks.firstOrNull()
    val artistArtUrl = remember(topArtist?.artworkUrl) {
        topArtist?.artworkUrl?.takeIf { it.isNotBlank() }?.let { Artwork.songArt(it) ?: it }
    }
    val trackArtUrl = remember(topTrack?.artworkUrl) {
        topTrack?.artworkUrl?.takeIf { it.isNotBlank() }?.let { Artwork.songArt(it) ?: it }
    }
    var artistBitmap by remember(artistArtUrl) { mutableStateOf<Bitmap?>(null) }
    var trackBitmap by remember(trackArtUrl) { mutableStateOf<Bitmap?>(null) }
    var busy by remember { mutableStateOf(false) }

    LaunchedEffect(artistArtUrl, trackArtUrl) {
        val loader = ImageLoader(context)
        suspend fun loadBmp(url: String?): Bitmap? {
            if (url.isNullOrBlank()) return null
            return withContext(Dispatchers.IO) {
                runCatching {
                    val req = ImageRequest.Builder(context)
                        .data(url)
                        .size(512, 512)
                        .allowHardware(false)
                        .build()
                    loader.execute(req).image?.toBitmap()
                }.getOrNull()
            }
        }
        artistBitmap = loadBmp(artistArtUrl)
        trackBitmap = loadBmp(trackArtUrl)
    }

    val topColor = scheme.primaryContainer
    val midColor = scheme.secondaryContainer
    val bottomColor = scheme.surfaceContainerLowest
    val accentColor = scheme.primary
    val onCardColor = scheme.onPrimaryContainer
    val surfaceColor = scheme.surface
    val onSurfaceColor = scheme.onSurface
    val onPrimaryColor = scheme.onPrimary

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = scheme.surfaceContainerLow,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 22.dp)
                .padding(bottom = 26.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = "Share Statistics",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.ExtraBold,
            )
            Text(
                text = "9:16 Material Expressive story card (${range.label})",
                style = MaterialTheme.typography.bodySmall,
                color = scheme.onSurfaceVariant,
            )

            Spacer(Modifier.height(16.dp))

            StatsStoryCardPreview(
                state = state,
                range = range,
                topColor = topColor,
                midColor = midColor,
                bottomColor = bottomColor,
                accentColor = accentColor,
                onCardColor = onCardColor,
                modifier = Modifier
                    .fillMaxWidth(0.56f)
                    .aspectRatio(9f / 16f),
            )

            Spacer(Modifier.height(18.dp))

            Button(
                onClick = {
                    if (busy) return@Button
                    busy = true
                    scope.launch {
                        val sent = shareStatsToInstagramStory(
                            context = context,
                            state = state,
                            range = range,
                            artistBitmap = artistBitmap,
                            trackBitmap = trackBitmap,
                            topColor = topColor,
                            midColor = midColor,
                            bottomColor = bottomColor,
                            accentColor = accentColor,
                            onCardColor = onCardColor,
                            surfaceColor = surfaceColor,
                            onSurfaceColor = onSurfaceColor,
                            onPrimaryColor = onPrimaryColor,
                        )
                        busy = false
                        if (!sent) {
                            onFeedback("Instagram not installed — opening share sheet")
                            shareStatsNative(
                                context,
                                state,
                                range,
                                artistBitmap,
                                trackBitmap,
                                topColor,
                                midColor,
                                bottomColor,
                                accentColor,
                                onCardColor,
                                surfaceColor,
                                onSurfaceColor,
                                onPrimaryColor,
                            )
                        }
                        onDismiss()
                    }
                },
                enabled = !busy,
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color(0xFFE1306C),
                    contentColor = Color.White,
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp),
            ) {
                if (busy) {
                    com.meoify.music.ui.components.ExpressiveLoadingIndicator(
                        modifier = Modifier.size(18.dp),
                        color = Color.White,
                    )
                    Spacer(Modifier.width(10.dp))
                } else {
                    Icon(MeoifyIcons.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                }
                Text("Share to Instagram Story", fontWeight = FontWeight.Bold)
            }

            Spacer(Modifier.height(10.dp))

            OutlinedButton(
                onClick = {
                    if (busy) return@OutlinedButton
                    busy = true
                    scope.launch {
                        shareStatsNative(
                            context,
                            state,
                            range,
                            artistBitmap,
                            trackBitmap,
                            topColor,
                            midColor,
                            bottomColor,
                            accentColor,
                            onCardColor,
                            surfaceColor,
                            onSurfaceColor,
                            onPrimaryColor,
                        )
                        busy = false
                        onDismiss()
                    }
                },
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(46.dp),
            ) {
                Icon(MeoifyIcons.Share, contentDescription = null, modifier = Modifier.size(17.dp))
                Spacer(Modifier.width(6.dp))
                Text("Share Card & Apps", fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

@Composable
private fun StatsStoryCardPreview(
    state: ListeningStatsUiState,
    range: StatsRange,
    topColor: Color,
    midColor: Color,
    bottomColor: Color,
    accentColor: Color,
    onCardColor: Color,
    modifier: Modifier = Modifier,
) {
    val topArtist = state.topArtists.firstOrNull()
    val topTrack = state.topTracks.firstOrNull()

    Surface(
        shape = RoundedCornerShape(24.dp),
        modifier = modifier.shadow(16.dp, RoundedCornerShape(24.dp)),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Brush.verticalGradient(listOf(topColor, midColor, bottomColor)))
                .padding(16.dp),
        ) {
            Column(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.SpaceBetween,
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                // Range Badge
                Surface(
                    shape = CircleShape,
                    color = accentColor,
                ) {
                    Text(
                        text = range.label.uppercase(),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.onPrimary,
                        letterSpacing = 1.sp,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                    )
                }

                // Hero Total
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = state.totalLabel,
                        style = MaterialTheme.typography.displaySmall,
                        fontWeight = FontWeight.Black,
                        color = onCardColor,
                    )
                    Text(
                        text = "listening time",
                        style = MaterialTheme.typography.labelMedium,
                        color = onCardColor.copy(alpha = 0.78f),
                    )
                }

                // Bento mini metrics
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    MiniMetricPill("${state.totalPlays}", "Plays", onCardColor, Modifier.weight(1f))
                    MiniMetricPill("${state.uniqueArtists}", "Artists", onCardColor, Modifier.weight(1f))
                    MiniMetricPill("${state.uniqueTracks}", "Tracks", onCardColor, Modifier.weight(1f))
                }

                // Top Artist & Top Track expressive cards
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    topArtist?.let { artist ->
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.65f),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier.padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                StatArtworkOrMonogram(
                                    url = artist.artworkUrl?.takeIf { it.isNotBlank() }
                                        ?.let { Artwork.songArt(it) ?: it },
                                    label = artist.name,
                                    shape = CircleShape,
                                    modifier = Modifier.size(34.dp),
                                )
                                Spacer(Modifier.width(8.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "TOP ARTIST",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontSize = 9.sp,
                                        color = MaterialTheme.colorScheme.primary,
                                        fontWeight = FontWeight.Bold,
                                    )
                                    Text(
                                        text = artist.name,
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.ExtraBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }
                    }

                    topTrack?.let { track ->
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.65f),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier.padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                StatArtworkOrMonogram(
                                    url = track.artworkUrl?.takeIf { it.isNotBlank() }
                                        ?.let { Artwork.songArt(it) ?: it },
                                    label = track.title,
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.size(34.dp),
                                )
                                Spacer(Modifier.width(8.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "TOP TRACK",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontSize = 9.sp,
                                        color = MaterialTheme.colorScheme.primary,
                                        fontWeight = FontWeight.Bold,
                                    )
                                    Text(
                                        text = track.title,
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.ExtraBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }
                    }
                }

                // Meoify Branding Pill
                Surface(
                    shape = CircleShape,
                    color = accentColor.copy(alpha = 0.16f),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_notification),
                            contentDescription = null,
                            tint = accentColor,
                            modifier = Modifier.size(13.dp),
                        )
                        Text(
                            text = "Meoify",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = onCardColor,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MiniMetricPill(
    value: String,
    label: String,
    textColor: Color,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = textColor.copy(alpha = 0.10f),
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier.padding(vertical = 8.dp, horizontal = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Black,
                color = textColor,
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                fontSize = 9.sp,
                color = textColor.copy(alpha = 0.75f),
            )
        }
    }
}

private suspend fun renderStatsStoryBitmap(
    context: Context,
    state: ListeningStatsUiState,
    range: StatsRange,
    artistBitmap: Bitmap?,
    trackBitmap: Bitmap?,
    topColor: Color,
    midColor: Color,
    bottomColor: Color,
    accentColor: Color,
    onCardColor: Color,
    surfaceColor: Color,
    onSurfaceColor: Color,
    onPrimaryColor: Color,
): Uri? = withContext(Dispatchers.IO) {
    runCatching {
        val width = 1080
        val height = 1920
        val bmp = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)

        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, 0f, 0f, height.toFloat(),
                intArrayOf(topColor.toArgb(), midColor.toArgb(), bottomColor.toArgb()),
                floatArrayOf(0f, 0.5f, 1f),
                Shader.TileMode.CLAMP,
            )
        }
        canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), bgPaint)

        // Range Pill
        val badgeW = 340f
        val badgeH = 74f
        val badgeLeft = (width - badgeW) / 2f
        val badgeTop = 180f
        val accentPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accentColor.toArgb() }
        canvas.drawRoundRect(
            RectF(badgeLeft, badgeTop, badgeLeft + badgeW, badgeTop + badgeH),
            badgeH / 2f, badgeH / 2f, accentPaint,
        )
        val badgeTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = onPrimaryColor.toArgb()
            textSize = 32f
            typeface = ResourcesCompat.getFont(context, R.font.google_sans_flex_700)
                ?: Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText(range.label.uppercase(), width / 2f, badgeTop + 48f, badgeTextPaint)

        // Hero total time
        val heroPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = onCardColor.toArgb()
            textSize = 148f
            typeface = ResourcesCompat.getFont(context, R.font.google_sans_flex_700)
                ?: Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText(state.totalLabel, width / 2f, 470f, heroPaint)

        val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = onCardColor.copy(alpha = 0.8f).toArgb()
            textSize = 42f
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText("total listening time", width / 2f, 540f, subPaint)

        // 3 Bento Pills
        val pillY = 640f
        val pillW = 280f
        val pillH = 190f
        val gap = 36f
        val startX = (width - (pillW * 3 + gap * 2)) / 2f
        val bentoPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = onCardColor.copy(alpha = 0.12f).toArgb()
        }
        val bentoValPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = onCardColor.toArgb()
            textSize = 62f
            typeface = ResourcesCompat.getFont(context, R.font.google_sans_flex_700)
                ?: Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        val bentoLblPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = onCardColor.copy(alpha = 0.75f).toArgb()
            textSize = 32f
            textAlign = Paint.Align.CENTER
        }
        listOf(
            "${state.totalPlays}" to "Plays",
            "${state.uniqueArtists}" to "Artists",
            "${state.uniqueTracks}" to "Tracks",
        ).forEachIndexed { idx, (v, l) ->
            val x = startX + idx * (pillW + gap)
            canvas.drawRoundRect(RectF(x, pillY, x + pillW, pillY + pillH), 38f, 38f, bentoPaint)
            canvas.drawText(v, x + pillW / 2f, pillY + 94f, bentoValPaint)
            canvas.drawText(l, x + pillW / 2f, pillY + 148f, bentoLblPaint)
        }

        // Top Artist & Track Cards
        val cardLeft = 96f
        val cardW = width - 192f
        val cardPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = surfaceColor.copy(alpha = 0.72f).toArgb()
        }
        val cardKicker = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = accentColor.toArgb()
            textSize = 28f
            typeface = ResourcesCompat.getFont(context, R.font.google_sans_flex_700)
                ?: Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val cardTitle = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = onSurfaceColor.toArgb()
            textSize = 46f
            typeface = ResourcesCompat.getFont(context, R.font.google_sans_flex_700)
                ?: Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }

        var cardY = 930f
        state.topArtists.firstOrNull()?.let { artist ->
            canvas.drawRoundRect(RectF(cardLeft, cardY, cardLeft + cardW, cardY + 210f), 44f, 44f, cardPaint)
            if (artistBitmap != null) {
                val side = 136
                val sideMin = min(artistBitmap.width, artistBitmap.height).coerceAtLeast(1)
                val cropped = Bitmap.createBitmap(side, side, Bitmap.Config.ARGB_8888)
                Canvas(cropped).drawBitmap(
                    artistBitmap,
                    Rect(
                        (artistBitmap.width - sideMin) / 2,
                        (artistBitmap.height - sideMin) / 2,
                        (artistBitmap.width + sideMin) / 2,
                        (artistBitmap.height + sideMin) / 2
                    ),
                    Rect(0, 0, side, side),
                    Paint(Paint.FILTER_BITMAP_FLAG),
                )
                val circled = Bitmap.createBitmap(side, side, Bitmap.Config.ARGB_8888)
                val rc = Canvas(circled)
                val rp = Paint(Paint.ANTI_ALIAS_FLAG)
                rc.drawCircle(side / 2f, side / 2f, side / 2f, rp)
                rp.xfermode = PorterDuffXfermode(PorterDuff.Mode.SRC_IN)
                rc.drawBitmap(cropped, 0f, 0f, rp)
                canvas.drawBitmap(circled, cardLeft + 40f, cardY + 37f, null)
            }
            val artistTextOffset = if (artistBitmap != null) 206f else 48f
            canvas.drawText("TOP ARTIST", cardLeft + artistTextOffset, cardY + 76f, cardKicker)
            val layout = StaticLayout.Builder.obtain(
                artist.name,
                0,
                artist.name.length,
                cardTitle,
                (cardW - artistTextOffset - 40).toInt()
            )
                .setMaxLines(1)
                .build()
            canvas.save()
            canvas.translate(cardLeft + artistTextOffset, cardY + 104f)
            layout.draw(canvas)
            canvas.restore()
            cardY += 245f
        }

        state.topTracks.firstOrNull()?.let { track ->
            canvas.drawRoundRect(RectF(cardLeft, cardY, cardLeft + cardW, cardY + 230f), 44f, 44f, cardPaint)
            if (trackBitmap != null) {
                val side = 150
                val sideMin = min(trackBitmap.width, trackBitmap.height).coerceAtLeast(1)
                val cropped = Bitmap.createBitmap(side, side, Bitmap.Config.ARGB_8888)
                Canvas(cropped).drawBitmap(
                    trackBitmap,
                    Rect(
                        (trackBitmap.width - sideMin) / 2,
                        (trackBitmap.height - sideMin) / 2,
                        (trackBitmap.width + sideMin) / 2,
                        (trackBitmap.height + sideMin) / 2
                    ),
                    Rect(0, 0, side, side),
                    Paint(Paint.FILTER_BITMAP_FLAG),
                )
                val rounded = Bitmap.createBitmap(side, side, Bitmap.Config.ARGB_8888)
                val rc = Canvas(rounded)
                val rp = Paint(Paint.ANTI_ALIAS_FLAG)
                rc.drawRoundRect(RectF(0f, 0f, side.toFloat(), side.toFloat()), 28f, 28f, rp)
                rp.xfermode = PorterDuffXfermode(PorterDuff.Mode.SRC_IN)
                rc.drawBitmap(cropped, 0f, 0f, rp)
                canvas.drawBitmap(rounded, cardLeft + 40f, cardY + 40f, null)
            }
            val textOffset = if (trackBitmap != null) 220f else 48f
            canvas.drawText("TOP TRACK", cardLeft + textOffset, cardY + 84f, cardKicker)
            val layout = StaticLayout.Builder.obtain(
                track.title,
                0,
                track.title.length,
                cardTitle,
                (cardW - textOffset - 40).toInt()
            )
                .setMaxLines(1)
                .build()
            canvas.save()
            canvas.translate(cardLeft + textOffset, cardY + 114f)
            layout.draw(canvas)
            canvas.restore()
        }

        // Meoify Branding Pill at bottom
        val brandW = 280f
        val brandH = 84f
        val brandLeft = (width - brandW) / 2f
        val brandTop = height - 200f
        canvas.drawRoundRect(
            RectF(brandLeft, brandTop, brandLeft + brandW, brandTop + brandH),
            brandH / 2f, brandH / 2f, bentoPaint,
        )
        ContextCompat.getDrawable(context, R.drawable.ic_notification)?.let { icon ->
            icon.setTint(accentColor.toArgb())
            icon.setBounds(
                (brandLeft + 44f).toInt(),
                (brandTop + 21f).toInt(),
                (brandLeft + 86f).toInt(),
                (brandTop + 63f).toInt()
            )
            icon.draw(canvas)
        }
        val brandTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = onCardColor.toArgb()
            textSize = 36f
            typeface = ResourcesCompat.getFont(context, R.font.google_sans_flex_700)
                ?: Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        canvas.drawText("Meoify", brandLeft + 104f, brandTop + 54f, brandTextPaint)

        val dir = File(context.cacheDir, "shared_cards").apply { mkdirs() }
        val file = File(dir, "stats_story_${range.name.lowercase()}.png")
        FileOutputStream(file).use { out ->
            bmp.compress(Bitmap.CompressFormat.PNG, 95, out)
        }
        FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    }.getOrNull()
}

private suspend fun shareStatsToInstagramStory(
    context: Context,
    state: ListeningStatsUiState,
    range: StatsRange,
    artistBitmap: Bitmap?,
    trackBitmap: Bitmap?,
    topColor: Color,
    midColor: Color,
    bottomColor: Color,
    accentColor: Color,
    onCardColor: Color,
    surfaceColor: Color,
    onSurfaceColor: Color,
    onPrimaryColor: Color,
): Boolean {
    val uri = renderStatsStoryBitmap(
        context, state, range, artistBitmap, trackBitmap,
        topColor, midColor, bottomColor, accentColor, onCardColor,
        surfaceColor, onSurfaceColor, onPrimaryColor,
    ) ?: return false
    val intent = Intent("com.instagram.share.ADD_TO_STORY").apply {
        setDataAndType(uri, "image/png")
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        putExtra("source_application", FB_APP_ID)
        putExtra("top_background_color", String.format("#%06X", 0xFFFFFF and topColor.toArgb()))
        putExtra("bottom_background_color", String.format("#%06X", 0xFFFFFF and bottomColor.toArgb()))
    }
    if (intent.resolveActivity(context.packageManager) == null) return false
    context.grantUriPermission(INSTAGRAM_PKG, uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
    return runCatching {
        context.startActivity(intent)
        true
    }.getOrDefault(false)
}

private suspend fun shareStatsNative(
    context: Context,
    state: ListeningStatsUiState,
    range: StatsRange,
    artistBitmap: Bitmap?,
    trackBitmap: Bitmap?,
    topColor: Color,
    midColor: Color,
    bottomColor: Color,
    accentColor: Color,
    onCardColor: Color,
    surfaceColor: Color,
    onSurfaceColor: Color,
    onPrimaryColor: Color,
) {
    val uri = renderStatsStoryBitmap(
        context, state, range, artistBitmap, trackBitmap,
        topColor, midColor, bottomColor, accentColor, onCardColor,
        surfaceColor, onSurfaceColor, onPrimaryColor,
    ) ?: return
    val send = Intent(Intent.ACTION_SEND).apply {
        type = "image/png"
        putExtra(Intent.EXTRA_STREAM, uri)
        putExtra(
            Intent.EXTRA_TEXT,
            "My Meoify listening stats (${range.label}): ${state.totalLabel} across ${state.totalPlays} plays!"
        )
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    runCatching {
        context.startActivity(Intent.createChooser(send, "Share stats card"))
    }
}
