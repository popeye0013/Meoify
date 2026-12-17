package com.meoify.music.data.backup

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.meoify.music.MainActivity
import com.meoify.music.R
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object BackupNotifications {

    private const val CHANNEL_ID = "auto_backups"
    private const val LOCAL_NOTIFICATION_ID = 5101
    private const val GIST_NOTIFICATION_ID = 5102
    private const val GIST_RESTORE_NOTIFICATION_ID = 5103

    fun createChannel(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        manager.createNotificationChannel(
            NotificationChannel(
                CHANNEL_ID,
                "Auto backups",
                NotificationManager.IMPORTANCE_DEFAULT,
            ).apply {
                description = "Notifications when scheduled or automatic backups finish"
            },
        )
    }

    fun showLocalBackupComplete(context: Context, playlistCount: Int, path: String) {
        createChannel(context)
        val countLabel = "$playlistCount playlist${if (playlistCount == 1) "" else "s"}"
        val timeLabel = SimpleDateFormat("MMM d, h:mm a", Locale.getDefault()).format(Date())
        val summary = "Saved $countLabel to $path"
        val details = "Saved $countLabel and your profile to $path at $timeLabel."
        post(context, LOCAL_NOTIFICATION_ID, "Auto backup complete", summary, details)
    }

    fun showGistBackupComplete(
        context: Context,
        totalEvents: Int,
        mergedFromRemote: Int,
        username: String?,
    ) {
        createChannel(context)
        val playsLabel = "$totalEvents play${if (totalEvents == 1) "" else "s"}"
        val userSuffix = username?.takeIf { it.isNotBlank() }?.let { " (@$it)" }.orEmpty()
        val timeLabel = SimpleDateFormat("MMM d, h:mm a", Locale.getDefault()).format(Date())
        val summary = "Backed up $playsLabel to GitHub Gist$userSuffix"
        val mergedPart = if (mergedFromRemote > 0) " Merged $mergedFromRemote new plays from remote." else ""
        val details = "Synced $playsLabel to meoify-stats.json$userSuffix at $timeLabel.$mergedPart"
        post(context, GIST_NOTIFICATION_ID, "Stats backup complete", summary, details)
    }

    fun showGistRestoreComplete(
        context: Context,
        totalEvents: Int,
        mergedFromRemote: Int,
        username: String?,
    ) {
        createChannel(context)
        val mergedLabel = "$mergedFromRemote play${if (mergedFromRemote == 1) "" else "s"}"
        val totalLabel = "$totalEvents total"
        val userSuffix = username?.takeIf { it.isNotBlank() }?.let { " (@$it)" }.orEmpty()
        val timeLabel = SimpleDateFormat("MMM d, h:mm a", Locale.getDefault()).format(Date())
        val summary = "Merged $mergedLabel from GitHub Gist ($totalLabel)"
        val details = "Restored stats from meoify-stats.json$userSuffix at $timeLabel: $mergedLabel merged, $totalLabel on device."
        post(context, GIST_RESTORE_NOTIFICATION_ID, "Stats restore complete", summary, details)
    }

    private fun post(
        context: Context,
        notificationId: Int,
        title: String,
        summary: String,
        details: String,
    ) {
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        val pending = PendingIntent.getActivity(
            context,
            notificationId,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title)
            .setContentText(summary)
            .setStyle(NotificationCompat.BigTextStyle().bigText(details))
            .setContentIntent(pending)
            .setAutoCancel(true)
            .setOnlyAlertOnce(true)
            .build()
        runCatching { NotificationManagerCompat.from(context).notify(notificationId, notification) }
    }
}
