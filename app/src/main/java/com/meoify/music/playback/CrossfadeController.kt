package com.meoify.music.playback

import androidx.media3.common.C
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import com.meoify.music.data.model.AppSettings
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.coroutines.coroutineContext
import kotlin.math.roundToLong

/**
 * Adds a true overlap between two songs without giving up the single player
 * that MediaSession (and therefore the notification) is bound to.
 *
 * When the current song enters its last [durationMs] milliseconds, a short-lived
 * second ExoPlayer loads the next item and starts at volume zero. Both players
 * run together while their volumes are swapped. Once the fade is over, the
 * primary player seeks to the next item at the position the secondary reached;
 * the next stream is already cached, so that hand-off is practically seamless.
 *
 * Everything is cancelled as soon as the listener pauses, seeks or skips, so a
 * user action always wins over the automatic fade.
 */
@OptIn(UnstableApi::class)
internal class CrossfadeController(
    private val primary: ExoPlayer,
    private val createSecondary: () -> ExoPlayer,
    settings: StateFlow<AppSettings>,
    private val sleepTimerPlayback: StateFlow<SleepTimerPlaybackPolicy>,
    private val scope: CoroutineScope,
) {
    @Volatile
    private var durationMs = 0L

    @Volatile
    private var fading = false

    private var monitor: Job? = null
    private var fade: Job? = null
    private var secondary: ExoPlayer? = null
    private var settingsJob: Job? = null
    private var sleepTimerJob: Job? = null
    private var disposed = false

    private val boundaryArmed: Boolean get() = sleepTimerPlayback.value.timer.isBoundary

    /** Zero means no fade is running, so there is nothing to restore. */
    private var baseVolume = 0f

    init {
        settingsJob = scope.launch {
            settings.collect { state ->
                val requested = state.crossfadeSeconds.coerceIn(0, 12) * 1_000L
                if (requested == durationMs) return@collect
                durationMs = requested
                if (durationMs == 0L) cancel()
                startMonitor()
            }
        }
        sleepTimerJob = scope.launch {
            sleepTimerPlayback.collect { policy ->
                if (policy.timer.isBoundary) cancel()
                startMonitor()
            }
        }
    }

    private fun startMonitor() {
        monitor?.cancel()
        monitor = null
        // Cancelling a fade alone is insufficient: the monitor would start a
        // fresh overlap on its next tick. Read policy synchronously as well so
        // no overlap can slip in before the policy collector is dispatched.
        if (disposed || boundaryArmed || durationMs <= 0L) return
        monitor = scope.launch {
            while (isActive) {
                val overlap = durationMs
                if (
                    overlap > 0L &&
                    !boundaryArmed &&
                    !fading &&
                    primary.isPlaying &&
                    primary.repeatMode != Player.REPEAT_MODE_ONE &&
                    // Very short tracks must not overlap their whole length.
                    primary.duration > overlap + 1_000L &&
                    primary.hasNextMediaItem()
                ) {
                    val remaining = primary.duration - primary.currentPosition
                    if (remaining in 1_000L..overlap) {
                        fade = scope.launch { runCrossfade() }
                    }
                }
                delay(150L)
            }
        }
    }

    private suspend fun runCrossfade() {
        val overlap = durationMs
        if (overlap <= 0L || fading || disposed || boundaryArmed) return
        fading = true

        val fromIndex = primary.currentMediaItemIndex
        val toIndex = primary.nextMediaItemIndex
        val nextItem = if (toIndex != C.INDEX_UNSET) {
            runCatching { primary.getMediaItemAt(toIndex) }.getOrNull()
        } else {
            null
        }
        if (nextItem == null) {
            fading = false
            return
        }

        baseVolume = primary.volume
        var fadingPlayer: ExoPlayer? = null
        try {
            val incoming = createSecondary()
            fadingPlayer = incoming
            secondary = incoming
            incoming.volume = 0f
            incoming.setMediaItem(nextItem)
            incoming.playWhenReady = true
            incoming.prepare()

            if (!waitUntilReady(incoming)) {
                // A cold stream should not stall the queue: just play the next
                // item on the primary player when its natural transition comes.
                return
            }

            val steps = 40
            val stepDelay = (overlap.toFloat() / steps).roundToLong().coerceAtLeast(1L)
            repeat(steps + 1) { step ->
                if (!coroutineContext.isActive || boundaryArmed) return
                val progress = step.toFloat() / steps
                primary.volume = baseVolume * (1f - progress)
                incoming.volume = baseVolume * progress
                delay(stepDelay)
            }

            // The user may have skipped while the fade was warming up. Never
            // move the primary player if it is no longer on the outgoing song.
            if (!boundaryArmed && primary.currentMediaItemIndex == fromIndex) {
                val reached = incoming.currentPosition.coerceAtLeast(0L)
                // Clearing the flag first stops our own discontinuity listener
                // from treating the hand-off seek as a user seek.
                fading = false
                primary.volume = baseVolume
                primary.seekTo(toIndex, reached)
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            // Playback continues on the primary player; a failed crossfade is
            // only a missed nicety, never a reason to interrupt the song.
        } finally {
            fadingPlayer?.let { player ->
                try {
                    player.stop()
                    player.release()
                } catch (_: Exception) {
                    // The player may already have been released by teardown.
                }
            }
            secondary = null
            if (baseVolume > 0f) primary.volume = baseVolume
            fading = false
        }
    }

    private suspend fun waitUntilReady(player: ExoPlayer): Boolean {
        val deadline = System.currentTimeMillis() + READY_TIMEOUT_MS
        while (coroutineContext.isActive && System.currentTimeMillis() < deadline) {
            if (player.playerError != null) return false
            if (player.playbackState == Player.STATE_READY && player.isPlaying) return true
            delay(50L)
        }
        return false
    }

    /** Cancels any fade and leaves the primary player at its original volume. */
    fun cancel() {
        if (!fading && fade == null) return
        fade?.cancel()
        fade = null
        secondary?.let { player ->
            try {
                player.stop()
                player.release()
            } catch (_: Exception) {
                // Already gone.
            }
        }
        secondary = null
        if (baseVolume > 0f) primary.volume = baseVolume
        baseVolume = 0f
        fading = false
    }

    fun dispose() {
        disposed = true
        settingsJob?.cancel()
        sleepTimerJob?.cancel()
        monitor?.cancel()
        monitor = null
        cancel()
    }

    private companion object {
        const val READY_TIMEOUT_MS = 8_000L
    }
}
