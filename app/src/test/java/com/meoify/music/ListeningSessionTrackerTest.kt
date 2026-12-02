package com.meoify.music

import com.meoify.music.data.model.ListeningEvent
import com.meoify.music.data.model.Track
import com.meoify.music.playback.ListeningSessionTracker
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ListeningSessionTrackerTest {

    private fun track(id: String = "t1", durationMs: Long = 200_000L) = Track(
        id = id,
        title = "Song $id",
        artist = "Artist",
        durationMs = durationMs,
    )

    @Test
    fun checkpointsLiveListeningAndUpdatesSameSessionAcrossPauseAndResume() {
        val recorded = mutableListOf<ListeningEvent>()
        val tracker = ListeningSessionTracker(
            minListenMs = 20_000L,
            checkpointIntervalMs = 10_000L,
            onRecord = { recorded += it },
        )

        tracker.start(track(), positionMs = 0L, isPlaying = true, nowMs = 1_000L, elapsedMs = 0L)

        // Before 20s threshold, nothing is persisted.
        tracker.onProgressTick(positionMs = 15_000L, isPlaying = true, elapsedMs = 15_000L)
        assertTrue(recorded.isEmpty())

        // Crossing 20s writes the initial event.
        tracker.onProgressTick(positionMs = 20_000L, isPlaying = true, elapsedMs = 20_000L)
        assertEquals(1, recorded.size)
        assertEquals(20_000L, recorded.last().listenedMs)
        val sessionId = recorded.last().sessionId

        // Pausing at 25s updates the same session.
        tracker.onPlayingChanged(isPlaying = false, positionMs = 25_000L, elapsedMs = 25_000L)
        assertEquals(2, recorded.size)
        assertEquals(sessionId, recorded.last().sessionId)
        assertEquals(25_000L, recorded.last().listenedMs)

        // Resuming and finishing at 200s updates the same session instead of dropping post-pause time.
        tracker.onPlayingChanged(isPlaying = true, positionMs = 25_000L, elapsedMs = 30_000L)
        tracker.finishAndRecord(positionMs = 200_000L, completed = true, elapsedMs = 205_000L)
        assertEquals(3, recorded.size)
        assertEquals(sessionId, recorded.last().sessionId)
        assertEquals(200_000L, recorded.last().listenedMs)
    }

    @Test
    fun itemLeavingBeforeTransitionDoesNotDoubleCountOnSkip() {
        val recorded = mutableListOf<ListeningEvent>()
        val tracker = ListeningSessionTracker(
            minListenMs = 20_000L,
            checkpointIntervalMs = 10_000L,
            onRecord = { recorded += it },
        )

        tracker.start(track(), positionMs = 0L, isPlaying = true, nowMs = 1_000L, elapsedMs = 0L)
        // Skip at 15s (< 20s): onPositionDiscontinuity closes segment, then onMediaItemTransition finishes.
        tracker.onItemLeaving(positionMs = 15_000L)
        tracker.finishAndRecord(positionMs = 15_000L, completed = false, elapsedMs = 15_000L)
        assertTrue(recorded.isEmpty())

        // Skip at 45s (>= 20s): must record 45s, never 90s.
        tracker.start(track("t2"), positionMs = 0L, isPlaying = true, nowMs = 2_000L, elapsedMs = 20_000L)
        tracker.onItemLeaving(positionMs = 45_000L)
        tracker.finishAndRecord(positionMs = 45_000L, completed = false, elapsedMs = 65_000L)
        assertEquals(1, recorded.size)
        assertEquals(45_000L, recorded.single().listenedMs)
    }

    @Test
    fun intraTrackSeekExcludesSkippedStretch() {
        val recorded = mutableListOf<ListeningEvent>()
        val tracker = ListeningSessionTracker(
            minListenMs = 20_000L,
            checkpointIntervalMs = 10_000L,
            onRecord = { recorded += it },
        )

        tracker.start(track(), positionMs = 0L, isPlaying = true, nowMs = 1_000L, elapsedMs = 0L)
        tracker.onSeek(oldPositionMs = 10_000L, newPositionMs = 120_000L)
        tracker.finishAndRecord(positionMs = 135_000L, completed = false, elapsedMs = 25_000L)

        assertEquals(1, recorded.size)
        assertEquals(25_000L, recorded.single().listenedMs)
    }

    @Test
    fun repeatingSameTrackCreatesSeparateSessions() {
        val recorded = mutableListOf<ListeningEvent>()
        val tracker = ListeningSessionTracker(
            minListenMs = 20_000L,
            checkpointIntervalMs = 10_000L,
            onRecord = { recorded += it },
        )

        tracker.start(track("t1", 120_000L), positionMs = 0L, isPlaying = true, nowMs = 1_000L, elapsedMs = 0L)
        tracker.onItemLeaving(positionMs = 120_000L)
        tracker.finishAndRecord(positionMs = 120_000L, completed = true, elapsedMs = 120_000L)

        tracker.start(track("t1", 120_000L), positionMs = 0L, isPlaying = true, nowMs = 121_000L, elapsedMs = 120_000L)
        tracker.onItemLeaving(positionMs = 120_000L)
        tracker.finishAndRecord(positionMs = 120_000L, completed = true, elapsedMs = 240_000L)

        assertEquals(2, recorded.size)
        assertNotEquals(recorded[0].sessionId, recorded[1].sessionId)
    }

    @Test
    fun pauseBeforeThresholdAccumulatesAcrossResume() {
        val recorded = mutableListOf<ListeningEvent>()
        val tracker = ListeningSessionTracker(
            minListenMs = 20_000L,
            checkpointIntervalMs = 10_000L,
            onRecord = { recorded += it },
        )

        tracker.start(track(), positionMs = 0L, isPlaying = true, nowMs = 1_000L, elapsedMs = 0L)
        tracker.onPlayingChanged(isPlaying = false, positionMs = 12_000L, elapsedMs = 12_000L)
        assertTrue(recorded.isEmpty())

        tracker.onPlayingChanged(isPlaying = true, positionMs = 12_000L, elapsedMs = 20_000L)
        tracker.onProgressTick(positionMs = 21_000L, isPlaying = true, elapsedMs = 29_000L)

        assertEquals(1, recorded.size)
        assertEquals(21_000L, recorded.single().listenedMs)
    }
}
