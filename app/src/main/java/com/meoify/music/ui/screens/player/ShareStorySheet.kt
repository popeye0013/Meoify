package com.meoify.music.ui.screens.player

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
import androidx.compose.foundation.Image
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
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.core.content.res.ResourcesCompat
import coil3.ImageLoader
import coil3.request.ImageRequest
import coil3.request.allowHardware
import coil3.toBitmap
import com.meoify.music.R
import com.meoify.music.data.model.Track
import com.meoify.music.data.remote.Artwork
import com.meoify.music.ui.components.ArtworkImage
import com.meoify.music.ui.components.rememberTrackCover
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import kotlin.math.min

private const val INSTAGRAM_PACKAGE = "com.instagram.android"
private const val FB_APP_ID_PLACEHOLDER = "[YOUR_FB_APP_ID]"

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ShareStorySheet(
    track: Track,
    onDismiss: () -> Unit,
    onFeedback: (String) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val coverUrl = rememberTrackCover(track)
    val highResCoverUrl = remember(track.thumbnailUrl, coverUrl) {
        Artwork.songArt(track.thumbnailUrl) ?: coverUrl
    }

    var coverBitmap by remember(highResCoverUrl) { mutableStateOf<Bitmap?>(null) }
    var gradientColors by remember(highResCoverUrl) {
        mutableStateOf(Color(0xFF4A1D4D) to Color(0xFF141118))
    }
    var busy by remember { mutableStateOf(false) }

    LaunchedEffect(highResCoverUrl) {
        if (highResCoverUrl.isNullOrBlank()) return@LaunchedEffect
        val loaded = withContext(Dispatchers.IO) {
            runCatching {
                val loader = ImageLoader(context)
                val req = ImageRequest.Builder(context)
                    .data(highResCoverUrl)
                    .size(1080, 1080)
                    .allowHardware(false)
                    .build()
                loader.execute(req).image?.toBitmap()
            }.getOrNull()
        }
        if (loaded != null) {
            coverBitmap = loaded
            gradientColors = withContext(Dispatchers.Default) {
                extractAdaptiveGradient(loaded)
            }
        }
    }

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
            Text(
                text = "Share Track",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.ExtraBold,
            )
            Text(
                text = "Share as a 9:16 story card or send the link",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            Spacer(Modifier.height(16.dp))

            // 9:16 Share Card Preview
            ShareStoryCardPreview(
                track = track,
                coverUrl = coverUrl,
                coverBitmap = coverBitmap,
                topColor = gradientColors.first,
                bottomColor = gradientColors.second,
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
                        val result = shareToInstagramStory(
                            context = context,
                            track = track,
                            coverBitmap = coverBitmap,
                            topColor = gradientColors.first,
                            bottomColor = gradientColors.second,
                        )
                        busy = false
                        if (!result) {
                            onFeedback("Instagram not installed — opening share sheet")
                            shareTrackNative(context, track, coverBitmap, gradientColors.first, gradientColors.second)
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

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                OutlinedButton(
                    onClick = {
                        if (busy) return@OutlinedButton
                        busy = true
                        scope.launch {
                            shareTrackNative(context, track, coverBitmap, gradientColors.first, gradientColors.second)
                            busy = false
                            onDismiss()
                        }
                    },
                    shape = com.meoify.music.ui.components.connectedHorizontalItemShape(0, 2, outer = 20.dp, inner = 6.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(46.dp),
                ) {
                    Icon(MeoifyIcons.Share, contentDescription = null, modifier = Modifier.size(17.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Card & Apps", fontWeight = FontWeight.SemiBold)
                }

                OutlinedButton(
                    onClick = {
                        shareTrackLinkOnly(context, track)
                        onDismiss()
                    },
                    shape = com.meoify.music.ui.components.connectedHorizontalItemShape(1, 2, outer = 20.dp, inner = 6.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(46.dp),
                ) {
                    Text("Send Link / DM", fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

@Composable
fun ShareStoryCardPreview(
    track: Track,
    coverUrl: Any?,
    coverBitmap: Bitmap?,
    topColor: Color,
    bottomColor: Color,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(22.dp),
        tonalElevation = 6.dp,
        modifier = modifier.shadow(16.dp, RoundedCornerShape(22.dp)),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Brush.verticalGradient(listOf(topColor, bottomColor)))
                .padding(horizontal = 18.dp, vertical = 20.dp),
        ) {
            Column(
                modifier = Modifier.fillMaxSize(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.SpaceBetween,
            ) {
                Spacer(Modifier.height(8.dp))

                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    val artMod = Modifier
                        .fillMaxWidth(0.84f)
                        .aspectRatio(1f)
                        .shadow(14.dp, RoundedCornerShape(18.dp))
                        .clip(RoundedCornerShape(18.dp))
                    if (coverBitmap != null) {
                        Image(
                            bitmap = coverBitmap.asImageBitmap(),
                            contentDescription = track.title,
                            contentScale = ContentScale.Crop,
                            modifier = artMod,
                        )
                    } else {
                        ArtworkImage(
                            url = coverUrl?.toString(),
                            contentDescription = track.title,
                            contentScale = ContentScale.Crop,
                            modifier = artMod,
                        )
                    }

                    Spacer(Modifier.height(16.dp))

                    Text(
                        text = track.title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color.White,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center,
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = track.artist,
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.8f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center,
                    )
                }

                Surface(
                    shape = CircleShape,
                    color = Color.White.copy(alpha = 0.16f),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_notification),
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(14.dp),
                        )
                        Text(
                            text = "Meoify",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                        )
                    }
                }
            }
        }
    }
}

private fun extractAdaptiveGradient(bitmap: Bitmap): Pair<Color, Color> {
    val w = bitmap.width.coerceAtLeast(1)
    val h = bitmap.height.coerceAtLeast(1)
    val stepX = (w / 12).coerceAtLeast(1)
    val stepY = (h / 12).coerceAtLeast(1)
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
    if (count == 0L) return Color(0xFF4A1D4D) to Color(0xFF141118)
    val r = (rSum / count).toInt()
    val g = (gSum / count).toInt()
    val b = (bSum / count).toInt()
    // Darken slightly so white title/artist text always has high contrast.
    val top = Color(
        red = (r * 0.62f).toInt().coerceIn(24, 175),
        green = (g * 0.62f).toInt().coerceIn(20, 175),
        blue = (b * 0.62f).toInt().coerceIn(28, 175),
    )
    val bottom = Color(
        red = (r * 0.24f).toInt().coerceIn(12, 70),
        green = (g * 0.24f).toInt().coerceIn(10, 70),
        blue = (b * 0.24f).toInt().coerceIn(16, 70),
    )
    return top to bottom
}

private suspend fun renderAndSaveStoryCard(
    context: Context,
    track: Track,
    coverBitmap: Bitmap?,
    topColor: Color,
    bottomColor: Color,
): Uri? = withContext(Dispatchers.IO) {
    runCatching {
        val width = 1080
        val height = 1920
        val bmp = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)

        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f,
                0f,
                0f,
                height.toFloat(),
                topColor.toArgb(),
                bottomColor.toArgb(),
                Shader.TileMode.CLAMP,
            )
        }
        canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), bgPaint)

        // Centered album artwork (680x680 rounded)
        val artSize = 680
        val artLeft = (width - artSize) / 2f
        val artTop = 420f
        if (coverBitmap != null) {
            val rounded = roundedCenterCrop(coverBitmap, artSize, 52f)
            canvas.drawBitmap(rounded, artLeft, artTop, null)
        } else {
            val fallbackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = android.graphics.Color.argb(40, 255, 255, 255)
            }
            canvas.drawRoundRect(
                RectF(artLeft, artTop, artLeft + artSize, artTop + artSize),
                52f,
                52f,
                fallbackPaint,
            )
        }

        // Track title
        val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.WHITE
            textSize = 58f
            typeface = ResourcesCompat.getFont(context, R.font.google_sans_flex_700)
        ?: Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.LEFT
        }
        val titleWidth = 860
        val titleLayout = StaticLayout.Builder
            .obtain(track.title, 0, track.title.length, titlePaint, titleWidth)
            .setAlignment(Layout.Alignment.ALIGN_CENTER)
            .setMaxLines(2)
            .build()
        canvas.save()
        canvas.translate((width - titleWidth) / 2f, artTop + artSize + 74f)
        titleLayout.draw(canvas)
        canvas.restore()

        // Artist name
        val artistPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.argb(205, 255, 255, 255)
            textSize = 40f
            typeface = ResourcesCompat.getFont(context, R.font.google_sans_flex_400) ?: Typeface.DEFAULT
        }
        val artistLayout = StaticLayout.Builder
            .obtain(track.artist, 0, track.artist.length, artistPaint, titleWidth)
            .setAlignment(Layout.Alignment.ALIGN_CENTER)
            .setMaxLines(1)
            .build()
        canvas.save()
        canvas.translate(
            (width - titleWidth) / 2f,
            artTop + artSize + 74f + titleLayout.height + 22f,
        )
        artistLayout.draw(canvas)
        canvas.restore()

        // Meoify branding pill at bottom
        val pillWidth = 280f
        val pillHeight = 84f
        val pillLeft = (width - pillWidth) / 2f
        val pillTop = height - 210f
        val pillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.argb(44, 255, 255, 255)
        }
        canvas.drawRoundRect(
            RectF(pillLeft, pillTop, pillLeft + pillWidth, pillTop + pillHeight),
            pillHeight / 2f,
            pillHeight / 2f,
            pillPaint,
        )
        ContextCompat.getDrawable(context, R.drawable.ic_notification)?.let { icon ->
            icon.setTint(android.graphics.Color.WHITE)
            val iconSize = 42
            val iconLeft = (pillLeft + 44f).toInt()
            val iconTop = (pillTop + (pillHeight - iconSize) / 2f).toInt()
            icon.setBounds(iconLeft, iconTop, iconLeft + iconSize, iconTop + iconSize)
            icon.draw(canvas)
        }
        val brandPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.WHITE
            textSize = 36f
            typeface = ResourcesCompat.getFont(context, R.font.google_sans_flex_700)
        ?: Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        canvas.drawText("Meoify", pillLeft + 104f, pillTop + 54f, brandPaint)

        val dir = File(context.cacheDir, "shared_cards").apply { mkdirs() }
        val file = File(dir, "story_${track.id.ifBlank { "track" }}.png")
        FileOutputStream(file).use { out ->
            bmp.compress(Bitmap.CompressFormat.PNG, 95, out)
        }
        FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    }.getOrNull()
}

private fun roundedCenterCrop(source: Bitmap, targetSize: Int, cornerRadius: Float): Bitmap {
    val side = min(source.width, source.height).coerceAtLeast(1)
    val left = (source.width - side) / 2
    val top = (source.height - side) / 2
    val cropped = Bitmap.createBitmap(targetSize, targetSize, Bitmap.Config.ARGB_8888)
    Canvas(cropped).drawBitmap(
        source,
        Rect(left, top, left + side, top + side),
        Rect(0, 0, targetSize, targetSize),
        Paint(Paint.FILTER_BITMAP_FLAG),
    )

    val out = Bitmap.createBitmap(targetSize, targetSize, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(out)
    val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    canvas.drawRoundRect(
        RectF(0f, 0f, targetSize.toFloat(), targetSize.toFloat()),
        cornerRadius,
        cornerRadius,
        paint,
    )
    paint.xfermode = PorterDuffXfermode(PorterDuff.Mode.SRC_IN)
    canvas.drawBitmap(cropped, 0f, 0f, paint)
    return out
}

private suspend fun shareToInstagramStory(
    context: Context,
    track: Track,
    coverBitmap: Bitmap?,
    topColor: Color,
    bottomColor: Color,
): Boolean {
    val uri = renderAndSaveStoryCard(context, track, coverBitmap, topColor, bottomColor) ?: return false
    val songUrl = "https://music.youtube.com/watch?v=${track.id}"
    val intent = Intent("com.instagram.share.ADD_TO_STORY").apply {
        setDataAndType(uri, "image/png")
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        putExtra("source_application", FB_APP_ID_PLACEHOLDER)
        putExtra("content_url", songUrl)
        putExtra("top_background_color", String.format("#%06X", 0xFFFFFF and topColor.toArgb()))
        putExtra("bottom_background_color", String.format("#%06X", 0xFFFFFF and bottomColor.toArgb()))
    }
    if (intent.resolveActivity(context.packageManager) == null) return false
    context.grantUriPermission(INSTAGRAM_PACKAGE, uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
    return runCatching {
        context.startActivity(intent)
        true
    }.getOrDefault(false)
}

private suspend fun shareTrackNative(
    context: Context,
    track: Track,
    coverBitmap: Bitmap?,
    topColor: Color,
    bottomColor: Color,
) {
    val uri = renderAndSaveStoryCard(context, track, coverBitmap, topColor, bottomColor)
    if (uri == null) {
        shareTrackLinkOnly(context, track)
        return
    }
    val songUrl = "https://music.youtube.com/watch?v=${track.id}"
    val send = Intent(Intent.ACTION_SEND).apply {
        type = "image/png"
        putExtra(Intent.EXTRA_STREAM, uri)
        putExtra(Intent.EXTRA_TEXT, "$songUrl\n\n${track.title} — ${track.artist}")
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    runCatching {
        context.startActivity(Intent.createChooser(send, "Share song card"))
    }.onFailure {
        shareTrackLinkOnly(context, track)
    }
}

private fun shareTrackLinkOnly(context: Context, track: Track) {
    val songUrl = "https://music.youtube.com/watch?v=${track.id}"
    val send = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_TEXT, "$songUrl\n\n${track.title} — ${track.artist}")
    }
    runCatching {
        context.startActivity(Intent.createChooser(send, "Share song"))
    }
}
