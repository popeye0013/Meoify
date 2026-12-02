package com.meoify.music.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.Rect
import android.graphics.RectF
import android.os.Build
import android.os.Bundle
import android.util.SizeF
import android.widget.RemoteViews
import androidx.annotation.LayoutRes
import com.meoify.music.MainActivity
import com.meoify.music.MeoifyApplication
import com.meoify.music.R
import com.meoify.music.data.model.Track
import com.meoify.music.playback.PlayerUiState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import java.net.HttpURLConnection
import java.net.URL
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

enum class ArtShape {
    NONE,
    SQUIRCLE,
    SCALLOPED_FLOWER,
    CIRCLE,
}

enum class ResponsiveLayoutSize {
    COMPACT_4X1,
    SQUARE_2X2,
    WIDE_3X2,
}

/** Shared widget helpers for bitmap shaping, artwork caching, and RemoteViews binding. */
object MusicWidgetSupport {
    const val ACTION_PLAY_PAUSE = "com.meoify.music.widget.PLAY_PAUSE"
    const val ACTION_NEXT = "com.meoify.music.widget.NEXT"
    const val ACTION_PREV = "com.meoify.music.widget.PREV"
    const val ACTION_REFRESH = "com.meoify.music.widget.REFRESH"

    @Volatile
    private var cachedUrl: String? = null

    @Volatile
    private var cachedBitmap: Bitmap? = null

    @Volatile
    private var lastKnownTrack: Track? = null

    fun resolveEffectiveState(context: Context, state: PlayerUiState): PlayerUiState {
        if (state.track != null) {
            lastKnownTrack = state.track
            return state
        }
        lastKnownTrack?.let { cached ->
            return state.copy(track = cached, isPlaying = false)
        }
        val app = context.applicationContext as? MeoifyApplication ?: return state
        val library = runCatching { runBlocking { app.container.library.current() } }.getOrNull()
            ?: return state
        val lastEvent = library.listeningHistory.maxByOrNull { it.timestampMs }
        val fallbackTrack = if (lastEvent != null) {
            Track(
                id = lastEvent.trackId,
                title = lastEvent.title,
                artist = lastEvent.artist,
                album = lastEvent.album,
                albumId = lastEvent.albumId,
                thumbnailUrl = lastEvent.thumbnailUrl,
                durationMs = lastEvent.durationMs,
            )
        } else {
            library.recent.firstOrNull()
        }
        if (fallbackTrack != null) {
            lastKnownTrack = fallbackTrack
            return state.copy(track = fallbackTrack, isPlaying = false)
        }
        return state
    }

    fun resolveResponsiveSize(minWidthDp: Int, minHeightDp: Int): ResponsiveLayoutSize = when {
        minHeightDp > 0 && minHeightDp < 100 -> ResponsiveLayoutSize.COMPACT_4X1
        minWidthDp > 0 && minWidthDp < 185 -> ResponsiveLayoutSize.SQUARE_2X2
        else -> ResponsiveLayoutSize.WIDE_3X2
    }

    fun progressPermille(state: PlayerUiState): Int {
        val duration = state.durationMs
        if (duration <= 0L) return 0
        return ((state.positionMs * 1000L) / duration).toInt().coerceIn(0, 1000)
    }

    fun getCachedArtwork(url: String?): Bitmap? {
        if (url.isNullOrBlank()) return null
        return if (url == cachedUrl) cachedBitmap else null
    }

    fun fetchArtworkAsync(
        url: String,
        onReady: (Bitmap) -> Unit,
    ) {
        getCachedArtwork(url)?.let {
            onReady(it)
            return
        }
        CoroutineScope(Dispatchers.IO).launch {
            val bmp = runCatching {
                val conn = URL(url).openConnection() as HttpURLConnection
                conn.connectTimeout = 5000
                conn.readTimeout = 5000
                conn.inputStream.use { BitmapFactory.decodeStream(it) }
            }.getOrNull() ?: return@launch
            cachedUrl = url
            cachedBitmap = bmp
            onReady(bmp)
        }
    }

    fun missingArtworkBitmap(
        context: Context,
        shape: ArtShape,
        sizePx: Int,
    ): Bitmap {
        val targetSize = sizePx.coerceAtLeast(64)
        val raw = Bitmap.createBitmap(targetSize, targetSize, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(raw)
        canvas.drawColor(android.graphics.Color.parseColor("#D62828"))
        androidx.core.content.ContextCompat.getDrawable(context, R.drawable.ic_missing_artwork)?.let { drawable ->
            val pad = (targetSize * 0.16f).toInt()
            drawable.setBounds(pad, pad, targetSize - pad, targetSize - pad)
            drawable.draw(canvas)
        }
        return shapeArtworkBitmap(raw, shape, targetSize)
    }

    fun shapeArtworkBitmap(
        source: Bitmap,
        shape: ArtShape,
        sizePx: Int,
    ): Bitmap {
        val targetSize = sizePx.coerceAtLeast(64)
        val scaled = centerCropSquare(source, targetSize)
        if (shape == ArtShape.NONE) return scaled

        val output = Bitmap.createBitmap(targetSize, targetSize, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(output)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        val path = Path()
        val half = targetSize / 2f

        when (shape) {
            ArtShape.SQUIRCLE -> {
                val radius = targetSize * 0.24f
                path.addRoundRect(
                    RectF(0f, 0f, targetSize.toFloat(), targetSize.toFloat()),
                    radius,
                    radius,
                    Path.Direction.CW,
                )
            }
            ArtShape.CIRCLE -> {
                path.addCircle(half, half, half, Path.Direction.CW)
            }
            ArtShape.SCALLOPED_FLOWER -> {
                val lobes = 10
                val steps = 180
                for (i in 0..steps) {
                    val theta = (2.0 * Math.PI * i) / steps
                    val r = half * (0.86f + 0.13f * cos(lobes * theta).toFloat())
                    val x = half + r * cos(theta).toFloat()
                    val y = half + r * sin(theta).toFloat()
                    if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
                }
                path.close()
            }
            ArtShape.NONE -> Unit
        }

        canvas.drawPath(path, paint)
        paint.xfermode = PorterDuffXfermode(PorterDuff.Mode.SRC_IN)
        canvas.drawBitmap(scaled, 0f, 0f, paint)
        return output
    }

    private fun centerCropSquare(source: Bitmap, targetSize: Int): Bitmap {
        val side = min(source.width, source.height).coerceAtLeast(1)
        val left = (source.width - side) / 2
        val top = (source.height - side) / 2
        val result = Bitmap.createBitmap(targetSize, targetSize, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(result)
        val srcRect = Rect(left, top, left + side, top + side)
        val dstRect = Rect(0, 0, targetSize, targetSize)
        canvas.drawBitmap(source, srcRect, dstRect, Paint(Paint.FILTER_BITMAP_FLAG))
        return result
    }

    fun bindPlaybackViews(
        context: Context,
        views: RemoteViews,
        providerClass: Class<out AppWidgetProvider>,
        state: PlayerUiState,
        artwork: Bitmap?,
        artShape: ArtShape,
        artSizePx: Int,
        hasProgressBar: Boolean,
    ) {
        val track = state.track
        views.setTextViewText(R.id.widget_title, track?.title ?: context.getString(R.string.app_name))
        views.setTextViewText(
            R.id.widget_artist,
            track?.artist?.takeIf { it.isNotBlank() } ?: "Play something",
        )
        views.setImageViewResource(
            R.id.widget_play_pause,
            if (state.isPlaying) R.drawable.widget_ic_pause else R.drawable.widget_ic_play,
        )

        if (artwork != null && !state.isPreparing) {
            views.setImageViewBitmap(
                R.id.widget_art,
                shapeArtworkBitmap(artwork, artShape, artSizePx),
            )
        } else {
            views.setImageViewBitmap(
                R.id.widget_art,
                missingArtworkBitmap(context, artShape, artSizePx),
            )
        }

        if (hasProgressBar) {
            views.setProgressBar(R.id.widget_progress, 1000, progressPermille(state), false)
        }

        val reqBase = providerClass.name.hashCode() and 0x0FFF_FFFF
        views.setOnClickPendingIntent(
            R.id.widget_play_pause,
            actionPendingIntent(context, providerClass, ACTION_PLAY_PAUSE, reqBase + 1),
        )
        views.setOnClickPendingIntent(
            R.id.widget_next,
            actionPendingIntent(context, providerClass, ACTION_NEXT, reqBase + 2),
        )
        views.setOnClickPendingIntent(
            R.id.widget_prev,
            actionPendingIntent(context, providerClass, ACTION_PREV, reqBase + 3),
        )

        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val openPi = PendingIntent.getActivity(
            context,
            reqBase + 4,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        views.setOnClickPendingIntent(R.id.widget_root, openPi)
        views.setOnClickPendingIntent(R.id.widget_art, openPi)
    }

    private fun actionPendingIntent(
        context: Context,
        providerClass: Class<out AppWidgetProvider>,
        action: String,
        requestCode: Int,
    ): PendingIntent {
        val intent = Intent(context, providerClass).apply { this.action = action }
        return PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }
}

/** Base provider handling playback control broadcasts and async artwork updates uniformly. */
abstract class BaseMusicWidgetProvider : AppWidgetProvider() {

    protected abstract val artShape: ArtShape
    protected abstract val artSizePx: Int
    protected abstract val hasProgressBar: Boolean

    @LayoutRes
    protected abstract fun layoutForOptions(options: Bundle): Int

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray,
    ) {
        val app = context.applicationContext as? MeoifyApplication
        val raw = app?.container?.player?.state?.value ?: PlayerUiState()
        val state = MusicWidgetSupport.resolveEffectiveState(context, raw)
        updateIds(context, appWidgetManager, appWidgetIds, state)
    }

    override fun onAppWidgetOptionsChanged(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetId: Int,
        newOptions: Bundle,
    ) {
        super.onAppWidgetOptionsChanged(context, appWidgetManager, appWidgetId, newOptions)
        val app = context.applicationContext as? MeoifyApplication
        val raw = app?.container?.player?.state?.value ?: PlayerUiState()
        val state = MusicWidgetSupport.resolveEffectiveState(context, raw)
        updateIds(context, appWidgetManager, intArrayOf(appWidgetId), state)
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        val app = context.applicationContext as? MeoifyApplication ?: return
        when (intent.action) {
            MusicWidgetSupport.ACTION_PLAY_PAUSE -> app.container.player.togglePlayPause()
            MusicWidgetSupport.ACTION_NEXT -> app.container.player.skipNext()
            MusicWidgetSupport.ACTION_PREV -> app.container.player.skipPrevious()
            MusicWidgetSupport.ACTION_REFRESH -> {
                val mgr = AppWidgetManager.getInstance(context)
                val ids = mgr.getAppWidgetIds(ComponentName(context, javaClass))
                if (ids.isNotEmpty()) {
                    val state = MusicWidgetSupport.resolveEffectiveState(context, app.container.player.state.value)
                    updateIds(context, mgr, ids, state)
                }
            }
        }
    }

    fun updateFromState(context: Context, state: PlayerUiState) {
        val mgr = AppWidgetManager.getInstance(context)
        val ids = mgr.getAppWidgetIds(ComponentName(context, javaClass))
        if (ids.isEmpty()) return
        val effective = MusicWidgetSupport.resolveEffectiveState(context, state)
        updateIds(context, mgr, ids, effective)
    }

    private fun updateIds(
        context: Context,
        mgr: AppWidgetManager,
        ids: IntArray,
        state: PlayerUiState,
    ) {
        val artUrl = state.track?.thumbnailUrl
        val cached = MusicWidgetSupport.getCachedArtwork(artUrl)
        renderAll(context, mgr, ids, state, cached)

        if (!artUrl.isNullOrBlank() && cached == null) {
            MusicWidgetSupport.fetchArtworkAsync(artUrl) { bitmap ->
                renderAll(context, mgr, ids, state, bitmap)
            }
        }
    }

    protected open fun buildRemoteViews(
        context: Context,
        mgr: AppWidgetManager,
        appWidgetId: Int,
        state: PlayerUiState,
        artwork: Bitmap?,
    ): RemoteViews {
        val options = mgr.getAppWidgetOptions(appWidgetId)
        val layoutRes = layoutForOptions(options)
        val views = RemoteViews(context.packageName, layoutRes)
        MusicWidgetSupport.bindPlaybackViews(
            context = context,
            views = views,
            providerClass = javaClass,
            state = state,
            artwork = artwork,
            artShape = artShape,
            artSizePx = artSizePx,
            hasProgressBar = hasProgressBar,
        )
        return views
    }

    private fun renderAll(
        context: Context,
        mgr: AppWidgetManager,
        ids: IntArray,
        state: PlayerUiState,
        artwork: Bitmap?,
    ) {
        for (id in ids) {
            mgr.updateAppWidget(id, buildRemoteViews(context, mgr, id, state, artwork))
        }
    }
}

/** Updates all placed Meoify home screen widgets whenever playback state changes. */
object MusicWidgetUpdater {
    private val providers: List<BaseMusicWidgetProvider> by lazy {
        listOf(
            PixelSquircleWidgetProvider(),
            ExpressiveScallopedWidgetProvider(),
            CompactDarkWidgetProvider(),
            ResponsiveGridWidgetProvider(),
        )
    }

    fun updateAll(context: Context, state: PlayerUiState) {
        val effective = MusicWidgetSupport.resolveEffectiveState(context, state)
        for (provider in providers) {
            provider.updateFromState(context, effective)
        }
    }
}
