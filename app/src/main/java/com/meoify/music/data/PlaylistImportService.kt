package com.meoify.music.data

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.meoify.music.MainActivity
import com.meoify.music.MeoifyApplication
import com.meoify.music.R
import com.meoify.music.data.MusicRepository.PlaylistAnalysis
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class PlaylistImportProgress(
    val title: String,
    val done: Int,
    val total: Int,
    val detail: String,
)

/**
 * Runs playlist imports as a foreground service with a detailed progress
 * notification so large imports stay alive even when the app is backgrounded.
 */
class PlaylistImportService : Service() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var wakeLock: PowerManager.WakeLock? = null
    private var lastNotifyMs: Long = 0L

    override fun onCreate() {
        super.onCreate()
        createChannel(this)
        val initial = _progress.value
        val notification = buildProgressNotification(
            title = initial?.title ?: "Playlist import",
            done = initial?.done ?: 0,
            total = initial?.total ?: 0,
            detail = initial?.detail ?: "Starting import…",
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC,
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
        runCatching {
            val pm = getSystemService(Context.POWER_SERVICE) as? PowerManager
            wakeLock = pm?.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "Meoify:ImportWakeLock")
                ?.apply {
                    setReferenceCounted(false)
                    acquire(30 * 60 * 1000L)
                }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val job = pendingJob ?: run {
            stopSelfResult(startId)
            return START_NOT_STICKY
        }
        pendingJob = null
        val app = application as MeoifyApplication
        scope.launch {
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            try {
                val total = job.analysis.trackCount
                updateProgress(
                    nm,
                    PlaylistImportProgress(
                        title = job.analysis.title,
                        done = 0,
                        total = total,
                        detail = if (total > 0) "Matching 0 of $total songs…" else "Preparing tracks…",
                    ),
                )
                val playlist = app.container.repository.completePlaylistImport(job.analysis) { done, count ->
                    val detail = if (count > 0) {
                        "$done of $count imported"
                    } else {
                        "Importing songs…"
                    }
                    updateProgress(
                        nm,
                        PlaylistImportProgress(
                            title = job.analysis.title,
                            done = done,
                            total = count,
                            detail = detail,
                        ),
                    )
                }
                val count = playlist.tracks.size
                val summary = "Imported “${playlist.title}” ($count track${if (count == 1) "" else "s"})"
                val finalMessage = if (job.signedIn) {
                    val id = app.container.ytLibrary.createPlaylist(
                        name = playlist.title,
                        tracks = playlist.tracks,
                    ) { done, uploadTotal ->
                        updateProgress(
                            nm,
                            PlaylistImportProgress(
                                title = playlist.title,
                                done = done,
                                total = uploadTotal,
                                detail = "Saving $done of $uploadTotal to YouTube Music…",
                            ),
                        )
                    }
                    if (id != null) {
                        app.container.ytLibrary.refresh()
                        "$summary on YouTube Music"
                    } else {
                        app.container.library.savePlaylist(playlist.title, playlist.tracks, playlist.coverUrl)
                        "$summary on this device"
                    }
                } else {
                    app.container.library.savePlaylist(playlist.title, playlist.tracks, playlist.coverUrl)
                    summary
                }
                showCompleteNotification(nm, playlist.title, finalMessage)
                _events.tryEmit(finalMessage)
            } catch (t: Throwable) {
                val err = t.message?.takeIf { it.isNotBlank() } ?: "Couldn't import that playlist"
                showCompleteNotification(nm, job.analysis.title, err)
                _events.tryEmit(err)
            } finally {
                _progress.value = null
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                    stopForeground(STOP_FOREGROUND_REMOVE)
                } else {
                    @Suppress("DEPRECATION")
                    stopForeground(true)
                }
                stopSelfResult(startId)
            }
        }
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        runCatching {
            if (wakeLock?.isHeld == true) wakeLock?.release()
        }
        scope.cancel()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun updateProgress(nm: NotificationManager, state: PlaylistImportProgress) {
        _progress.value = state
        val now = System.currentTimeMillis()
        if (now - lastNotifyMs >= 250L || (state.total > 0 && state.done >= state.total)) {
            lastNotifyMs = now
            nm.notify(
                NOTIFICATION_ID,
                buildProgressNotification(state.title, state.done, state.total, state.detail),
            )
        }
    }

    private fun buildProgressNotification(
        title: String,
        done: Int,
        total: Int,
        detail: String,
    ): Notification {
        val openApp = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle("Importing $title")
            .setContentText(detail)
            .setStyle(NotificationCompat.BigTextStyle().bigText(detail))
            .setProgress(total.coerceAtLeast(0), done.coerceIn(0, total.coerceAtLeast(0)), total <= 0)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(openApp)
            .build()
    }

    private fun showCompleteNotification(
        nm: NotificationManager,
        title: String,
        message: String,
    ) {
        val openApp = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val notification = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title)
            .setContentText(message)
            .setStyle(NotificationCompat.BigTextStyle().bigText(message))
            .setAutoCancel(true)
            .setContentIntent(openApp)
            .build()
        nm.notify(COMPLETE_NOTIFICATION_ID, notification)
    }

    private data class ImportJob(
        val analysis: PlaylistAnalysis,
        val signedIn: Boolean,
    )

    companion object {
        private const val CHANNEL_ID = "meoify_imports"
        private const val NOTIFICATION_ID = 4201
        private const val COMPLETE_NOTIFICATION_ID = 4202

        @Volatile
        private var pendingJob: ImportJob? = null

        private val _progress = MutableStateFlow<PlaylistImportProgress?>(null)
        val progress: StateFlow<PlaylistImportProgress?> = _progress.asStateFlow()

        private val _events = MutableSharedFlow<String>(extraBufferCapacity = 8)
        val events: SharedFlow<String> = _events.asSharedFlow()

        fun start(context: Context, analysis: PlaylistAnalysis, signedIn: Boolean) {
            pendingJob = ImportJob(analysis, signedIn)
            _progress.value = PlaylistImportProgress(
                title = analysis.title,
                done = 0,
                total = analysis.trackCount,
                detail = "Starting import…",
            )
            val intent = Intent(context, PlaylistImportService::class.java)
            ContextCompat.startForegroundService(context, intent)
        }

        private fun createChannel(context: Context) {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            if (nm.getNotificationChannel(CHANNEL_ID) != null) return
            nm.createNotificationChannel(
                NotificationChannel(
                    CHANNEL_ID,
                    "Playlist imports",
                    NotificationManager.IMPORTANCE_LOW,
                ),
            )
        }
    }
}
