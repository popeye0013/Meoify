package com.meoify.music.playback

import com.meoify.music.data.model.ListeningEvent
import com.meoify.music.data.model.Track
import java.util.UUID

/**
 * Tracks a single track's verified listening time across play/pause, buffering,
 * intra-track seeks, live periodic checkpoints, repeats, and track completion.
 *
 * Kept free of Android/Media3 types so the state machine can be unit-tested
 * directly. Each playback session gets a unique [sessionId] so live updates
 * and pause/resume cycles update one [ListeningEvent] in place instead of
 * double-counting plays or losing time after the first pause.
 */
internal class ListeningSessionTracker(
    private val minListenMs: Long = DEFAULT_MIN_LISTEN_MS,
    private val checkpointIntervalMs: Long = DEFAULT_CHECKPOINT_INTERVAL_MS,
    private val onRecord: (ListeningEvent) -> Unit,
) {
    private var track: Track? = null
    private var sessionId: String? = null
    private var startedAtMs: Long = 0L
    private var accumulatedMs: Long = 0L
    private var segmentStartMs: Long = 0L
    private var segmentActive: Boolean = false
    private var persisted: Boolean = false
    private var completed: Boolean = false
    private var lastCheckpointElapsedMs: Long = 0L
    private var knownDurationMs: Long = 0L

    val currentTrackId: String? get() = track?.id

    /** Starts a fresh listening session for [track] at [positionMs]. */
    fun start(
        track: Track,
        positionMs: Long,
        isPlaying: Boolean,
        nowMs: Long,
        elapsedMs: Long,
        knownDurationMs: Long = 0L,
    ) {
        this.track = track
        this.sessionId = UUID.randomUUID().toString()
        this.startedAtMs = nowMs
        this.accumulatedMs = 0L
        this.segmentStartMs = positionMs.coerceAtLeast(0L)
        this.segmentActive = isPlaying
        this.persisted = false
        this.completed = false
        this.lastCheckpointElapsedMs = elapsedMs
        this.knownDurationMs = track.durationMs.takeIf { it > 0L } ?: knownDurationMs.coerceAtLeast(0L)
    }

    fun onPlayingChanged(
        isPlaying: Boolean,
        positionMs: Long,
        elapsedMs: Long,
        knownDurationMs: Long = 0L,
    ) {
        if (track == null || completed) return
        updateKnownDuration(knownDurationMs)
        if (isPlaying) {
            if (!segmentActive) {
                segmentStartMs = positionMs.coerceAtLeast(0L)
                segmentActive = true
            }
        } else {
            finishSegment(positionMs)
            flushIfQualified(completed = false, elapsedMs = elapsedMs)
        }
    }

    /** Handles an intra-track seek without counting the skipped stretch. */
    fun onSeek(oldPositionMs: Long, newPositionMs: Long) {
        if (track == null || completed) return
        if (segmentActive) {
            accumulatedMs += (oldPositionMs - segmentStartMs).coerceAtLeast(0L)
        }
        segmentStartMs = newPositionMs.coerceAtLeast(0L)
    }

    /**
     * Closes the active playing segment right before a media-item discontinuity
     * so a subsequent transition callback will not double-count the same span.
     */
    fun onItemLeaving(positionMs: Long) {
        if (track == null || completed) return
        finishSegment(positionMs)
    }

    /**
     * Advances live tracking while audio is playing and persists periodic
     * checkpoints once [minListenMs] has been reached.
     */
    fun onProgressTick(
        positionMs: Long,
        isPlaying: Boolean,
        elapsedMs: Long,
        knownDurationMs: Long = 0L,
    ) {
        if (track == null || completed) return
        updateKnownDuration(knownDurationMs)
        if (!isPlaying) {
            if (segmentActive) {
                finishSegment(positionMs)
                flushIfQualified(completed = false, elapsedMs = elapsedMs)
            }
            return
        }
        val pos = positionMs.coerceAtLeast(0L)
        if (!segmentActive) {
            segmentStartMs = pos
            segmentActive = true
            return
        }
        if (pos <= segmentStartMs) return

        val liveTotal = accumulatedMs + (pos - segmentStartMs)
        if (liveTotal < minListenMs) return
        if (!persisted || elapsedMs - lastCheckpointElapsedMs >= checkpointIntervalMs) {
            accumulatedMs = liveTotal
            segmentStartMs = pos
            flushIfQualified(completed = false, elapsedMs = elapsedMs)
        }
    }

    /** Persists the active session's current progress without closing it. */
    fun flushProgress(
        positionMs: Long,
        elapsedMs: Long,
        knownDurationMs: Long = 0L,
    ) {
        if (track == null || completed) return
        updateKnownDuration(knownDurationMs)
        if (segmentActive) {
            val pos = positionMs.coerceAtLeast(0L)
            if (pos > segmentStartMs) {
                accumulatedMs += pos - segmentStartMs
                segmentStartMs = pos
            }
        }
        flushIfQualified(completed = false, elapsedMs = elapsedMs)
    }

    /** Finalizes the current session and records it if it qualifies. */
    fun finishAndRecord(
        positionMs: Long?,
        completed: Boolean,
        elapsedMs: Long,
        knownDurationMs: Long = 0L,
    ) {
        if (track == null || this.completed) return
        updateKnownDuration(knownDurationMs)
        if (positionMs != null) {
            finishSegment(positionMs)
        }
        flushIfQualified(completed = completed, elapsedMs = elapsedMs)
        if (completed) {
            this.completed = true
            this.segmentActive = false
        }
    }

    fun reset() {
        track = null
        sessionId = null
        startedAtMs = 0L
        accumulatedMs = 0L
        segmentStartMs = 0L
        segmentActive = false
        persisted = false
        completed = false
        lastCheckpointElapsedMs = 0L
        knownDurationMs = 0L
    }

    private fun updateKnownDuration(durationMs: Long) {
        if (knownDurationMs <= 0L && durationMs > 0L) {
            knownDurationMs = durationMs
        }
    }

    private fun finishSegment(positionMs: Long) {
        if (!segmentActive) return
        val pos = positionMs.coerceAtLeast(0L)
        accumulatedMs += (pos - segmentStartMs).coerceAtLeast(0L)
        segmentStartMs = pos
        segmentActive = false
    }

    private fun flushIfQualified(completed: Boolean, elapsedMs: Long) {
        val t = track ?: return
        val id = sessionId ?: return
        val duration = knownDurationMs.coerceAtLeast(0L)
        var listened = accumulatedMs
        if (completed && duration > 0L) {
            listened = maxOf(listened, duration)
        }
        if (listened <= 0L) return
        if (!completed && listened < minListenMs) return
        if (duration > 0L) listened = listened.coerceAtMost(duration)

        persisted = true
        lastCheckpointElapsedMs = elapsedMs
        onRecord(
            ListeningEvent(
                trackId = t.id,
                title = t.title,
                artist = t.artist,
                album = t.album,
                albumId = t.albumId,
                thumbnailUrl = t.thumbnailUrl,
                durationMs = duration,
                listenedMs = listened,
                timestampMs = startedAtMs,
                sessionId = id,
            ),
        )
    }

    companion object {
        const val DEFAULT_MIN_LISTEN_MS = 20_000L
        const val DEFAULT_CHECKPOINT_INTERVAL_MS = 10_000L
    }
}
