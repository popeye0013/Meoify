package com.meoify.music.ui.screens.stats

import com.meoify.music.data.model.ListeningEvent
import com.meoify.music.data.model.Track
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

/**
 * Turns Meoify's local play history into the numbers shown on the stats tab.
 *
 * Every value is derived from [ListeningEvent]s recorded by the player, so the
 * screen works fully offline. When no history exists yet (a fresh install), the
 * recent and liked songs are used instead and flagged as an estimate.
 */
object ListeningStatsEngine {

    private data class Play(
        val trackId: String,
        val title: String,
        val artist: String,
        val album: String?,
        val albumId: String?,
        val durationMs: Long,
        val artworkUrl: String?,
        val playedAtMillis: Long,
        val listenedMs: Long,
    ) {
        val key: String
            get() = trackId.ifBlank { "$title|$artist".lowercase(Locale.US) }

        val artistKey: String
            get() = artist.trim().lowercase(Locale.US).ifBlank { "unknown" }

        fun toTrack(): Track? = trackId.takeIf { it.isNotBlank() }?.let { id ->
            Track(
                id = id,
                title = title,
                artist = artist,
                album = album,
                albumId = albumId,
                durationMs = durationMs,
                thumbnailUrl = artworkUrl,
            )
        }
    }

    private data class TrackAggregate(
        val key: String,
        val title: String,
        val artist: String,
        val album: String?,
        val artworkUrl: String?,
        val plays: Int,
        val totalMs: Long,
        val track: Track?,
    )

    private data class WeekSummary(
        val bars: List<StatsDayBar>,
        val totalLabel: String,
        val dailyAvgLabel: String,
        val activeDays: Int,
        val peakDayLabel: String?,
    )

    fun compute(
        events: List<ListeningEvent>,
        recentFallback: List<Track> = emptyList(),
        likedFallback: List<Track> = emptyList(),
        range: StatsRange,
        sort: StatsSort = StatsSort.TIME,
        nowMs: Long = System.currentTimeMillis(),
    ): ListeningStatsUiState {
        val history = events.mapNotNull { it.toPlay() }.sortedBy { it.playedAtMillis }
        val usingFallback = history.isEmpty()
        val pool = if (usingFallback) fallbackPlays(recentFallback, likedFallback, nowMs) else history

        val cutoff = cutoffMillis(range, nowMs)
        val plays = if (cutoff <= 0L) pool else pool.filter { it.playedAtMillis >= cutoff }

        val totalMs = plays.sumOf { it.listenedMs }
        val aggregates = plays.groupBy { it.key }.map { (key, group) ->
            val latest = group.last()
            TrackAggregate(
                key = key,
                title = latest.title,
                artist = latest.artist,
                album = latest.album,
                artworkUrl = group.lastOrNull { !it.artworkUrl.isNullOrBlank() }?.artworkUrl,
                plays = group.size,
                totalMs = group.sumOf { it.listenedMs },
                track = latest.toTrack(),
            )
        }.let { list ->
            when (sort) {
                StatsSort.TIME -> list.sortedWith(
                    compareByDescending<TrackAggregate> { it.totalMs }.thenByDescending { it.plays },
                )
                StatsSort.PLAYS -> list.sortedWith(
                    compareByDescending<TrackAggregate> { it.plays }.thenByDescending { it.totalMs },
                )
            }
        }

        val week = weekSummary(pool, nowMs)
        val avgMs = if (plays.isNotEmpty()) totalMs / plays.size else 0L
        val (timeSlots, peakTimeBadge) = timeOfDayBreakdown(plays)
        val recentPlays = plays
            .sortedByDescending { it.playedAtMillis }
            .take(10)
            .map { play ->
                StatsRecentPlay(
                    id = "${play.key}_${play.playedAtMillis}",
                    title = play.title.ifBlank { "Unknown title" },
                    artist = play.artist.trim().ifBlank { "Unknown artist" },
                    artworkUrl = play.artworkUrl,
                    listenedLabel = formatListening(play.listenedMs),
                    playedAtMs = play.playedAtMillis,
                    track = play.toTrack(),
                )
            }

        return ListeningStatsUiState(
            totalLabel = formatListening(totalMs),
            totalPlays = plays.size,
            uniqueArtists = plays.map { it.artistKey }.distinct().size,
            uniqueTracks = plays.map { it.key }.distinct().size,
            avgPerPlayLabel = formatListening(avgMs),
            weekTotalLabel = week.totalLabel,
            dailyAvgWeekLabel = week.dailyAvgLabel,
            activeDaysLast7 = week.activeDays,
            peakDayLabel = week.peakDayLabel,
            peakTimeBadge = peakTimeBadge,
            timeSlots = timeSlots,
            topArtists = topArtists(aggregates, sort),
            topTracks = topTracks(aggregates, sort),
            topAlbums = topAlbums(aggregates, sort),
            weekBars = week.bars,
            recentPlays = recentPlays,
            usingRecentFallback = usingFallback && plays.isNotEmpty(),
        )
    }

    private fun ListeningEvent.toPlay(): Play? {
        if (title.isBlank()) return null
        val duration = durationMs.coerceAtLeast(0L)
        val listened = (if (listenedMs > 0L) listenedMs else duration)
            .let { if (duration > 0L) it.coerceAtMost(duration) else it }
        if (listened <= 0L) return null
        return Play(
            trackId = trackId,
            title = title,
            artist = artist,
            album = album,
            albumId = albumId,
            durationMs = duration,
            artworkUrl = thumbnailUrl,
            playedAtMillis = timestampMs.takeIf { it > 0L } ?: System.currentTimeMillis(),
            listenedMs = listened,
        )
    }

    private fun fallbackPlays(
        recent: List<Track>,
        liked: List<Track>,
        nowMs: Long,
    ): List<Play> {
        val day = 24 * 60 * 60 * 1000L
        return (recent + liked)
            .distinctBy { it.id }
            .take(40)
            .mapIndexedNotNull { index, track ->
                val listened = track.durationMs.takeIf { it > 0L } ?: DEFAULT_TRACK_MS
                Play(
                    trackId = track.id,
                    title = track.title,
                    artist = track.artist,
                    album = track.album,
                    albumId = track.albumId,
                    durationMs = track.durationMs,
                    artworkUrl = track.thumbnailUrl,
                    // Spread the songs over the last week so the activity chart
                    // has a sensible shape instead of one giant bar today.
                    playedAtMillis = nowMs - index * day / 4,
                    listenedMs = listened,
                )
            }
    }

    private fun topArtists(aggregates: List<TrackAggregate>, sort: StatsSort): List<StatsArtist> {
        val ranked = aggregates
            .groupBy { it.artist.trim().lowercase(Locale.US).ifBlank { "unknown" } }
            .map { (_, group) ->
                val totalMs = group.sumOf { it.totalMs }
                totalMs to StatsArtist(
                    name = group.first().artist.trim().ifBlank { "Unknown artist" },
                    plays = group.sumOf { it.plays },
                    listenedLabel = formatListening(totalMs),
                    artworkUrl = group.firstNotNullOfOrNull { it.artworkUrl },
                )
            }
            .sortedWith(
                when (sort) {
                    StatsSort.TIME -> compareByDescending<Pair<Long, StatsArtist>> { it.first }
                        .thenByDescending { it.second.plays }
                        .thenByDescending { it.second.name }
                    StatsSort.PLAYS -> compareByDescending<Pair<Long, StatsArtist>> { it.second.plays }
                        .thenByDescending { it.first }
                        .thenByDescending { it.second.name }
                },
            )
            .take(5)
        val topMetric = when (sort) {
            StatsSort.TIME -> ranked.firstOrNull()?.first?.coerceAtLeast(1L)?.toFloat() ?: 1f
            StatsSort.PLAYS -> ranked.firstOrNull()?.second?.plays?.coerceAtLeast(1)?.toFloat() ?: 1f
        }
        return ranked.map { (totalMs, artist) ->
            val value = if (sort == StatsSort.TIME) totalMs.toFloat() else artist.plays.toFloat()
            artist.copy(share = (value / topMetric).coerceIn(0f, 1f))
        }
    }

    private fun topTracks(aggregates: List<TrackAggregate>, sort: StatsSort): List<StatsTrack> {
        val topMetric = when (sort) {
            StatsSort.TIME -> aggregates.firstOrNull()?.totalMs?.coerceAtLeast(1L)?.toFloat() ?: 1f
            StatsSort.PLAYS -> aggregates.firstOrNull()?.plays?.coerceAtLeast(1)?.toFloat() ?: 1f
        }
        return aggregates.take(8).map { aggregate ->
            val value = if (sort == StatsSort.TIME) aggregate.totalMs.toFloat() else aggregate.plays.toFloat()
            StatsTrack(
                id = aggregate.key,
                title = aggregate.title.ifBlank { "Unknown title" },
                artist = aggregate.artist.trim().ifBlank { "Unknown artist" },
                plays = aggregate.plays,
                listenedLabel = formatListening(aggregate.totalMs),
                artworkUrl = aggregate.artworkUrl,
                share = (value / topMetric).coerceIn(0f, 1f),
                track = aggregate.track,
            )
        }
    }

    private fun topAlbums(aggregates: List<TrackAggregate>, sort: StatsSort): List<StatsAlbum> {
        return aggregates
            .mapNotNull { aggregate ->
                val album = aggregate.album?.trim()?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
                aggregate to album
            }
            .groupBy { (_, album) -> album.lowercase(Locale.US) }
            .map { (_, group) ->
                val album = group.first().second
                val totalMs = group.sumOf { (aggregate, _) -> aggregate.totalMs }
                totalMs to StatsAlbum(
                    name = album,
                    artist = group.first().first.artist.trim().ifBlank { "Unknown artist" },
                    plays = group.sumOf { (aggregate, _) -> aggregate.plays },
                    artworkUrl = group.firstNotNullOfOrNull { (aggregate, _) -> aggregate.artworkUrl },
                )
            }
            .sortedWith(
                when (sort) {
                    StatsSort.TIME -> compareByDescending<Pair<Long, StatsAlbum>> { it.first }
                        .thenByDescending { it.second.plays }
                        .thenByDescending { it.second.name }
                    StatsSort.PLAYS -> compareByDescending<Pair<Long, StatsAlbum>> { it.second.plays }
                        .thenByDescending { it.first }
                        .thenByDescending { it.second.name }
                },
            )
            .map { it.second }
            .take(6)
    }

    private fun weekSummary(plays: List<Play>, nowMs: Long): WeekSummary {
        val start = Calendar.getInstance().apply {
            timeInMillis = nowMs
            add(Calendar.DAY_OF_YEAR, -6)
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val dayStarts = LongArray(7)
        val bucketCursor = start.clone() as Calendar
        for (i in 0..6) {
            dayStarts[i] = bucketCursor.timeInMillis
            bucketCursor.add(Calendar.DAY_OF_YEAR, 1)
        }
        val endMs = bucketCursor.timeInMillis

        val totals = LongArray(7)
        plays.forEach { play ->
            if (play.playedAtMillis < dayStarts[0] || play.playedAtMillis >= endMs) return@forEach
            val index = (6 downTo 0).firstOrNull { play.playedAtMillis >= dayStarts[it] } ?: return@forEach
            totals[index] += play.listenedMs
        }

        val maxRaw = totals.maxOrNull() ?: 0L
        val max = maxRaw.coerceAtLeast(1L)
        val dayFormat = SimpleDateFormat("EEE", Locale.getDefault())
        val cursor = start.clone() as Calendar
        val labels = Array(7) {
            val label = dayFormat.format(cursor.time)
            cursor.add(Calendar.DAY_OF_YEAR, 1)
            label
        }
        val peakIndex = if (maxRaw > 0L) totals.indices.maxByOrNull { totals[it] } else null
        val bars = (0..6).map { index ->
            val value = totals[index]
            StatsDayBar(
                label = labels[index],
                fraction = if (value <= 0L) 0f else {
                    (value.toFloat() / max).coerceIn(0.08f, 1f)
                },
                valueLabel = if (value <= 0L) "—" else formatListening(value),
                isToday = index == 6,
                isPeak = peakIndex == index && value > 0L,
            )
        }
        val peakLabel = peakIndex?.let { "${labels[it]} · ${formatListening(totals[it])}" }
        val weekTotalMs = totals.sum()
        val activeDays = totals.count { it > 0L }
        return WeekSummary(
            bars = bars,
            totalLabel = formatListening(weekTotalMs),
            dailyAvgLabel = formatListening(weekTotalMs / 7L),
            activeDays = activeDays,
            peakDayLabel = peakLabel,
        )
    }

    private fun timeOfDayBreakdown(plays: List<Play>): Pair<List<StatsTimeSlot>, String?> {
        if (plays.isEmpty()) return emptyList<StatsTimeSlot>() to null
        val counts = IntArray(4)
        val durations = LongArray(4)
        val cal = Calendar.getInstance()
        plays.forEach { play ->
            cal.timeInMillis = play.playedAtMillis
            val hour = cal.get(Calendar.HOUR_OF_DAY)
            val bucket = when (hour) {
                in 5..11 -> 0
                in 12..16 -> 1
                in 17..20 -> 2
                else -> 3
            }
            counts[bucket]++
            durations[bucket] += play.listenedMs
        }
        val names = arrayOf("Morning", "Afternoon", "Evening", "Night")
        val badges = arrayOf("Morning listener", "Afternoon vibe", "Evening groove", "Night owl")
        val maxCount = counts.maxOrNull()?.coerceAtLeast(1) ?: 1
        val slots = (0..3).map { i ->
            StatsTimeSlot(
                label = names[i],
                plays = counts[i],
                fraction = if (counts[i] <= 0) 0f else (counts[i].toFloat() / maxCount).coerceIn(0.08f, 1f),
                listenedLabel = formatListening(durations[i]),
            )
        }
        val peakBucket = counts.indices.maxByOrNull { counts[it] }
        val badge = peakBucket?.takeIf { counts[it] > 0 }?.let { badges[it] }
        return slots to badge
    }

    private fun cutoffMillis(range: StatsRange, nowMs: Long): Long {
        if (range == StatsRange.ALL) return 0L
        val cal = Calendar.getInstance().apply {
            timeInMillis = nowMs
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        when (range) {
            StatsRange.WEEK -> cal.add(Calendar.DAY_OF_YEAR, -6)
            StatsRange.MONTH -> cal.add(Calendar.DAY_OF_YEAR, -29)
            StatsRange.YEAR -> cal.add(Calendar.MONTH, -11)
            StatsRange.ALL -> Unit
        }
        return cal.timeInMillis
    }

    private const val DEFAULT_TRACK_MS = 180_000L

    /** "2d 4h", "2h 14m", "47m", "<1m" or "0m". */
    fun formatListening(ms: Long): String {
        if (ms <= 0L) return "0m"
        val minutes = ms / 60_000L
        if (minutes <= 0L) return "<1m"
        val hours = minutes / 60L
        val days = hours / 24L
        val remHours = hours % 24L
        val rest = minutes % 60L
        return when {
            days > 0L && remHours > 0L -> "${days}d ${remHours}h"
            days > 0L -> "${days}d"
            hours > 0L && rest > 0L -> "${hours}h ${rest}m"
            hours > 0L -> "${hours}h"
            else -> "${rest}m"
        }
    }
}
