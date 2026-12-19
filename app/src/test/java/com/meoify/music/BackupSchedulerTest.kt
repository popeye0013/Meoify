package com.meoify.music

import com.meoify.music.data.backup.BackupScheduler
import com.meoify.music.data.model.BackupFrequency
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar

class BackupSchedulerTest {

    @Test
    fun neverFrequencyIsNeverDue() {
        assertFalse(BackupScheduler.isBackupDue(BackupFrequency.NEVER, 0L, System.currentTimeMillis()))
    }

    @Test
    fun firstBackupIsDueForActiveFrequencies() {
        val now = System.currentTimeMillis()
        assertTrue(BackupScheduler.isBackupDue(BackupFrequency.DAILY, 0L, now))
        assertTrue(BackupScheduler.isBackupDue(BackupFrequency.WEEKLY, 0L, now))
        assertTrue(BackupScheduler.isBackupDue(BackupFrequency.MONTHLY, 0L, now))
    }

    @Test
    fun dailyRunsOncePerCalendarDay() {
        val morning = Calendar.getInstance().apply {
            set(2026, Calendar.DECEMBER, 19, 8, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
        val eveningSameDay = Calendar.getInstance().apply {
            set(2026, Calendar.DECEMBER, 19, 22, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
        val nextDay = Calendar.getInstance().apply {
            set(2026, Calendar.DECEMBER, 20, 7, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

        assertFalse(BackupScheduler.isBackupDue(BackupFrequency.DAILY, morning, eveningSameDay))
        assertTrue(BackupScheduler.isBackupDue(BackupFrequency.DAILY, morning, nextDay))
    }

    @Test
    fun weeklyRunsOncePerCalendarWeek() {
        val monday = Calendar.getInstance().apply {
            set(2026, Calendar.DECEMBER, 14, 10, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
        val wednesdaySameWeek = Calendar.getInstance().apply {
            set(2026, Calendar.DECEMBER, 16, 10, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
        val nextMonday = Calendar.getInstance().apply {
            set(2026, Calendar.DECEMBER, 21, 9, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

        assertFalse(BackupScheduler.isBackupDue(BackupFrequency.WEEKLY, monday, wednesdaySameWeek))
        assertTrue(BackupScheduler.isBackupDue(BackupFrequency.WEEKLY, monday, nextMonday))
    }

    @Test
    fun monthlyRunsOncePerCalendarMonth() {
        val dec1 = Calendar.getInstance().apply {
            set(2026, Calendar.DECEMBER, 1, 10, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
        val dec20 = Calendar.getInstance().apply {
            set(2026, Calendar.DECEMBER, 20, 10, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
        val jan1 = Calendar.getInstance().apply {
            set(2027, Calendar.JANUARY, 1, 10, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

        assertFalse(BackupScheduler.isBackupDue(BackupFrequency.MONTHLY, dec1, dec20))
        assertTrue(BackupScheduler.isBackupDue(BackupFrequency.MONTHLY, dec1, jan1))
    }
}
