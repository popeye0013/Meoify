package com.meoify.music.download

import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.net.wifi.WifiManager
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import com.meoify.music.MeoifyApplication
import com.meoify.music.data.model.DownloadState

/**
 * Keeps downloads alive in the background with a foreground notification.
 * The queue itself lives in DownloadManager so it survives service restarts.
 */
class DownloadService : Service() {

    private val manager get() = (application as MeoifyApplication).container.downloadManager
    private var wakeLock: PowerManager.WakeLock? = null
    private var wifiLock: WifiManager.WifiLock? = null

    override fun onCreate() {
        super.onCreate()
        DownloadNotifications.createChannels(this)
        val notification = foregroundNotification()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(
                DownloadNotifications.NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC,
            )
        } else {
            startForeground(DownloadNotifications.NOTIFICATION_ID, notification)
        }
        acquireLocks()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        DownloadNotifications.createChannels(this)
        acquireLocks()
        manager.startQueue { stopSelfResult(startId) }
        return START_STICKY
    }

    override fun onDestroy() {
        releaseLocks()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun acquireLocks() {
        runCatching {
            if (wakeLock == null) {
                val pm = getSystemService(Context.POWER_SERVICE) as? PowerManager
                wakeLock = pm?.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "Meoify:DownloadWakeLock")
                    ?.apply { setReferenceCounted(false) }
            }
            if (wakeLock?.isHeld == false) {
                wakeLock?.acquire(60 * 60 * 1000L)
            }
        }
        runCatching {
            if (wifiLock == null) {
                val wm = applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
                @Suppress("DEPRECATION")
                val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    WifiManager.WIFI_MODE_FULL_LOW_LATENCY
                } else {
                    WifiManager.WIFI_MODE_FULL_HIGH_PERF
                }
                wifiLock = wm?.createWifiLock(mode, "Meoify:DownloadWifiLock")
                    ?.apply { setReferenceCounted(false) }
            }
            if (wifiLock?.isHeld == false) {
                wifiLock?.acquire()
            }
        }
    }

    private fun releaseLocks() {
        runCatching {
            if (wakeLock?.isHeld == true) wakeLock?.release()
        }
        runCatching {
            if (wifiLock?.isHeld == true) wifiLock?.release()
        }
    }

    private fun foregroundNotification(): android.app.Notification {
        val title = manager.queue.value
            .firstOrNull {
                it.state == DownloadState.RUNNING || it.state == DownloadState.QUEUED
            }
            ?.track?.title
            ?: "Preparing downloads"
        return androidx.core.app.NotificationCompat.Builder(this, DownloadNotifications.CHANNEL_ID)
            .setSmallIcon(com.meoify.music.R.drawable.ic_notification)
            .setContentTitle(title)
            .setContentText("Preparing download")
            .setOngoing(true)
            .setProgress(0, 0, true)
            .build()
    }

    companion object {
        fun startIntent(context: Context): Intent =
            Intent(context, DownloadService::class.java)

        fun start(context: Context) {
            runCatching { context.startForegroundService(startIntent(context)) }
        }
    }
}
