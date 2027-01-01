package com.meoify.music.ui.screens.player

import com.meoify.music.ui.components.MeoifyIcons

import android.content.ContentValues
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
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Download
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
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

private const val IG_PKG = "com.instagram.android"
private const val FB_APP_ID = "[YOUR_FB_APP_ID]"

// Shared 1080x1920 story geometry used by BOTH the Compose preview and the exported PNG
// so gaps, font sizes, header position, and credit pill position match 1:1.
private object StorySpec {
    const val WIDTH = 1080f
    const val HEIGHT = 1920f
    const val PAD_H = 88f

    // Lowered so Instagram's top profile/username overlay never covers the song name
    const val HEADER_TOP = 300f
    const val ART_SIZE = 152f
    const val ART_RADIUS = 32f
    const val ART_GAP = 36f
    const val TITLE_SIZE = 44f
    const val ARTIST_SIZE = 34f
    const val TITLE_ARTIST_GAP = 6f

    // Lyrics block centered inside the safe middle zone
    const val LYRIC_SIZE = 56f
    const val LYRIC_LINE_HEIGHT = 72f
    const val LYRIC_GAP = 40f

    // Raised so Instagram's bottom comment/reply bar never hides the Meoify credit pill
    const val PILL_BOTTOM = 320f
    const val PILL_HEIGHT = 80f
    const val PILL_PAD_H = 32f
    const val PILL_ICON = 34f
    const val PILL_GAP = 14f
    const val PILL_FONT = 32f
}

data class LyricCardTheme(
    val label: String,
    val topColor: Color,
    val bottomColor: Color,
    val textColor: Color,
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ShareLyricsStorySheet(
    trackTitle: String,
    trackArtist: String,
    artworkUrl: String?,
    selectedLines: List<String>,
    onDismiss: () -> Unit,
    onFeedback: (String) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val highResUrl = remember(artworkUrl) { Artwork.songArt(artworkUrl) ?: artworkUrl }

    var coverBitmap by remember(highResUrl) { mutableStateOf<Bitmap?>(null) }
    var albumThemeColors by remember(highResUrl) {
        mutableStateOf(Color(0xFF5A235E) to Color(0xFF19121C))
    }
    var selectedThemeIndex by remember { mutableIntStateOf(0) }
    var busy by remember { mutableStateOf(false) }

    LaunchedEffect(highResUrl) {
        if (highResUrl.isNullOrBlank()) return@LaunchedEffect
        val loaded = withContext(Dispatchers.IO) {
            runCatching {
                val loader = ImageLoader(context)
                val req = ImageRequest.Builder(context)
                    .data(highResUrl)
                    .size(1080, 1080)
                    .allowHardware(false)
                    .build()
                loader.execute(req).image?.toBitmap()
            }.getOrNull()
        }
        if (loaded != null) {
            coverBitmap = loaded
            albumThemeColors = withContext(Dispatchers.Default) {
                extractLyricCardColors(loaded)
            }
        }
    }

    val themes = remember(albumThemeColors) {
        listOf(
            LyricCardTheme("Album Art", albumThemeColors.first, albumThemeColors.second, Color.White),
            LyricCardTheme("Deep Plum", Color(0xFF4A1D54), Color(0xFF170D1B), Color.White),
            LyricCardTheme("Midnight", Color(0xFF20242D), Color(0xFF0D0E12), Color.White),
            LyricCardTheme("Sunset", Color(0xFF8E3422), Color(0xFF2C100B), Color.White),
            LyricCardTheme("Soft Lilac", Color(0xFFEBDDF5), Color(0xFFCBB2E0), Color(0xFF1F1627)),
        )
    }
    val activeTheme = themes.getOrElse(selectedThemeIndex) { themes.first() }
    val animTop by animateColorAsState(activeTheme.topColor, label = "lyricTop")
    val animBottom by animateColorAsState(activeTheme.bottomColor, label = "lyricBottom")
    val animText by animateColorAsState(activeTheme.textColor, label = "lyricText")

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 22.dp)
                .padding(bottom = 26.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = "Share Lyrics",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.ExtraBold,
                )
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primaryContainer,
                ) {
                    Text(
                        text = "9:16",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                    )
                }
            }
            Spacer(Modifier.height(2.dp))
            Text(
                text = "${selectedLines.size} line${if (selectedLines.size == 1) "" else "s"} selected · Story Card",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            Spacer(Modifier.height(14.dp))

            // 9:16 Lyric Card Preview (1:1 proportional match to 1080x1920 export)
            Surface(
                shape = RoundedCornerShape(32.dp),
                modifier = Modifier
                    .fillMaxWidth(0.58f)
                    .aspectRatio(9f / 16f)
                    .shadow(18.dp, RoundedCornerShape(32.dp)),
            ) {
                BoxWithConstraints(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Brush.verticalGradient(listOf(animTop, animBottom))),
                ) {
                    val density = LocalDensity.current
                    val s = with(density) { maxWidth.toPx() / StorySpec.WIDTH }
                    fun pxDp(px: Float) = with(density) { (px * s).toDp() }
                    fun pxSp(px: Float) = with(density) { (px * s / density.fontScale).toSp() }

                    // Soft ambient radial sheen for depth
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.radialGradient(
                                    colors = listOf(
                                        animText.copy(alpha = 0.10f),
                                        Color.Transparent,
                                    ),
                                    radius = 520f,
                                ),
                            ),
                    )

                    // Track Header inside a subtle frosted pill container (lowered below IG Story username bar)
                    Surface(
                        shape = RoundedCornerShape(pxDp(42f)),
                        color = animText.copy(alpha = 0.12f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = pxDp(StorySpec.PAD_H - 18f))
                            .padding(top = pxDp(StorySpec.HEADER_TOP - 18f)),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(pxDp(18f)),
                        ) {
                            val artMod = Modifier
                                .size(pxDp(StorySpec.ART_SIZE))
                                .clip(RoundedCornerShape(pxDp(StorySpec.ART_RADIUS)))
                            if (coverBitmap != null) {
                                Image(
                                    bitmap = coverBitmap!!.asImageBitmap(),
                                    contentDescription = trackTitle,
                                    contentScale = ContentScale.Crop,
                                    modifier = artMod,
                                )
                            } else {
                                ArtworkImage(
                                    url = highResUrl,
                                    contentDescription = trackTitle,
                                    contentScale = ContentScale.Crop,
                                    modifier = artMod,
                                )
                            }
                            Spacer(Modifier.width(pxDp(StorySpec.ART_GAP)))
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(pxDp(StorySpec.TITLE_ARTIST_GAP)),
                            ) {
                                Text(
                                    text = trackTitle,
                                    fontSize = pxSp(StorySpec.TITLE_SIZE),
                                    lineHeight = pxSp(StorySpec.TITLE_SIZE * 1.15f),
                                    fontWeight = FontWeight.Bold,
                                    color = animText,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = trackArtist,
                                    fontSize = pxSp(StorySpec.ARTIST_SIZE),
                                    lineHeight = pxSp(StorySpec.ARTIST_SIZE * 1.15f),
                                    color = animText.copy(alpha = 0.78f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }

                    // Selected Lyric Lines (centered in safe middle zone) with editorial quote accent
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(
                                start = pxDp(StorySpec.PAD_H),
                                end = pxDp(StorySpec.PAD_H),
                                top = pxDp(StorySpec.HEADER_TOP + StorySpec.ART_SIZE + 54f),
                                bottom = pxDp(StorySpec.PILL_BOTTOM + StorySpec.PILL_HEIGHT + 48f),
                            ),
                        contentAlignment = Alignment.CenterStart,
                    ) {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(pxDp(StorySpec.LYRIC_GAP)),
                        ) {
                            Text(
                                text = "“",
                                fontSize = pxSp(120f),
                                lineHeight = pxSp(72f),
                                fontWeight = FontWeight.ExtraBold,
                                color = animText.copy(alpha = 0.28f),
                            )
                            selectedLines.take(4).forEach { line ->
                                Text(
                                    text = line,
                                    fontSize = pxSp(StorySpec.LYRIC_SIZE),
                                    lineHeight = pxSp(StorySpec.LYRIC_LINE_HEIGHT),
                                    fontWeight = FontWeight.Bold,
                                    color = animText,
                                    maxLines = 3,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }

                    // Meoify Credit Pill (raised above IG Story comments bar)
                    Surface(
                        shape = CircleShape,
                        color = animText.copy(alpha = 0.16f),
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(
                                start = pxDp(StorySpec.PAD_H),
                                bottom = pxDp(StorySpec.PILL_BOTTOM),
                            )
                            .height(pxDp(StorySpec.PILL_HEIGHT)),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxHeight()
                                .padding(horizontal = pxDp(StorySpec.PILL_PAD_H)),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(pxDp(StorySpec.PILL_GAP)),
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.ic_notification),
                                contentDescription = null,
                                tint = animText,
                                modifier = Modifier.size(pxDp(StorySpec.PILL_ICON)),
                            )
                            Text(
                                text = "Meoify",
                                fontSize = pxSp(StorySpec.PILL_FONT),
                                lineHeight = pxSp(StorySpec.PILL_FONT),
                                fontWeight = FontWeight.Bold,
                                color = animText,
                                style = TextStyle(
                                    platformStyle = PlatformTextStyle(includeFontPadding = false),
                                ),
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(14.dp))

            // Material 3 Expressive Color-Theme Pills (no outline border, padded so scaled/edge pills never clip)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 6.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                themes.forEachIndexed { idx, theme ->
                    val selected = idx == selectedThemeIndex
                    val scale by animateFloatAsState(
                        targetValue = if (selected) 1.05f else 1f,
                        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
                        label = "themePillScale",
                    )
                    val pillContainer by animateColorAsState(
                        targetValue = if (selected) {
                            MaterialTheme.colorScheme.secondaryContainer
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerHigh
                        },
                        label = "themePillBg",
                    )
                    val pillContent by animateColorAsState(
                        targetValue = if (selected) {
                            MaterialTheme.colorScheme.onSecondaryContainer
                        } else {
                            MaterialTheme.colorScheme.onSurface
                        },
                        label = "themePillFg",
                    )
                    Surface(
                        onClick = { selectedThemeIndex = idx },
                        shape = RoundedCornerShape(if (selected) 16.dp else 999.dp),
                        color = pillContainer,
                        tonalElevation = if (selected) 4.dp else 0.dp,
                        modifier = Modifier.scale(scale),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            if (idx == 0 && coverBitmap != null) {
                                Image(
                                    bitmap = coverBitmap!!.asImageBitmap(),
                                    contentDescription = theme.label,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .size(22.dp)
                                        .clip(CircleShape),
                                )
                            } else {
                                Box(
                                    modifier = Modifier
                                        .size(22.dp)
                                        .clip(CircleShape)
                                        .background(Brush.verticalGradient(listOf(theme.topColor, theme.bottomColor))),
                                )
                            }
                            Text(
                                text = theme.label,
                                style = MaterialTheme.typography.labelLarge,
                                color = pillContent,
                                fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.Medium,
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(16.dp))

            Button(
                onClick = {
                    if (busy) return@Button
                    busy = true
                    scope.launch {
                        val bmp = renderLyricsStoryBitmap(
                            context, trackTitle, trackArtist, coverBitmap, selectedLines, activeTheme,
                        )
                        val sent = bmp?.let { shareLyricsBitmapToInstagram(context, it, activeTheme) } ?: false
                        busy = false
                        if (!sent) {
                            onFeedback("Instagram not installed — opening share sheet")
                            bmp?.let { shareLyricsBitmapNative(context, it, trackTitle, trackArtist) }
                        }
                        onDismiss()
                    }
                },
                enabled = !busy,
                shape = RoundedCornerShape(50),
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color(0xFFE1306C),
                    contentColor = Color.White,
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp),
            ) {
                if (busy) {
                    com.meoify.music.ui.components.ExpressiveLoadingIndicator(modifier = Modifier.size(18.dp), color = Color.White)
                    Spacer(Modifier.width(10.dp))
                } else {
                    Icon(MeoifyIcons.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                }
                Text("Share to Instagram", fontWeight = FontWeight.Bold)
            }

            Spacer(Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                androidx.compose.material3.FilledTonalButton(
                    onClick = {
                        if (busy) return@FilledTonalButton
                        busy = true
                        scope.launch {
                            val bmp = renderLyricsStoryBitmap(
                                context, trackTitle, trackArtist, coverBitmap, selectedLines, activeTheme,
                            )
                            val saved = bmp?.let { saveLyricsBitmapToGallery(context, it, trackTitle) } ?: false
                            busy = false
                            onFeedback(if (saved) "Saved lyric card to Pictures/Meoify" else "Couldn't save image")
                        }
                    },
                    shape = com.meoify.music.ui.components.connectedHorizontalItemShape(0, 2, outer = 24.dp, inner = 6.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp),
                ) {
                    Icon(MeoifyIcons.Download, contentDescription = null, modifier = Modifier.size(17.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Save Image", fontWeight = FontWeight.SemiBold)
                }

                androidx.compose.material3.FilledTonalButton(
                    onClick = {
                        if (busy) return@FilledTonalButton
                        busy = true
                        scope.launch {
                            val bmp = renderLyricsStoryBitmap(
                                context, trackTitle, trackArtist, coverBitmap, selectedLines, activeTheme,
                            )
                            busy = false
                            bmp?.let { shareLyricsBitmapNative(context, it, trackTitle, trackArtist) }
                            onDismiss()
                        }
                    },
                    shape = com.meoify.music.ui.components.connectedHorizontalItemShape(1, 2, outer = 24.dp, inner = 6.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp),
                ) {
                    Icon(MeoifyIcons.Share, contentDescription = null, modifier = Modifier.size(17.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("More Apps", fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

private fun extractLyricCardColors(bitmap: Bitmap): Pair<Color, Color> {
    val w = bitmap.width.coerceAtLeast(1)
    val h = bitmap.height.coerceAtLeast(1)
    val stepX = (w / 10).coerceAtLeast(1)
    val stepY = (h / 10).coerceAtLeast(1)
    var rSum = 0L
    var gSum = 0L
    var bSum = 0L
    var count = 0L
    for (y in 0 until h step stepY) {
        for (x in 0 until w step stepX) {
            val px = bitmap.getPixel(x, y)
            rSum += android.graphics.Color.red(px)
            gSum += android.graphics.Color.green(px)
            bSum += android.graphics.Color.blue(px)
            count++
        }
    }
    if (count == 0L) return Color(0xFF5A235E) to Color(0xFF19121C)
    val r = (rSum / count).toInt()
    val g = (gSum / count).toInt()
    val b = (bSum / count).toInt()
    return Color(
        red = (r * 0.65f).toInt().coerceIn(28, 180),
        green = (g * 0.65f).toInt().coerceIn(24, 180),
        blue = (b * 0.65f).toInt().coerceIn(32, 180),
    ) to Color(
        red = (r * 0.25f).toInt().coerceIn(12, 72),
        green = (g * 0.25f).toInt().coerceIn(10, 72),
        blue = (b * 0.25f).toInt().coerceIn(16, 72),
    )
}

private suspend fun renderLyricsStoryBitmap(
    context: Context,
    trackTitle: String,
    trackArtist: String,
    coverBitmap: Bitmap?,
    selectedLines: List<String>,
    theme: LyricCardTheme,
): Bitmap? = withContext(Dispatchers.IO) {
    runCatching {
        val width = StorySpec.WIDTH.toInt()
        val height = StorySpec.HEIGHT.toInt()
        val bmp = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)

        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, 0f, 0f, height.toFloat(),
                theme.topColor.toArgb(), theme.bottomColor.toArgb(),
                Shader.TileMode.CLAMP,
            )
        }
        canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), bgPaint)

        // Soft ambient radial sheen matching preview
        val sheenPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = android.graphics.RadialGradient(
                width * 0.5f, height * 0.48f, width * 0.72f,
                theme.textColor.copy(alpha = 0.10f).toArgb(),
                android.graphics.Color.TRANSPARENT,
                Shader.TileMode.CLAMP,
            )
        }
        canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), sheenPaint)

        // Header: Subtle frosted pill container holding Album Art + Track Title + Artist
        val pad = StorySpec.PAD_H
        val headerTop = StorySpec.HEADER_TOP
        val artSize = StorySpec.ART_SIZE.toInt()
        val headerCardPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = theme.textColor.copy(alpha = 0.12f).toArgb()
        }
        val cardInset = 18f
        canvas.drawRoundRect(
            RectF(
                pad - cardInset,
                headerTop - cardInset,
                width - pad + cardInset,
                headerTop + artSize + cardInset,
            ),
            42f,
            42f,
            headerCardPaint,
        )
        if (coverBitmap != null) {
            val sideMin = min(coverBitmap.width, coverBitmap.height).coerceAtLeast(1)
            val cropped = Bitmap.createBitmap(artSize, artSize, Bitmap.Config.ARGB_8888)
            Canvas(cropped).drawBitmap(
                coverBitmap,
                Rect(
                    (coverBitmap.width - sideMin) / 2,
                    (coverBitmap.height - sideMin) / 2,
                    (coverBitmap.width + sideMin) / 2,
                    (coverBitmap.height + sideMin) / 2,
                ),
                Rect(0, 0, artSize, artSize),
                Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG),
            )
            val rounded = Bitmap.createBitmap(artSize, artSize, Bitmap.Config.ARGB_8888)
            val rc = Canvas(rounded)
            val rp = Paint(Paint.ANTI_ALIAS_FLAG)
            rc.drawRoundRect(
                RectF(0f, 0f, artSize.toFloat(), artSize.toFloat()),
                StorySpec.ART_RADIUS,
                StorySpec.ART_RADIUS,
                rp,
            )
            rp.xfermode = PorterDuffXfermode(PorterDuff.Mode.SRC_IN)
            rc.drawBitmap(cropped, 0f, 0f, rp)
            canvas.drawBitmap(rounded, pad, headerTop, Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))
        }

        val boldFont = ResourcesCompat.getFont(context, R.font.google_sans_flex_700)
            ?: Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        val regularFont = ResourcesCompat.getFont(context, R.font.google_sans_flex_400)
            ?: Typeface.DEFAULT

        val textLeft = pad + artSize + StorySpec.ART_GAP
        val titleWidth = (width - textLeft - pad).toInt().coerceAtLeast(200)
        val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG).apply {
            color = theme.textColor.toArgb()
            textSize = StorySpec.TITLE_SIZE
            typeface = boldFont
        }
        val titleLayout = StaticLayout.Builder.obtain(trackTitle, 0, trackTitle.length, titlePaint, titleWidth)
            .setMaxLines(1)
            .build()

        val artistPaint = TextPaint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG).apply {
            color = theme.textColor.copy(alpha = 0.78f).toArgb()
            textSize = StorySpec.ARTIST_SIZE
            typeface = regularFont
        }
        val artistLayout = StaticLayout.Builder.obtain(trackArtist, 0, trackArtist.length, artistPaint, titleWidth)
            .setMaxLines(1)
            .build()

        val totalHeaderTextH = titleLayout.height + StorySpec.TITLE_ARTIST_GAP + artistLayout.height
        val headerTextTop = headerTop + (artSize - totalHeaderTextH) / 2f
        canvas.save()
        canvas.translate(textLeft, headerTextTop)
        titleLayout.draw(canvas)
        canvas.translate(0f, titleLayout.height + StorySpec.TITLE_ARTIST_GAP)
        artistLayout.draw(canvas)
        canvas.restore()

        // Selected Lyric Lines (exact same font size, line height, and gap as preview) + quote mark
        val quotePaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG).apply {
            color = theme.textColor.copy(alpha = 0.28f).toArgb()
            textSize = 120f
            typeface = boldFont
        }
        val quoteH = 72f + StorySpec.LYRIC_GAP
        val lyricPaint = TextPaint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG).apply {
            color = theme.textColor.toArgb()
            textSize = StorySpec.LYRIC_SIZE
            typeface = boldFont
        }
        val lyricWidth = (width - pad * 2).toInt()
        val lineLayouts = selectedLines.take(4).map { line ->
            StaticLayout.Builder.obtain(line, 0, line.length, lyricPaint, lyricWidth)
                .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                .setMaxLines(3)
                .setLineSpacing(StorySpec.LYRIC_LINE_HEIGHT - StorySpec.LYRIC_SIZE * 1.15f, 1.0f)
                .build()
        }
        val totalLyricsH = quoteH.toInt() + lineLayouts.sumOf { it.height } +
            ((lineLayouts.size - 1).coerceAtLeast(0) * StorySpec.LYRIC_GAP).toInt()
        val safeTop = headerTop + artSize + 54f
        val safeBottom = height - StorySpec.PILL_BOTTOM - StorySpec.PILL_HEIGHT - 48f
        var currentY = safeTop + ((safeBottom - safeTop - totalLyricsH) / 2f).coerceAtLeast(0f)
        canvas.drawText("“", pad, currentY + 86f, quotePaint)
        currentY += quoteH
        lineLayouts.forEach { layout ->
            canvas.save()
            canvas.translate(pad, currentY)
            layout.draw(canvas)
            canvas.restore()
            currentY += layout.height + StorySpec.LYRIC_GAP
        }

        // Meoify Credit Pill (raised above IG Story comments bar)
        val pillH = StorySpec.PILL_HEIGHT
        val pillTop = height - StorySpec.PILL_BOTTOM - pillH
        val brandPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG).apply {
            color = theme.textColor.toArgb()
            textSize = StorySpec.PILL_FONT
            typeface = boldFont
        }
        val brandTextW = brandPaint.measureText("Meoify")
        val pillW = StorySpec.PILL_PAD_H * 2 + StorySpec.PILL_ICON + StorySpec.PILL_GAP + brandTextW
        val pillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = theme.textColor.copy(alpha = 0.16f).toArgb()
        }
        canvas.drawRoundRect(RectF(pad, pillTop, pad + pillW, pillTop + pillH), pillH / 2f, pillH / 2f, pillPaint)

        val iconLeft = (pad + StorySpec.PILL_PAD_H).toInt()
        val iconTop = (pillTop + (pillH - StorySpec.PILL_ICON) / 2f).toInt()
        ContextCompat.getDrawable(context, R.drawable.ic_notification)?.let { icon ->
            icon.setTint(theme.textColor.toArgb())
            icon.setBounds(
                iconLeft,
                iconTop,
                iconLeft + StorySpec.PILL_ICON.toInt(),
                iconTop + StorySpec.PILL_ICON.toInt(),
            )
            icon.draw(canvas)
        }
        val fm = brandPaint.fontMetrics
        val textBaseline = pillTop + (pillH - fm.ascent - fm.descent) / 2f
        canvas.drawText("Meoify", pad + StorySpec.PILL_PAD_H + StorySpec.PILL_ICON + StorySpec.PILL_GAP, textBaseline, brandPaint)

        bmp
    }.getOrNull()
}

private suspend fun writeTempStoryPng(context: Context, bmp: Bitmap): Uri? = withContext(Dispatchers.IO) {
    runCatching {
        val dir = File(context.cacheDir, "shared_cards").apply { mkdirs() }
        val file = File(dir, "lyrics_story_${System.currentTimeMillis()}.png")
        FileOutputStream(file).use { out -> bmp.compress(Bitmap.CompressFormat.PNG, 100, out) }
        FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    }.getOrNull()
}

private suspend fun shareLyricsBitmapToInstagram(
    context: Context,
    bmp: Bitmap,
    theme: LyricCardTheme,
): Boolean {
    val uri = writeTempStoryPng(context, bmp) ?: return false
    val intent = Intent("com.instagram.share.ADD_TO_STORY").apply {
        setDataAndType(uri, "image/png")
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        putExtra("source_application", FB_APP_ID)
        putExtra("top_background_color", String.format("#%06X", 0xFFFFFF and theme.topColor.toArgb()))
        putExtra("bottom_background_color", String.format("#%06X", 0xFFFFFF and theme.bottomColor.toArgb()))
    }
    if (intent.resolveActivity(context.packageManager) == null) return false
    context.grantUriPermission(IG_PKG, uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
    return runCatching {
        context.startActivity(intent)
        true
    }.getOrDefault(false)
}

private suspend fun shareLyricsBitmapNative(
    context: Context,
    bmp: Bitmap,
    title: String,
    artist: String,
) {
    val uri = writeTempStoryPng(context, bmp) ?: return
    val send = Intent(Intent.ACTION_SEND).apply {
        type = "image/png"
        putExtra(Intent.EXTRA_STREAM, uri)
        putExtra(Intent.EXTRA_TEXT, "$title — $artist")
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    runCatching { context.startActivity(Intent.createChooser(send, "Share lyrics")) }
}

private suspend fun saveLyricsBitmapToGallery(
    context: Context,
    bmp: Bitmap,
    title: String,
): Boolean = withContext(Dispatchers.IO) {
    runCatching {
        val safeName = title.replace(Regex("[^A-Za-z0-9_-]"), "_").take(32).ifBlank { "track" }
        val filename = "Meoify_Lyrics_${safeName}_${System.currentTimeMillis()}.png"
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val values = ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, filename)
                put(MediaStore.Images.Media.MIME_TYPE, "image/png")
                put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/Meoify")
            }
            val resolver = context.contentResolver
            val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values) ?: return@runCatching false
            resolver.openOutputStream(uri)?.use { out ->
                bmp.compress(Bitmap.CompressFormat.PNG, 95, out)
            } ?: return@runCatching false
            true
        } else {
            val dir = File(context.cacheDir, "shared_cards").apply { mkdirs() }
            FileOutputStream(File(dir, filename)).use { out -> bmp.compress(Bitmap.CompressFormat.PNG, 95, out) }
            true
        }
    }.getOrDefault(false)
}
