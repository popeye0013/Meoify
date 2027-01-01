package com.meoify.music.playback

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

sealed interface SleepTimerOption {
    data object Off : SleepTimerOption
    data class AfterMinutes(val minutes: Int) : SleepTimerOption
    data object EndOfTrack : SleepTimerOption
    data object EndOfQueue : SleepTimerOption
}

data class SleepTimerState(
    val option: SleepTimerOption = SleepTimerOption.Off,
    val endsAtMs: Long? = null,
    val token: Long = 0L,
) {
    val isActive: Boolean get() = option != SleepTimerOption.Off
    val isBoundary: Boolean
        get() = option == SleepTimerOption.EndOfTrack || option == SleepTimerOption.EndOfQueue
    val blocksAutoplay: Boolean get() = option == SleepTimerOption.EndOfQueue

    fun effectiveRepeatMode(preferred: Int): Int = if (isBoundary) 0 else preferred

    fun remainingMinutes(nowMs: Long): Int? = endsAtMs?.let { end ->
        (((end - nowMs).coerceAtLeast(0L) + 59_999L) / 60_000L).toInt()
    }
}

internal const val SLEEP_TIMER_ITEM_TOKEN = "com.meoify.music.playback.ITEM_TOKEN"

data class SleepTimerPlaybackPolicy(
    val timer: SleepTimerState = SleepTimerState(),
    val preferredRepeatMode: Int = 0,
    val pendingQueueLoads: Int = 0,
    val targetItemToken: String? = null,
    // Controller-masked occurrence tokens in playlist order after its latest commit.
    val expectedQueueItemTokens: List<String> = emptyList(),
) {
    val effectiveRepeatMode: Int get() = timer.effectiveRepeatMode(preferredRepeatMode)
    val canFinishQueue: Boolean
        get() = timer.option == SleepTimerOption.EndOfQueue && pendingQueueLoads == 0

    // Preserve every occurrence and its position; absent tokens must not be
    // filtered out and accidentally acknowledge an incomplete queue snapshot.
    fun hasSettledQueue(actualItemTokens: List<String?>): Boolean =
        canFinishQueue && expectedQueueItemTokens.isNotEmpty() &&
            actualItemTokens.all { it != null } && actualItemTokens == expectedQueueItemTokens

    fun canArmEndOfTrack(currentItemToken: String?): Boolean =
        timer.option == SleepTimerOption.EndOfTrack && targetItemToken != null && targetItemToken == currentItemToken
}

/** Application-owned scheduling; UI and service callbacks carry the same timer token. */
internal class SleepTimerController(
    private val scope: CoroutineScope,
    private val nowMs: () -> Long = System::currentTimeMillis,
    private val onChanged: (SleepTimerState) -> Unit,
    private val onExpired: (Long) -> Unit,
) {
    var state = SleepTimerState()
        private set
    private var job: Job? = null

    fun select(option: SleepTimerOption) {
        job?.cancel()
        job = null
        val selected = if (option is SleepTimerOption.AfterMinutes && option.minutes <= 0) {
            SleepTimerOption.Off
        } else {
            option
        }
        val duration = (selected as? SleepTimerOption.AfterMinutes)?.minutes?.toLong()?.times(60_000L)
        state = SleepTimerState(selected, duration?.let { nowMs() + it }, state.token + 1)
        onChanged(state)
        if (duration != null) {
            val token = state.token
            job = scope.launch {
                delay(duration)
                if (state.token == token && state.isActive) onExpired(token)
            }
        }
    }

    fun isCurrent(token: Long): Boolean = state.isActive && state.token == token

    fun clear(token: Long = state.token): Boolean {
        if (!isCurrent(token)) return false
        select(SleepTimerOption.Off)
        return true
    }

    fun onTrackReplaced() {
        if (state.isBoundary) clear()
    }

    fun onTrackSkipped() {
        if (state.option == SleepTimerOption.EndOfTrack) clear()
    }
}
