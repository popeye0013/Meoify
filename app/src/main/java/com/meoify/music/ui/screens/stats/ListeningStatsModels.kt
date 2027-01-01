package com.meoify.music.ui.screens.stats

import androidx.compose.runtime.Immutable
import com.meoify.music.data.model.Track

/** Time windows offered at the top of the stats screen. */
enum class StatsRange(val label: String) {
    DAY("1 day"),
    WEEK("7 days"),
    MONTH("30 days"),
    YEAR("12 months"),
    ALL("All time"),
}

enum class StatsSort(val label: String) {
    TIME("Time listened"),
    PLAYS("Play count"),
}

enum class StatsHeroMetric(val label: String) {
    TIME("Time listened"),
    SCROBBLES("Scrobbles"),
}

@Immutable
data class StatsArtist(
    val name: String,
    val plays: Int,
    val listenedLabel: String,
    val artworkUrl: String?,
    val share: Float = 0f,
)

@Immutable
data class StatsTrack(
    val id: String,
    val title: String,
    val artist: String,
    val plays: Int,
    val listenedLabel: String,
    val artworkUrl: String?,
    val share: Float = 0f,
    val track: Track? = null,
)

@Immutable
data class StatsAlbum(
    val name: String,
    val artist: String,
    val plays: Int,
    val artworkUrl: String?,
)

@Immutable
data class StatsDayBar(
    val label: String,
    val fraction: Float,
    val valueLabel: String,
    val isToday: Boolean = false,
    val isPeak: Boolean = false,
)

@Immutable
data class StatsTimeSlot(
    val label: String,
    val plays: Int,
    val fraction: Float,
    val listenedLabel: String,
)

@Immutable
data class StatsRecentPlay(
    val id: String,
    val title: String,
    val artist: String,
    val artworkUrl: String?,
    val listenedLabel: String,
    val playedAtMs: Long,
    val track: Track? = null,
)

@Immutable
data class ListeningStatsUiState(
    val totalLabel: String = "0m",
    val totalPlays: Int = 0,
    val uniqueArtists: Int = 0,
    val uniqueTracks: Int = 0,
    val avgPerPlayLabel: String = "0m",
    val weekTotalLabel: String = "0m",
    val dailyAvgWeekLabel: String = "0m",
    val activeDaysLast7: Int = 0,
    val peakDayLabel: String? = null,
    val peakTimeBadge: String? = null,
    val timeSlots: List<StatsTimeSlot> = emptyList(),
    val topArtists: List<StatsArtist> = emptyList(),
    val topTracks: List<StatsTrack> = emptyList(),
    val topAlbums: List<StatsAlbum> = emptyList(),
    val weekBars: List<StatsDayBar> = emptyList(),
    val recentPlays: List<StatsRecentPlay> = emptyList(),
    /** True when there is no real history yet and recent/liked songs are shown. */
    val usingRecentFallback: Boolean = false,
) {
    val hasData: Boolean get() = totalPlays > 0
}
