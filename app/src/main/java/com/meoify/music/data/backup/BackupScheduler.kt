package com.meoify.music.data.backup

import android.app.job.JobInfo
import android.app.job.JobParameters
import android.app.job.JobScheduler
import android.app.job.JobService
import android.content.ComponentName
import android.content.Context
import com.meoify.music.MeoifyApplication
import com.meoify.music.data.model.BackupFrequency
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.util.Calendar

object BackupScheduler {
    const val JOB_LOCAL = 9001
    const val JOB_GIST = 9002

    private val autoBackupMutex = Mutex()

    /**
     * Returns true when a backup of [frequency] is due given [lastBackupAt]
     * (in epoch millis) at [nowMs]. Returns false for [BackupFrequency.NEVER].
     */
    fun isBackupDue(
        frequency: BackupFrequency,
        lastBackupAt: Long,
        nowMs: Long = System.currentTimeMillis(),
    ): Boolean {
        if (frequency == BackupFrequency.NEVER) return false
        if (lastBackupAt <= 0L) return true
        if (nowMs <= lastBackupAt) return false

        val last = Calendar.getInstance().apply { timeInMillis = lastBackupAt }
        val now = Calendar.getInstance().apply { timeInMillis = nowMs }
        return when (frequency) {
            BackupFrequency.NEVER -> false
            BackupFrequency.DAILY ->
                last.get(Calendar.YEAR) != now.get(Calendar.YEAR) ||
                    last.get(Calendar.DAY_OF_YEAR) != now.get(Calendar.DAY_OF_YEAR)
            BackupFrequency.WEEKLY ->
                last.get(Calendar.YEAR) != now.get(Calendar.YEAR) ||
                    last.get(Calendar.WEEK_OF_YEAR) != now.get(Calendar.WEEK_OF_YEAR)
            BackupFrequency.MONTHLY ->
                last.get(Calendar.YEAR) != now.get(Calendar.YEAR) ||
                    last.get(Calendar.MONTH) != now.get(Calendar.MONTH)
        }
    }

    /**
     * Runs local and/or gist auto-backup immediately if the selected period
     * (daily, weekly, monthly) has not yet been backed up.
     */
    suspend fun runAutoBackupIfDue(app: MeoifyApplication) {
        autoBackupMutex.withLock {
            val current = app.container.settings.current()
            if (isBackupDue(current.localBackupFrequency, current.localLastBackupAt)) {
                runCatching { app.container.backupManager.exportToMeoifyFolderWithDetails() }
                    .onSuccess { res ->
                        BackupNotifications.showLocalBackupComplete(
                            app.applicationContext,
                            res.playlists,
                            res.path,
                        )
                    }
            }
            if (!current.gistBackupToken.isNullOrBlank() &&
                isBackupDue(current.gistBackupFrequency, current.gistLastBackupAt)
            ) {
                app.container.statsGistBackup.backupNow().onSuccess { sync ->
                    BackupNotifications.showGistBackupComplete(
                        app.applicationContext,
                        sync.totalEvents,
                        sync.mergedFromRemote,
                        sync.username,
                    )
                }
            }
        }
    }

    fun scheduleLocal(context: Context, frequency: BackupFrequency) {
        schedule(context, JOB_LOCAL, frequency, requireNetwork = false)
    }

    fun scheduleGist(context: Context, frequency: BackupFrequency) {
        schedule(context, JOB_GIST, frequency, requireNetwork = true)
    }

    private fun schedule(
        context: Context,
        jobId: Int,
        frequency: BackupFrequency,
        requireNetwork: Boolean,
    ) {
        val scheduler = context.getSystemService(Context.JOB_SCHEDULER_SERVICE) as? JobScheduler ?: return
        if (frequency == BackupFrequency.NEVER) {
            scheduler.cancel(jobId)
            return
        }
        val delayMs = nextNineAmDelayMs(frequency)
        val info = JobInfo.Builder(jobId, ComponentName(context, BackupJobService::class.java))
            .setMinimumLatency(delayMs)
            .setOverrideDeadline(delayMs + 30 * 60_000L)
            .setRequiredNetworkType(
                if (requireNetwork) JobInfo.NETWORK_TYPE_ANY else JobInfo.NETWORK_TYPE_NONE,
            )
            .build()
        scheduler.schedule(info)
    }

    private fun nextNineAmDelayMs(frequency: BackupFrequency): Long {
        val now = Calendar.getInstance()
        val target = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 9)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        when (frequency) {
            BackupFrequency.NEVER -> return 0L
            BackupFrequency.DAILY -> {
                if (target.timeInMillis <= now.timeInMillis) {
                    target.add(Calendar.DAY_OF_YEAR, 1)
                }
            }
            BackupFrequency.WEEKLY -> target.add(Calendar.WEEK_OF_YEAR, 1)
            BackupFrequency.MONTHLY -> target.add(Calendar.MONTH, 1)
        }
        return (target.timeInMillis - now.timeInMillis).coerceAtLeast(60_000L)
    }
}

class BackupJobService : JobService() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onStartJob(params: JobParameters): Boolean {
        val app = applicationContext as? MeoifyApplication ?: return false
        scope.launch {
            var retry = false
            val current = app.container.settings.current()
            when (params.jobId) {
                BackupScheduler.JOB_LOCAL -> {
                    if (current.localBackupFrequency != BackupFrequency.NEVER) {
                        if (BackupScheduler.isBackupDue(current.localBackupFrequency, current.localLastBackupAt)) {
                            runCatching { app.container.backupManager.exportToMeoifyFolderWithDetails() }
                                .onSuccess { res ->
                                    BackupNotifications.showLocalBackupComplete(
                                        applicationContext,
                                        res.playlists,
                                        res.path,
                                    )
                                }
                                .onFailure { retry = true }
                        }
                        BackupScheduler.scheduleLocal(applicationContext, current.localBackupFrequency)
                    }
                }
                BackupScheduler.JOB_GIST -> {
                    if (current.gistBackupFrequency != BackupFrequency.NEVER &&
                        !current.gistBackupToken.isNullOrBlank()
                    ) {
                        if (BackupScheduler.isBackupDue(current.gistBackupFrequency, current.gistLastBackupAt)) {
                            val res = app.container.statsGistBackup.backupNow()
                            res.onSuccess { sync ->
                                BackupNotifications.showGistBackupComplete(
                                    applicationContext,
                                    sync.totalEvents,
                                    sync.mergedFromRemote,
                                    sync.username,
                                )
                            }
                            if (res.isFailure) retry = true
                        }
                        BackupScheduler.scheduleGist(applicationContext, current.gistBackupFrequency)
                    }
                }
            }
            jobFinished(params, retry)
        }
        return true
    }

    override fun onStopJob(params: JobParameters): Boolean = true
}
