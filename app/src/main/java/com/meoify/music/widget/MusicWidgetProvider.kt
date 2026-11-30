package com.meoify.music.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.widget.RemoteViews
import com.meoify.music.MainActivity
import com.meoify.music.MeoifyApplication
import com.meoify.music.R
import com.meoify.music.playback.PlayerUiState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.net.HttpURLConnection
import java.net.URL

class MusicWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        val app = context.applicationContext as? MeoifyApplication
        val state = app?.container?.player?.state?.value ?: PlayerUiState()
        for (id in appWidgetIds) {
            updateWidget(context, appWidgetManager, id, state)
        }
        // Refresh artwork async if needed
        if (state.track?.thumbnailUrl != null) {
            fetchArtworkAndUpdate(context, state)
        }
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        val app = context.applicationContext as? MeoifyApplication ?: return
        when (intent.action) {
            ACTION_PLAY_PAUSE -> app.container.player.togglePlayPause()
            ACTION_NEXT -> app.container.player.skipNext()
            ACTION_PREV -> app.container.player.skipPrevious()
            ACTION_REFRESH -> requestUpdate(context)
        }
    }

    companion object {
        const val ACTION_PLAY_PAUSE = "com.meoify.music.widget.PLAY_PAUSE"
        const val ACTION_NEXT = "com.meoify.music.widget.NEXT"
        const val ACTION_PREV = "com.meoify.music.widget.PREV"
        const val ACTION_REFRESH = "com.meoify.music.widget.REFRESH"

        fun requestUpdate(context: Context) {
            val intent = Intent(context, MusicWidgetProvider::class.java).apply {
                action = AppWidgetManager.ACTION_APPWIDGET_UPDATE
                val ids = AppWidgetManager.getInstance(context).getAppWidgetIds(
                    ComponentName(context, MusicWidgetProvider::class.java),
                )
                putExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS, ids)
            }
            context.sendBroadcast(intent)
        }

        fun updateFromState(context: Context, state: PlayerUiState) {
            val mgr = AppWidgetManager.getInstance(context)
            val ids = mgr.getAppWidgetIds(ComponentName(context, MusicWidgetProvider::class.java))
            if (ids.isEmpty()) return
            for (id in ids) updateWidget(context, mgr, id, state)
            state.track?.thumbnailUrl?.let { fetchArtworkAndUpdate(context, state) }
        }

        private fun updateWidget(
            context: Context,
            mgr: AppWidgetManager,
            appWidgetId: Int,
            state: PlayerUiState,
        ) {
            val views = RemoteViews(context.packageName, R.layout.widget_music_player)
            val track = state.track
            views.setTextViewText(R.id.widget_title, track?.title ?: context.getString(R.string.app_name))
            views.setTextViewText(R.id.widget_artist, track?.artist?.takeIf { it.isNotBlank() } ?: "Play something")
            views.setImageViewResource(
                R.id.widget_play_pause,
                if (state.isPlaying) R.drawable.widget_ic_pause else R.drawable.widget_ic_play,
            )
            views.setImageViewResource(R.id.widget_art, R.drawable.ic_launcher_foreground)

            views.setOnClickPendingIntent(R.id.widget_play_pause, actionPendingIntent(context, ACTION_PLAY_PAUSE, 1))
            views.setOnClickPendingIntent(R.id.widget_next, actionPendingIntent(context, ACTION_NEXT, 2))
            views.setOnClickPendingIntent(R.id.widget_prev, actionPendingIntent(context, ACTION_PREV, 3))

            val openIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            val openPi = PendingIntent.getActivity(
                context, 4, openIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            views.setOnClickPendingIntent(R.id.widget_root, openPi)
            views.setOnClickPendingIntent(R.id.widget_art, openPi)

            mgr.updateAppWidget(appWidgetId, views)
        }

        private fun actionPendingIntent(context: Context, action: String, req: Int): PendingIntent {
            val intent = Intent(context, MusicWidgetProvider::class.java).apply { this.action = action }
            return PendingIntent.getBroadcast(
                context, req, intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
        }

        private fun fetchArtworkAndUpdate(context: Context, state: PlayerUiState) {
            val url = state.track?.thumbnailUrl ?: return
            CoroutineScope(Dispatchers.IO).launch {
                val bmp = runCatching { downloadBitmap(url) }.getOrNull() ?: return@launch
                val mgr = AppWidgetManager.getInstance(context)
                val ids = mgr.getAppWidgetIds(ComponentName(context, MusicWidgetProvider::class.java))
                if (ids.isEmpty()) return@launch
                val views = RemoteViews(context.packageName, R.layout.widget_music_player)
                views.setImageViewBitmap(R.id.widget_art, bmp)
                views.setTextViewText(R.id.widget_title, state.track?.title ?: context.getString(R.string.app_name))
                views.setTextViewText(R.id.widget_artist, state.track?.artist?.takeIf { it.isNotBlank() } ?: "Play something")
                views.setImageViewResource(
                    R.id.widget_play_pause,
                    if (state.isPlaying) R.drawable.widget_ic_pause else R.drawable.widget_ic_play,
                )
                views.setOnClickPendingIntent(R.id.widget_play_pause, actionPendingIntent(context, ACTION_PLAY_PAUSE, 1))
                views.setOnClickPendingIntent(R.id.widget_next, actionPendingIntent(context, ACTION_NEXT, 2))
                views.setOnClickPendingIntent(R.id.widget_prev, actionPendingIntent(context, ACTION_PREV, 3))
                val openIntent = Intent(context, MainActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                }
                val openPi = PendingIntent.getActivity(context, 4, openIntent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
                views.setOnClickPendingIntent(R.id.widget_root, openPi)
                views.setOnClickPendingIntent(R.id.widget_art, openPi)
                for (id in ids) mgr.updateAppWidget(id, views)
            }
        }

        private fun downloadBitmap(url: String): Bitmap? {
            val conn = (URL(url).openConnection() as HttpURLConnection).apply {
                connectTimeout = 5000
                readTimeout = 5000
            }
            val bytes = conn.inputStream.use { it.readBytes() }
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
            val sample = when {
                bounds.outWidth > 512 || bounds.outHeight > 512 -> 2
                else -> 1
            }
            val opts = BitmapFactory.Options().apply { inSampleSize = sample }
            return BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts)
        }
    }
}
