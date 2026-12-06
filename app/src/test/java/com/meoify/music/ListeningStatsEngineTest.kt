package com.meoify.music

import com.meoify.music.data.model.ListeningEvent
import com.meoify.music.data.model.Track
import com.meoify.music.ui.screens.stats.ListeningStatsEngine
import com.meoify.music.ui.screens.stats.StatsRange
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar
import java.util.concurrent.TimeUnit

class ListeningStatsEngineTest {

    private val now = System.currentTimeMillis()

    @Test
    fun ranksTopArtistsAndTracks() {
        val events = listOf(
            listening("1", "Blinding Lights", "The Weeknd", 200_000, now),
            listening("1", "Blinding Lights", "The Weeknd", 200_000, now - 1_000),
            listening("2", "Save Your Tears", "The Weeknd", 210_000, now - 2_000),
            listening("3", "Levitating", "Dua Lipa", 180_000, now - 3_000),
        )

        val stats = ListeningStatsEngine.compute(events = events, range = StatsRange.ALL)

        assertEquals(4, stats.totalPlays)
        assertEquals(3, stats.uniqueTracks)
        assertEquals(2, stats.uniqueArtists)
        assertEquals("The Weeknd", stats.topArtists.first().name)
        assertEquals(3, stats.topArtists.first().plays)
        assertEquals("Blinding Lights", stats.topTracks.first().title)
        assertEquals(2, stats.topTracks.first().plays)
        assertFalse(stats.usingRecentFallback)
    }

    @Test
    fun rangeFilterDropsOlderPlays() {
        val old = now - TimeUnit.DAYS.toMillis(90)
        val events = listOf(
            listening("1", "New Song", "Artist", 200_000, now),
            listening("2", "Old Song", "Artist", 200_000, old),
        )

        val month = ListeningStatsEngine.compute(events = events, range = StatsRange.MONTH)
        assertEquals(1, month.totalPlays)
        assertEquals("New Song", month.topTracks.first().title)

        val all = ListeningStatsEngine.compute(events = events, range = StatsRange.ALL)
        assertEquals(2, all.totalPlays)
    }

    @Test
    fun fallbackUsesRecentAndLikedSongs() {
        val recent = listOf(Track(id = "101", title = "Song A", artist = "Artist X", durationMs = 180_000))
        val liked = listOf(Track(id = "102", title = "Song B", artist = "Artist Y", durationMs = 200_000))

        val stats = ListeningStatsEngine.compute(
            events = emptyList(),
            recentFallback = recent,
            likedFallback = liked,
            range = StatsRange.MONTH,
        )

        assertEquals(2, stats.totalPlays)
        assertTrue(stats.usingRecentFallback)
        assertTrue(stats.topTracks.isNotEmpty())
        assertTrue(stats.weekBars.any { it.fraction > 0f })
    }

    @Test
    fun weekBarsCoverTheLastSevenDays() {
        val events = listOf(
            listening("1", "Today Song", "Artist", 120_000, now),
            listening("2", "Long Ago", "Artist", 120_000, now - TimeUnit.DAYS.toMillis(20)),
        )

        val stats = ListeningStatsEngine.compute(events = events, range = StatsRange.ALL)

        assertEquals(7, stats.weekBars.size)
        assertTrue(stats.weekBars.last().isToday)
        assertTrue(stats.weekBars.last().fraction > 0f)
    }

    @Test
    fun partialListensCountTheirRealTime() {
        val events = listOf(
            listening("1", "Short Play", "Artist", 300_000, now, listenedMs = 45_000),
        )

        val stats = ListeningStatsEngine.compute(events = events, range = StatsRange.ALL)

        assertEquals("<1m", stats.totalLabel)
    }

    @Test
    fun formatListeningShowsDaysAfter24Hours() {
        assertEquals("23h 30m", ListeningStatsEngine.formatListening(TimeUnit.HOURS.toMillis(23) + TimeUnit.MINUTES.toMillis(30)))
        assertEquals("1d", ListeningStatsEngine.formatListening(TimeUnit.HOURS.toMillis(24)))
        assertEquals("2d 4h", ListeningStatsEngine.formatListening(TimeUnit.HOURS.toMillis(52)))
    }

    private fun todayAtNoon(): Long = Calendar.getInstance().apply {
        timeInMillis = now
        set(Calendar.HOUR_OF_DAY, 12)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }.timeInMillis

    private fun listening(
        id: String,
        title: String,
        artist: String,
        durationMs: Long,
        timestampMs: Long,
        listenedMs: Long = durationMs,
    ) = ListeningEvent(
        trackId = id,
        title = title,
        artist = artist,
        durationMs = durationMs,
        listenedMs = listenedMs,
        timestampMs = timestampMs,
    )
}
