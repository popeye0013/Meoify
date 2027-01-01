package com.meoify.music.playback

import android.Manifest
import android.bluetooth.BluetoothManager
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import androidx.core.content.ContextCompat
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionCommand
import androidx.media3.session.SessionToken
import com.google.common.util.concurrent.ListenableFuture
import com.meoify.music.data.CoverArtResolver
import com.meoify.music.data.local.LibraryStore
import com.meoify.music.data.local.PlaybackSnapshot
import com.meoify.music.data.local.PlaybackStore
import com.meoify.music.data.model.StreamDetails
import com.meoify.music.data.model.Track
import com.meoify.music.data.remote.Artwork
import com.meoify.music.data.remote.ResolvedAudio
import com.meoify.music.data.remote.StreamResolver
import com.meoify.music.download.DownloadManager
import com.meoify.music.widget.MusicWidgetUpdater
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

data class PlayerUiState(
    val track: Track? = null,
    val isPlaying: Boolean = false,
    val isPreparing: Boolean = false,
    val isBuffering: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val shuffle: Boolean = false,
    val repeatMode: Int = Player.REPEAT_MODE_OFF,
    val queue: List<Track> = emptyList(),
    val queueIndex: Int = -1,
    val sourceTitle: String = "YouTube Music",
    /** Actual stream behind the current song, read from its MediaItem metadata. */
    val streamDetails: StreamDetails? = null,
    val volume: Float = 1f,
    val muted: Boolean = false,
    /** Audio output chosen in the volume sheet, used for the player icon. */
    val outputType: Int = AudioDeviceInfo.TYPE_BUILTIN_SPEAKER,
    val outputDeviceId: Int? = null,
    /** Reported by the Bluetooth stack when the connected audio device supports it. */
    val bluetoothBattery: Int? = null,
    val sleepTimer: SleepTimerState = SleepTimerState(),
) {
    val hasNext: Boolean get() = queueIndex in 0 until queue.lastIndex
    val hasPrevious: Boolean get() = queueIndex > 0
    val progress: Float
        get() = if (durationMs > 0) (positionMs.toFloat() / durationMs).coerceIn(0f, 1f) else 0f
}

sealed interface PlaybackEvent {
    data class Message(val text: String) : PlaybackEvent
    data class Failure(val text: String) : PlaybackEvent
}

private const val ACTION_BLUETOOTH_BATTERY =
    "android.bluetooth.device.action.BATTERY_LEVEL_CHANGED"
private const val EXTRA_BLUETOOTH_BATTERY =
    "android.bluetooth.device.extra.BATTERY_LEVEL"

internal fun Int.isBluetoothAudio(): Boolean =
    this == AudioDeviceInfo.TYPE_BLUETOOTH_A2DP ||
        this == AudioDeviceInfo.TYPE_BLUETOOTH_SCO ||
        (Build.VERSION.SDK_INT >= 31 && (
            this == AudioDeviceInfo.TYPE_BLE_HEADSET ||
                this == AudioDeviceInfo.TYPE_BLE_SPEAKER ||
                this == AudioDeviceInfo.TYPE_BLE_BROADCAST
            ))

/**
 * The public SDK does not expose headset battery. The system's protected
 * broadcast and BluetoothDevice.getBatteryLevel() reflection are the only
 * sources; both are best-effort, and many headsets report no level at all.
 */
@Suppress("PrivateApi")
private fun readBluetoothBattery(context: Context, deviceName: String? = null): Int? =
    runCatching {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_CONNECT) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            return@runCatching null
        }
        val adapter = (context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager)?.adapter
            ?: return@runCatching null
        fun levelOf(device: android.bluetooth.BluetoothDevice): Int? =
            runCatching { device.javaClass.getMethod("getBatteryLevel").invoke(device) as Int }
                .getOrNull()
                ?.takeIf { it in 0..100 }

        val bonded = adapter.bondedDevices.toList()
        // Prefer the headset that is actually routed; fall back to any bonded
        // device that reports a level so the pill still has something useful.
        val named = deviceName?.takeIf { it.isNotBlank() }?.let { name ->
            bonded.firstOrNull { it.name?.equals(name, ignoreCase = true) == true }
        }
        named?.let(::levelOf) ?: bonded.firstNotNullOfOrNull(::levelOf)
    }.getOrNull()

/** Best-effort initial route so the player icon matches a connected device on startup. */
@Suppress("DEPRECATION")
private fun detectAudioOutput(audio: AudioManager?): Pair<Int, Int?> {
    if (audio == null) return AudioDeviceInfo.TYPE_BUILTIN_SPEAKER to null
    val devices = runCatching { audio.getDevices(AudioManager.GET_DEVICES_OUTPUTS) }
        .getOrDefault(emptyArray())
        .toList()
    fun firstOf(vararg types: Int) = devices.firstOrNull { device -> device.type in types }
    val bt = devices.firstOrNull { it.type.isBluetoothAudio() }
    if (audio.isBluetoothA2dpOn || audio.isBluetoothScoOn || bt != null) {
        val device = bt ?: firstOf(AudioDeviceInfo.TYPE_BLUETOOTH_A2DP, AudioDeviceInfo.TYPE_BLUETOOTH_SCO)
        return (device?.type ?: AudioDeviceInfo.TYPE_BLUETOOTH_A2DP) to device?.id
    }
    if (audio.isWiredHeadsetOn) {
        val device = firstOf(
            AudioDeviceInfo.TYPE_WIRED_HEADSET,
            AudioDeviceInfo.TYPE_WIRED_HEADPHONES,
            AudioDeviceInfo.TYPE_USB_DEVICE,
            AudioDeviceInfo.TYPE_USB_HEADSET,
        )
        return (device?.type ?: AudioDeviceInfo.TYPE_WIRED_HEADSET) to device?.id
    }
    return AudioDeviceInfo.TYPE_BUILTIN_SPEAKER to null
}

class PlayerConnection(
    private val context: Context,
    private val resolver: StreamResolver,
    private val library: LibraryStore,
    private val coverArt: CoverArtResolver? = null,
    private val playbackStore: PlaybackStore,
    private val downloads: DownloadManager? = null,
    private val settings: com.meoify.music.data.local.SettingsStore? = null,
    private val onFetchRadioQueue: (suspend (Track) -> List<Track>)? = null,
) {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
    private val initialOutput = detectAudioOutput(audioManager)
    private val _state = MutableStateFlow(
        PlayerUiState(
            outputType = initialOutput.first,
            outputDeviceId = initialOutput.second,
            bluetoothBattery = readBluetoothBattery(context),
        ),
    )

    private val bluetoothBatteryReceiver = object : BroadcastReceiver() {
        override fun onReceive(receiverContext: Context, intent: Intent) {
            if (intent.action != ACTION_BLUETOOTH_BATTERY) return
            val level = intent.getIntExtra(EXTRA_BLUETOOTH_BATTERY, -1)
            if (level in 0..100) {
                _state.update { it.copy(bluetoothBattery = level) }
            }
        }
    }

    private var batteryPollingJob: Job? = null

    private val audioDeviceCallback = object : AudioDeviceCallback() {
        override fun onAudioDevicesAdded(addedDevices: Array<out AudioDeviceInfo>) {
            refreshAudioOutput()
        }

        override fun onAudioDevicesRemoved(removedDevices: Array<out AudioDeviceInfo>) {
            refreshAudioOutput()
        }
    }

    private fun detectBluetoothOutputName(): String? {
        val devices = audioManager?.getDevices(AudioManager.GET_DEVICES_OUTPUTS) ?: return null
        val device = devices.firstOrNull { it.type.isBluetoothAudio() } ?: return null
        val name = runCatching { device.productName?.toString()?.trim() }.getOrNull().orEmpty()
        return name.takeIf { it.isNotBlank() }
    }

    private var preferredOutputDeviceId: Int? = null

    private fun refreshAudioOutput() {
        val (type, id) = detectAudioOutput(audioManager)
        val outputs = audioManager?.getDevices(AudioManager.GET_DEVICES_OUTPUTS).orEmpty()
        val btDevice = outputs.firstOrNull { it.type.isBluetoothAudio() }
        val preferred = preferredOutputDeviceId?.let { pref -> outputs.firstOrNull { it.id == pref } }
        val resolved = when {
            type.isBluetoothAudio() -> type to id
            btDevice != null -> btDevice.type to btDevice.id
            preferred != null -> preferred.type to preferred.id
            else -> type to id
        }
        val name = if (resolved.first.isBluetoothAudio()) detectBluetoothOutputName() else null
        _state.update { it.copy(outputType = resolved.first, outputDeviceId = resolved.second) }
        if (resolved.first.isBluetoothAudio()) {
            startBatteryPolling(name)
            refreshBluetoothBattery(name)
        } else {
            stopBatteryPolling()
        }
    }

    private fun startBatteryPolling(deviceName: String?) {
        batteryPollingJob?.cancel()
        batteryPollingJob = scope.launch {
            while (isActive) {
                readBluetoothBattery(context, deviceName)?.let { level ->
                    _state.update { it.copy(bluetoothBattery = level) }
                }
                delay(30_000)
            }
        }
    }

    private fun stopBatteryPolling() {
        batteryPollingJob?.cancel()
        batteryPollingJob = null
    }
    val state: StateFlow<PlayerUiState> = _state.asStateFlow()

    private val _events = MutableSharedFlow<PlaybackEvent>(extraBufferCapacity = 12)
    val events: SharedFlow<PlaybackEvent> = _events.asSharedFlow()

    init {
        scope.launch {
            var lastKey: Any? = null
            var lastProgressPushAt = 0L
            state.collect { st ->
                val key = Triple(st.track?.id, st.isPlaying, st.track?.thumbnailUrl)
                val now = SystemClock.elapsedRealtime()
                val progressTick = st.isPlaying && st.durationMs > 0L && (now - lastProgressPushAt >= 3_000L)
                if (key != lastKey || progressTick) {
                    lastKey = key
                    lastProgressPushAt = now
                    runCatching { MusicWidgetUpdater.updateAll(context, st) }
                }
            }
        }
    }

    private var controller: MediaController? = null
    private var queue: List<Track> = emptyList()
    private var queueIndex: Int = -1
    private var sourceTitle: String = "YouTube Music"
    private var appendJob: Job? = null
    private var reloadJob: Job? = null
    private var generation = 0
    private var lastVolume: Float = 1f
    private var preferredRepeatMode = Player.REPEAT_MODE_OFF
    private var pendingQueueLoads = 0
    private var sleepPauseRevision = 0L
    private var intendedItemToken: String? = null
    private var pendingItemToken: String? = null
    private var sleepTargetItemToken: String? = null
    private val _sleepTimerPlayback = MutableStateFlow(SleepTimerPlaybackPolicy())
    internal val sleepTimerPlayback: StateFlow<SleepTimerPlaybackPolicy> = _sleepTimerPlayback.asStateFlow()
    private val sleepTimer = SleepTimerController(
        scope = scope,
        onChanged = { timer ->
            _state.update { it.copy(sleepTimer = timer) }
            if (timer.option != SleepTimerOption.EndOfTrack) sleepTargetItemToken = null
            publishSleepTimerPolicy()
        },
        onExpired = ::completeSleepTimer,
    )

    private fun publishSleepTimerPolicy() {
        _sleepTimerPlayback.value = SleepTimerPlaybackPolicy(
            timer = _state.value.sleepTimer,
            preferredRepeatMode = preferredRepeatMode,
            pendingQueueLoads = pendingQueueLoads,
            targetItemToken = sleepTargetItemToken,
            expectedQueueItemTokens = controller?.takeIf {
                it.isConnected && it.mediaItemCount > 0 && pendingItemToken == null
            }?.let { c ->
                (0 until c.mediaItemCount).map { c.getMediaItemAt(it).sleepItemToken() }
                    .takeIf { tokens -> tokens.all { it != null } }?.filterNotNull()
            }.orEmpty(),
        )
    }

    private inline fun <T> loadingQueue(block: () -> T): T {
        pendingQueueLoads++
        publishSleepTimerPolicy()
        try {
            return block()
        } finally {
            pendingQueueLoads--
            publishSleepTimerPolicy()
        }
    }

    /** Last track whose stream URL was refreshed after a player error. */
    private var retriedTrackId: String? = null
    /** Guards against auto-skipping through an entire unavailable queue. */
    private var consecutiveFailures = 0
    /** True while the last saved session is on screen but not loaded in the player. */
    private var restored = false
    private var lastPersistAt = 0L
    private var persistedTrackId: String? = null
    private var persistedPlaying = false
    private val listenTracker = ListeningSessionTracker(
        minListenMs = MIN_LISTEN_MS,
        checkpointIntervalMs = LISTEN_CHECKPOINT_INTERVAL_MS,
        onRecord = { event -> library.recordListeningEvent(event) },
    )
    /**
     * Set when the activity detached from the service. A media controller keeps
     * the service bound, so it must be released before a paused service can be
     * destroyed. The next action (or the activity coming back) reconnects.
     */
    private var serviceReleased = false

    private val controllerListener = object : Player.Listener {
        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            val itemToken = mediaItem?.sleepItemToken()
            if (pendingItemToken != null && itemToken != pendingItemToken) return
            intendedItemToken = itemToken
            // The player has already moved to the next item, so read the old
            // position from the UI state (updated by the progress ticker).
            val previousPositionMs = _state.value.positionMs
            val previousDurationMs = _state.value.durationMs
            val autoCompleted = reason == Player.MEDIA_ITEM_TRANSITION_REASON_AUTO ||
                reason == Player.MEDIA_ITEM_TRANSITION_REASON_REPEAT
            val id = mediaItem?.mediaId
            if (id == null) {
                finishAndRecordListen(
                    positionOverride = previousPositionMs,
                    completed = false,
                    knownDurationOverride = previousDurationMs,
                )
                listenTracker.reset()
                refresh()
                persist(force = true)
                return
            }

            val forward = (queueIndex until queue.size).firstOrNull { queue[it].id == id }
            val found = forward ?: queue.indexOfFirst { it.id == id }
            if (found >= 0) queueIndex = found
            val track = queue.getOrNull(queueIndex) ?: mediaItem.toTrackFallback()
            if (track != null) {
                val sameSessionReload =
                    reason == Player.MEDIA_ITEM_TRANSITION_REASON_PLAYLIST_CHANGED &&
                        listenTracker.currentTrackId == track.id
                if (!sameSessionReload) {
                    finishAndRecordListen(
                        positionOverride = previousPositionMs,
                        completed = autoCompleted,
                        knownDurationOverride = previousDurationMs,
                    )
                    val c = controller?.takeIf { it.isConnected }
                    val newDuration = c?.duration?.takeIf { it > 0L && it != C.TIME_UNSET }
                        ?: track.durationMs
                    listenTracker.start(
                        track = track,
                        positionMs = c?.currentPosition?.coerceAtLeast(0L) ?: 0L,
                        isPlaying = c?.isPlaying == true,
                        nowMs = System.currentTimeMillis(),
                        elapsedMs = SystemClock.elapsedRealtime(),
                        knownDurationMs = newDuration,
                    )
                }
                _state.update {
                    it.copy(track = track, streamDetails = mediaItem.mediaMetadata.streamDetails())
                }
                downloads?.setPlayingTrack(track.id)
                downloads?.onTrackPlayed(track)
                library.addRecent(track)
                maybeExtendDynamicQueue(track)
            }
            refresh()
            persist(force = true)
        }

        override fun onIsPlayingChanged(isPlaying: Boolean) {
            val c = controller?.takeIf { it.isConnected }
            if (pendingItemToken != null && c?.currentMediaItem?.sleepItemToken() != pendingItemToken) return
            val pos = c?.currentPosition?.coerceAtLeast(0L) ?: _state.value.positionMs
            val dur = c?.let(::safeDuration) ?: _state.value.durationMs
            if (isPlaying && listenTracker.currentTrackId == null) {
                _state.value.track?.let { track ->
                    listenTracker.start(
                        track = track,
                        positionMs = pos,
                        isPlaying = true,
                        nowMs = System.currentTimeMillis(),
                        elapsedMs = SystemClock.elapsedRealtime(),
                        knownDurationMs = dur,
                    )
                }
            } else {
                listenTracker.onPlayingChanged(
                    isPlaying = isPlaying,
                    positionMs = pos,
                    elapsedMs = SystemClock.elapsedRealtime(),
                    knownDurationMs = dur,
                )
            }
            refresh()
            persist(force = true)
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            if (pendingItemToken != null && controller?.currentMediaItem?.sleepItemToken() != pendingItemToken) return
            if (playbackState == Player.STATE_READY) {
                consecutiveFailures = 0
                _state.update { it.copy(isPreparing = false) }
            }
            if (playbackState == Player.STATE_ENDED) {
                val c = controller?.takeIf { it.isConnected }
                val pos = c?.currentPosition?.coerceAtLeast(0L) ?: _state.value.positionMs
                finishAndRecordListen(pos, completed = true)
            }
            refresh()
        }

        override fun onPositionDiscontinuity(
            oldPosition: Player.PositionInfo,
            newPosition: Player.PositionInfo,
            reason: Int,
        ) {
            val itemChanged = oldPosition.mediaItemIndex != newPosition.mediaItemIndex ||
                reason == Player.DISCONTINUITY_REASON_AUTO_TRANSITION
            if (itemChanged) {
                listenTracker.onItemLeaving(oldPosition.positionMs)
            } else if (reason == Player.DISCONTINUITY_REASON_SEEK ||
                reason == Player.DISCONTINUITY_REASON_SEEK_ADJUSTMENT
            ) {
                // Don't count the skipped stretch as listened time.
                listenTracker.onSeek(oldPosition.positionMs, newPosition.positionMs)
            }
            super.onPositionDiscontinuity(oldPosition, newPosition, reason)
        }

        override fun onShuffleModeEnabledChanged(shuffleModeEnabled: Boolean) {
            _state.update { it.copy(shuffle = shuffleModeEnabled) }
        }

        override fun onRepeatModeChanged(repeatMode: Int) {
            // The service distinguishes user changes from temporary overrides.
            refresh()
        }

        override fun onPlayerError(error: PlaybackException) {
            if (pendingItemToken != null && controller?.currentMediaItem?.sleepItemToken() != pendingItemToken) return
            val failedTrack = _state.value.track
            val c = controller
            _state.update { it.copy(isPreparing = false, isBuffering = false) }

            if (failedTrack == null || c == null) {
                _events.tryEmit(
                    PlaybackEvent.Failure(
                        error.message?.takeIf { it.isNotBlank() }
                            ?.let { "Playback failed: $it" }
                            ?: "Playback failed. Try another track.",
                    ),
                )
                refresh()
                return
            }

            // Stream URLs are short lived. Refresh the URL once and resume at
            // the same position; this recovers from HTTP 403 and expired links.
            if (retriedTrackId != failedTrack.id) {
                retriedTrackId = failedTrack.id
                _events.tryEmit(PlaybackEvent.Message("Reconnecting to “${failedTrack.title}”…"))
                val failedGeneration = generation
                val failedIndex = c.currentMediaItemIndex
                val failedItemToken = c.currentMediaItem?.sleepItemToken() ?: return
                val pauseRevision = sleepPauseRevision
                val resumeAfterRetry = c.playWhenReady
                scope.launch {
                    val audio = try {
                        resolver.resolve(failedTrack, force = true)
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        null
                    }
                    if (generation != failedGeneration || c.currentMediaItemIndex != failedIndex ||
                        c.currentMediaItem?.sleepItemToken() != failedItemToken || pauseRevision != sleepPauseRevision
                    ) return@launch
                    if (audio == null) {
                        failAndAdvance(failedTrack, c)
                        return@launch
                    }
                    runCatching {
                        val replacement = failedTrack.toMediaItem(audio, failedItemToken)
                        if (generation != failedGeneration || c.currentMediaItemIndex != failedIndex ||
                            c.currentMediaItem?.sleepItemToken() != failedItemToken || pauseRevision != sleepPauseRevision
                        ) return@launch
                        val index = c.currentMediaItemIndex.coerceAtLeast(0)
                        val position = c.currentPosition.coerceAtLeast(0)
                        c.replaceMediaItem(index, replacement)
                        c.seekTo(index, position)
                        c.prepare()
                        c.playWhenReady = resumeAfterRetry && pauseRevision == sleepPauseRevision
                    }.onFailure {
                        failAndAdvance(failedTrack, c)
                    }
                }
            } else {
                failAndAdvance(failedTrack, c)
            }
            refresh()
        }
    }

    /**
     * Reports the failure and moves to the next playable track. Stops after a
     * few failures so a fully unavailable queue does not spin forever.
     */
    private fun failAndAdvance(track: Track, c: MediaController) {
        if (sleepTimer.state.option == SleepTimerOption.EndOfTrack) {
            c.pause()
            sleepTimer.onTrackSkipped()
            _events.tryEmit(PlaybackEvent.Failure("Couldn't play “${track.title}”."))
            return
        }
        consecutiveFailures++
        val canAdvance = c.hasNextMediaItem() || queueIndex in 0 until queue.lastIndex
        val skipping = consecutiveFailures <= MAX_CONSECUTIVE_FAILURES && canAdvance
        _events.tryEmit(
            PlaybackEvent.Failure(
                if (skipping) {
                    "Couldn't play “${track.title}”. Skipping…"
                } else {
                    "Couldn't play “${track.title}”."
                },
            ),
        )
        if (!skipping) {
            if (sleepTimer.state.isBoundary) {
                c.pause()
                sleepTimer.onTrackReplaced()
            }
            return
        }
        if (c.hasNextMediaItem()) {
            c.seekToNextMediaItem()
            c.play()
        } else {
            playTracks(queue, queueIndex + 1, sourceTitle, keepSleepTimer = true)
        }
    }

    /**
     * The connection to the playback service. It is rebuilt when the service
     * was stopped (for example after the task was removed while paused) so the
     * last song can be resumed without restarting the app.
     */
    private var controllerFuture: ListenableFuture<MediaController> = buildController()

    init {
        runCatching {
            ContextCompat.registerReceiver(
                context,
                bluetoothBatteryReceiver,
                IntentFilter(ACTION_BLUETOOTH_BATTERY),
                ContextCompat.RECEIVER_EXPORTED,
            )
        }
        runCatching {
            audioManager?.registerAudioDeviceCallback(audioDeviceCallback, Handler(Looper.getMainLooper()))
        }
        if (initialOutput.first.isBluetoothAudio()) {
            startBatteryPolling(detectBluetoothOutputName())
            refreshBluetoothBattery(detectBluetoothOutputName())
        }
        scope.launch { restoreLastPlayback() }

        scope.launch {
            while (isActive) {
                val c = controller
                var playing = false
                if (c != null && c.isConnected) {
                    playing = c.isPlaying
                    val position = c.currentPosition.coerceAtLeast(0)
                    val duration = safeDuration(c)
                    val buffering = c.playbackState == Player.STATE_BUFFERING
                    if (playing || buffering) {
                        _state.update {
                            it.copy(
                                isPlaying = playing,
                                positionMs = position,
                                durationMs = duration,
                                isBuffering = buffering,
                            )
                        }
                    }
                    if (playing && !buffering && c.playbackState == Player.STATE_READY) {
                        val activeTrack = _state.value.track
                        if (activeTrack != null && listenTracker.currentTrackId == null) {
                            listenTracker.start(
                                track = activeTrack,
                                positionMs = position,
                                isPlaying = true,
                                nowMs = System.currentTimeMillis(),
                                elapsedMs = SystemClock.elapsedRealtime(),
                                knownDurationMs = duration,
                            )
                        } else {
                            listenTracker.onProgressTick(
                                positionMs = position,
                                isPlaying = true,
                                elapsedMs = SystemClock.elapsedRealtime(),
                                knownDurationMs = duration,
                            )
                        }
                    }
                }
                persist()
                // Lyrics highlight the line for the current position; 250 ms
                // keeps it close to the audio without busy-looping.
                delay(if (playing) 250 else 500)
            }
        }
    }

    private fun buildController(): ListenableFuture<MediaController> {
        val future = MediaController.Builder(
            context,
            SessionToken(context, ComponentName(context, PlaybackService::class.java)),
        ).buildAsync()
        future.addListener(
            {
                runCatching { future.get() }.onSuccess { mediaController ->
                    if (controllerFuture !== future || serviceReleased) {
                        // A newer connection replaced this one, or the app went
                        // to the background while it was still connecting.
                        mediaController.release()
                        return@onSuccess
                    }
                    attachController(mediaController)
                }.onFailure {
                    if (controllerFuture === future) {
                        _events.tryEmit(PlaybackEvent.Failure("Couldn't start the audio service."))
                    }
                }
            },
            ContextCompat.getMainExecutor(context),
        )
        return future
    }

    private fun attachController(mediaController: MediaController) {
        controller = mediaController
        serviceReleased = false
        mediaController.addListener(controllerListener)
        if (mediaController.mediaItemCount > 0 && pendingItemToken == null) {
            // A live session is always fresher than the last saved snapshot.
            restored = false
            queue = emptyList()
            queueIndex = -1
            adoptControllerQueue(mediaController)
            val currentTrack = queue.getOrNull(queueIndex)
                ?: mediaController.currentMediaItem?.toTrackFallback()
            if (currentTrack != null && listenTracker.currentTrackId != currentTrack.id) {
                listenTracker.start(
                    track = currentTrack,
                    positionMs = mediaController.currentPosition.coerceAtLeast(0L),
                    isPlaying = mediaController.isPlaying,
                    nowMs = System.currentTimeMillis(),
                    elapsedMs = SystemClock.elapsedRealtime(),
                    knownDurationMs = safeDuration(mediaController),
                )
            }
        } else {
            // The service was stopped or freshly started: preserve any restored
            // shuffle/repeat state on the newly connected controller before refresh().
            mediaController.shuffleModeEnabled = _state.value.shuffle
            mediaController.repeatMode = _state.value.sleepTimer.effectiveRepeatMode(preferredRepeatMode)
            if (queue.isNotEmpty()) {
                // Keep showing the last song and load it again when the person presses play.
                restored = true
            }
        }
        refresh()
    }

    private suspend fun restoreLastPlayback() {
        val snapshot = playbackStore.snapshot.first() ?: return
        if (queue.isNotEmpty()) return
        if ((controller?.mediaItemCount ?: 0) > 0) return
        val index = snapshot.queueIndex
        if (index !in snapshot.queue.indices) return

        val track = snapshot.queue[index]
        queue = snapshot.queue
        queueIndex = index
        sourceTitle = snapshot.sourceTitle.ifBlank { "YouTube Music" }
        restored = true
        preferredRepeatMode = snapshot.repeatMode
        publishSleepTimerPolicy()
        _state.value = PlayerUiState(
            track = track,
            isPlaying = false,
            positionMs = snapshot.positionMs.coerceAtLeast(0),
            durationMs = track.durationMs.coerceAtLeast(0),
            shuffle = if (settings?.settings?.value?.persistentShuffle != false) snapshot.shuffle else false,
            repeatMode = snapshot.repeatMode,
            queue = queue,
            queueIndex = queueIndex,
            sourceTitle = sourceTitle,
            sleepTimer = _state.value.sleepTimer,
        )
    }

    /** Writes the current session to disk, throttled while it is playing. */
    private fun persist(force: Boolean = false) {
        if (queue.isEmpty() || queueIndex !in queue.indices) return
        val state = _state.value
        val track = state.track ?: queue.getOrNull(queueIndex) ?: return
        val trackChanged = track.id != persistedTrackId
        val playChanged = state.isPlaying != persistedPlaying
        val now = SystemClock.elapsedRealtime()
        if (!force && !trackChanged && !playChanged &&
            (!state.isPlaying || now - lastPersistAt < PERSIST_INTERVAL_MS)
        ) {
            return
        }
        lastPersistAt = now
        persistedTrackId = track.id
        persistedPlaying = state.isPlaying
        playbackStore.save(
            PlaybackSnapshot(
                queue = queue,
                queueIndex = queueIndex,
                positionMs = state.positionMs.coerceAtLeast(0),
                sourceTitle = sourceTitle,
                shuffle = if (settings?.settings?.value?.persistentShuffle != false) state.shuffle else false,
                repeatMode = state.repeatMode,
                savedAtMs = System.currentTimeMillis(),
            ),
        )
    }

    /** Saves immediately; the playback service calls this before stopping. */
    fun saveSnapshotNow() {
        val c = controller?.takeIf { it.isConnected }
        listenTracker.flushProgress(
            positionMs = c?.currentPosition?.coerceAtLeast(0L) ?: _state.value.positionMs,
            elapsedMs = SystemClock.elapsedRealtime(),
            knownDurationMs = c?.let(::safeDuration) ?: _state.value.durationMs,
        )
        persist(force = true)
    }

    /**
     * Called when the activity leaves the screen. Background playback is kept
     * only while audio is actually running. The controller is always released
     * here: it is what keeps the service bound, and a bound service cannot be
     * destroyed. With the controller gone, a paused session can be torn down so
     * Meoify stops appearing in the notification shade's active-app section.
     */
    fun onAppBackgrounded() {
        persist(force = true)
        val c = controller
        val ui = _state.value
        // A song that was just started can still be resolving/preparing, so
        // isPlaying is false for a moment. Stopping the service here would kill
        // that pending playback when the screen turns off. Keep it alive while
        // there is any active playback intent; the service stops itself after a
        // real pause.
        val pinPlayer = settings?.settings?.value?.pinMediaPlayer == true &&
            c != null && c.isConnected && c.mediaItemCount > 0
        val keepsPlaying = ui.isPlaying || ui.isPreparing || pinPlayer ||
            (c != null && c.isConnected && c.mediaItemCount > 0 &&
                (c.isPlaying || c.playWhenReady || c.playbackState == Player.STATE_BUFFERING))
        if (keepsPlaying) {
            // Keep the controller bound too: playTracks may still be resolving
            // the first stream, and releasing it here would make that pending
            // start fail. The service tears itself down after a real pause.
            return
        }
        detachController()
        runCatching { context.stopService(Intent(context, PlaybackService::class.java)) }
    }

    /** Reconnects the UI to a service that kept playing in the background. */
    fun onAppForegrounded() {
        if (controller?.isConnected == true) return
        scope.launch {
            runCatching { awaitController() }
        }
    }

    /** Unbinds this process from the service without touching playback. */
    private fun detachController() {
        finishAndRecordListen(positionOverride = null, completed = false)
        listenTracker.reset()
        serviceReleased = true
        val current = controller
        controller = null
        runCatching { current?.release() }
    }

    private fun withController(block: (MediaController) -> Unit) {
        val current = controller
        if (!serviceReleased && current != null && current.isConnected) {
            block(current)
            return
        }
        scope.launch {
            val fresh = try {
                awaitController()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _events.tryEmit(PlaybackEvent.Failure("Couldn't connect to playback."))
                return@launch
            }
            block(fresh)
            refresh()
        }
    }

    fun playTracks(
        tracks: List<Track>,
        startIndex: Int,
        sourceTitle: String,
        startPositionMs: Long = 0L,
        preservePlayback: Boolean = false,
        keepSleepTimer: Boolean = false,
    ) {
        if (tracks.isEmpty()) return
        if (!preservePlayback && !keepSleepTimer) sleepTimer.onTrackReplaced()
        val start = startIndex.coerceIn(0, tracks.lastIndex)
        val pauseRevision = sleepPauseRevision
        val previous = _state.value
        val retainedToken = if (preservePlayback ||
            (keepSleepTimer && previous.sleepTimer.option == SleepTimerOption.EndOfTrack)
        ) {
            pendingItemToken ?: controller?.takeIf { it.isConnected }?.currentMediaItem?.sleepItemToken()
                ?: intendedItemToken
        } else {
            null
        }
        val initialItemToken = retainedToken ?: java.util.UUID.randomUUID().toString()
        intendedItemToken = initialItemToken
        pendingItemToken = initialItemToken
        val resumePlaying = preservePlayback &&
            (controller?.takeIf { it.isConnected }?.isPlaying ?: previous.isPlaying)
        generation++
        appendJob?.cancel()
        retriedTrackId = null
        restored = false

        // Close the listening session of the song that is being replaced, so
        // its real listened time is stored before the state changes.
        if (!preservePlayback) {
            finishAndRecordListen(positionOverride = null, completed = false)
            listenTracker.reset()
        }

        queue = tracks.toList()
        queueIndex = start
        this.sourceTitle = sourceTitle
        _state.value = PlayerUiState(
            track = tracks[start],
            isPlaying = resumePlaying,
            isPreparing = !preservePlayback,
            positionMs = startPositionMs.coerceAtLeast(0),
            durationMs = tracks[start].durationMs.coerceAtLeast(0),
            shuffle = previous.shuffle,
            repeatMode = previous.repeatMode,
            queue = queue,
            queueIndex = start,
            sourceTitle = sourceTitle,
            volume = if (preservePlayback) previous.volume else 1f,
            muted = if (preservePlayback) previous.muted else false,
            sleepTimer = _state.value.sleepTimer,
        )

        val myGeneration = generation
        appendJob = scope.launch {
            loadingQueue {
                val c = try {
                    awaitController()
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    if (generation != myGeneration) return@launch
                    pendingItemToken = null
                    sleepTimer.onTrackReplaced()
                    _state.update { it.copy(isPreparing = false) }
                    _events.tryEmit(PlaybackEvent.Failure("Couldn't connect to playback."))
                    return@launch
                }

                var attempt = start
                var audio: ResolvedAudio? = null
                var lastError: Exception? = null
                while (attempt <= minOf(tracks.lastIndex, start + SKIP_WINDOW) && audio == null) {
                    if (generation != myGeneration) return@launch
                    val track = queue.getOrNull(attempt) ?: break
                    try {
                        audio = resolveAudio(track)
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        lastError = e
                        attempt++
                    }
                }

                if (generation != myGeneration) return@launch
                if (audio == null) {
                    c.pause()
                    pendingItemToken = null
                    sleepTimer.onTrackReplaced()
                    _state.update { it.copy(isPreparing = false, isPlaying = false) }
                    _events.tryEmit(
                        PlaybackEvent.Failure(lastError?.message ?: "This track isn't available."),
                    )
                    return@launch
                }

                if (attempt != start) {
                    if (sleepTimer.state.option == SleepTimerOption.EndOfTrack) {
                        c.pause()
                        pendingItemToken = null
                        sleepTimer.onTrackSkipped()
                        _state.update { it.copy(isPreparing = false, isPlaying = false) }
                        _events.tryEmit(PlaybackEvent.Failure("This track isn't available."))
                        return@launch
                    }
                    val skipped = attempt - start
                    queueIndex = attempt
                    _state.update { it.copy(queueIndex = attempt, track = queue.getOrNull(attempt)) }
                    _events.tryEmit(
                        PlaybackEvent.Message(
                            "Skipped $skipped unavailable track${if (skipped == 1) "" else "s"}.",
                        ),
                    )
                }

                if (generation != myGeneration) return@launch
                val playTrack = queue.getOrNull(attempt) ?: return@launch
                val playItemToken = if (attempt == start) initialItemToken else {
                    java.util.UUID.randomUUID().toString().also {
                        intendedItemToken = it
                        pendingItemToken = it
                    }
                }
                val resumeAt = startPositionMs.coerceAtLeast(0)
                if (preservePlayback && attempt == start && c.currentMediaItem?.sleepItemToken() == playItemToken &&
                    c.currentMediaItem?.mediaId == playTrack.id
                ) {
                    // A queue edit left the playing song in place. Replacing the
                    // MediaItems would tear down and re-prepare the player, which
                    // pauses the song. Keep the current item untouched and swap
                    // only the upcoming items that follow it.
                    val currentIndex = c.currentMediaItemIndex
                    val tailCount = c.mediaItemCount - currentIndex - 1
                    if (tailCount > 0) c.removeMediaItems(currentIndex + 1, c.mediaItemCount)
                } else {
                    c.shuffleModeEnabled = _state.value.shuffle
                    c.repeatMode = _state.value.sleepTimer.effectiveRepeatMode(preferredRepeatMode)
                    val initialItem = playTrack.toMediaItem(audio, playItemToken)
                    if (generation != myGeneration) return@launch
                    c.setMediaItems(listOf(initialItem), 0, resumeAt)
                    c.playWhenReady = pauseRevision == sleepPauseRevision && (!preservePlayback || resumePlaying)
                    c.prepare()
                }
                pendingItemToken = null
                _state.update {
                    it.copy(
                        track = playTrack,
                        queueIndex = attempt,
                        positionMs = resumeAt,
                        isPreparing = false,
                        isPlaying = resumePlaying,
                        streamDetails = audio.asStreamDetails(),
                    )
                }
                downloads?.onTrackPlayed(playTrack)
                library.addRecent(playTrack)
                refresh()
                persist(force = true)
                if (queue.size == 1) {
                    maybeExtendDynamicQueue(playTrack)
                }

                // Resolve the next few tracks in parallel, then add them in order.
                // Doing these lookups together hides YouTube resolution latency so
                // the following songs are already buffered when they're needed.
                val upcoming = (attempt + 1..queue.lastIndex).toList()
                coroutineScope {
                    upcoming.take(PARALLEL_PREFETCH).map { index ->
                        async(Dispatchers.IO) {
                            val next = queue[index]
                            runCatching { resolveAudio(next) }
                                .getOrNull()
                                ?.let { next to it }
                        }
                    }.forEach { deferred ->
                        val resolved = deferred.await() ?: return@forEach
                        if (generation == myGeneration) {
                            val item = resolved.first.toMediaItem(resolved.second)
                            if (generation == myGeneration) c.addMediaItem(item)
                        }
                    }
                }
                for (index in (attempt + 1 + PARALLEL_PREFETCH)..queue.lastIndex) {
                    if (generation != myGeneration) break
                    val track = queue.getOrNull(index) ?: break
                    try {
                        val nextAudio = resolveAudio(track)
                        if (generation == myGeneration) {
                            val item = track.toMediaItem(nextAudio)
                            if (generation == myGeneration) c.addMediaItem(item)
                        }
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        _events.tryEmit(PlaybackEvent.Message("Couldn't queue “${track.title}”."))
                    }
                }
            }
        }
    }

    /**
     * Re-resolves the current song after a quality or server change and swaps
     * its MediaItem in place, keeping the exact position and play/pause state.
     */
    fun reloadCurrent() {
        val track = _state.value.track ?: return
        reloadJob?.cancel()
        reloadJob = scope.launch {
            val c = try {
                awaitController()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                return@launch
            }
            if (c.currentMediaItem?.mediaId != track.id || c.mediaItemCount == 0) return@launch
            val position = c.currentPosition
            val wasPlaying = c.isPlaying
            val pauseRevision = sleepPauseRevision
            val reloadGeneration = generation
            val reloadIndex = c.currentMediaItemIndex
            val reloadItemToken = c.currentMediaItem?.sleepItemToken() ?: return@launch
            val audio = try {
                resolveAudio(track, force = true)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _events.tryEmit(PlaybackEvent.Failure(e.message ?: "Couldn't switch audio quality."))
                return@launch
            }
            val replacement = track.toMediaItem(audio, reloadItemToken)
            if (!isActive || generation != reloadGeneration || c.currentMediaItemIndex != reloadIndex ||
                c.currentMediaItem?.sleepItemToken() != reloadItemToken
            ) return@launch
            val index = c.currentMediaItemIndex
            if (index !in 0 until c.mediaItemCount) return@launch
            c.replaceMediaItem(index, replacement)
            c.seekTo(index, position)
            c.prepare()
            c.playWhenReady = wasPlaying && pauseRevision == sleepPauseRevision
            refresh()
            _events.tryEmit(PlaybackEvent.Message("Switched to the selected audio quality."))
        }
    }

    fun togglePlayPause() {
        scope.launch {
            val c = try {
                awaitController()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _events.tryEmit(PlaybackEvent.Failure("Couldn't connect to playback."))
                return@launch
            }
            if (c.mediaItemCount == 0) {
                // Nothing is loaded in the player but a session is on screen:
                // load the last song again at the position where it stopped.
                if (queue.isNotEmpty() && queueIndex in queue.indices) {
                    playTracks(queue, queueIndex, sourceTitle, _state.value.positionMs, keepSleepTimer = true)
                }
                return@launch
            }
            // After a playback error, play() reuses the failed (probably
            // expired) source. Re-resolve the current track instead.
            if (c.playerError != null && queue.isNotEmpty()) {
                playTracks(queue, queueIndex.coerceIn(0, queue.lastIndex), sourceTitle, keepSleepTimer = true)
                return@launch
            }
            if (c.isPlaying) c.pause() else c.play()
            refresh()
            persist(force = true)
        }
    }

    fun pause() {
        val c = controller
        if (c != null && c.isConnected && c.isPlaying) {
            c.pause()
        }
        _state.update { it.copy(isPlaying = false) }
        refresh()
        persist(force = true)
    }

    fun setSleepTimer(option: SleepTimerOption) {
        if (option == SleepTimerOption.EndOfTrack && _state.value.track == null) return
        if (option == SleepTimerOption.EndOfQueue && queue.isEmpty()) return
        if (option == SleepTimerOption.EndOfQueue) autoplayRevision++
        sleepTargetItemToken = if (option == SleepTimerOption.EndOfTrack) {
            pendingItemToken ?: controller?.takeIf { it.isConnected }?.currentMediaItem?.sleepItemToken()
                ?: intendedItemToken ?: java.util.UUID.randomUUID().toString().also { intendedItemToken = it }
        } else {
            null
        }
        sleepTimer.select(option)
    }

    internal fun updateRepeatPreference(repeatMode: Int) {
        preferredRepeatMode = repeatMode
        _state.update { it.copy(repeatMode = repeatMode) }
        publishSleepTimerPolicy()
    }

    internal fun sleepTimerTrackSkipped() {
        sleepTimer.onTrackSkipped()
    }

    internal fun completeSleepTimer(token: Long) {
        if (!sleepTimer.isCurrent(token)) return
        sleepPauseRevision++
        // Clear playback intent even while preparing, before restoring repeat.
        controller?.takeIf { it.isConnected }?.pause()
        val boundary = sleepTimer.state.isBoundary
        if (boundary) finishAndRecordListen(positionOverride = null, completed = true)
        sleepTimer.clear(token)
        _state.update { it.copy(isPlaying = false) }
        persist(force = true)
        _events.tryEmit(PlaybackEvent.Message("Sleep timer ended — playback paused."))
    }

    fun setVolume(value: Float) {
        val level = value.coerceIn(0f, 1f)
        if (level > 0f) lastVolume = level
        _state.update { it.copy(volume = level, muted = level == 0f) }
        withController { it.volume = level }
    }

    fun toggleMute() {
        val next = if (_state.value.muted) {
            lastVolume.takeIf { it > 0f } ?: 1f
        } else {
            0f
        }
        if (next > 0f) lastVolume = next
        _state.update { it.copy(volume = next, muted = next == 0f) }
        withController { it.volume = next }
    }

    /** Routes ExoPlayer's audio to the chosen output device. */
    fun selectAudioDevice(device: AudioDeviceInfo) {
        preferredOutputDeviceId = device.id
        val args = Bundle().apply {
            putInt(PlaybackService.EXTRA_AUDIO_DEVICE_ID, device.id)
        }
        withController { controller ->
            controller.sendCustomCommand(
                SessionCommand(PlaybackService.ACTION_SET_AUDIO_DEVICE, Bundle.EMPTY),
                args,
            )
        }
        _state.update { it.copy(outputType = device.type, outputDeviceId = device.id) }
        if (device.type.isBluetoothAudio()) {
            startBatteryPolling(device.productName?.toString())
            refreshBluetoothBattery(device.productName?.toString())
        } else {
            stopBatteryPolling()
        }
    }

    /** Re-reads the headset level, for example after the permission is granted. */
    fun refreshBluetoothBattery(deviceName: String? = null) {
        scope.launch(Dispatchers.IO) {
            readBluetoothBattery(context, deviceName)?.let { level ->
                _state.update { it.copy(bluetoothBattery = level) }
            }
        }
    }

    fun seekTo(positionMs: Long) {
        val target = positionMs.coerceAtLeast(0)
        _state.update { it.copy(positionMs = target) }
        val c = controller
        if (c != null && c.isConnected && c.mediaItemCount > 0) {
            c.seekTo(target)
        }
        // Seeks are rare (tap or drag end), so keep the saved position exact.
        persist(force = true)
    }

    fun skipNext() {
        val c = controller
        if (c != null && c.isConnected && c.hasNextMediaItem()) {
            sleepTimer.onTrackSkipped()
            c.seekToNextMediaItem()
        } else if (queueIndex < queue.lastIndex) {
            sleepTimer.onTrackSkipped()
            playTracks(queue, queueIndex + 1, sourceTitle, keepSleepTimer = true)
        }
    }

    fun skipPrevious() {
        val c = controller
        if (c != null && c.isConnected && c.currentPosition > 3_000) {
            c.seekTo(0)
            return
        }
        if (c != null && c.isConnected && c.hasPreviousMediaItem()) {
            sleepTimer.onTrackSkipped()
            c.seekToPreviousMediaItem()
        } else if (queueIndex > 0) {
            sleepTimer.onTrackSkipped()
            playTracks(queue, queueIndex - 1, sourceTitle, keepSleepTimer = true)
        } else if (c != null && c.isConnected) {
            c.seekTo(0)
        } else if (restored) {
            _state.update { it.copy(positionMs = 0) }
            persist(force = true)
        }
    }

    fun playAtIndex(index: Int) {
        if (index !in queue.indices) return
        if (index == queueIndex) {
            togglePlayPause()
        } else {
            sleepTimer.onTrackSkipped()
            playTracks(queue, index, sourceTitle, keepSleepTimer = true)
        }
    }

    /**
     * Adopts a queue received from a Listen Together peer. When the peer is on
     * the same song, the queue is updated in place so playback never restarts.
     */
    fun applySyncedQueue(
        tracks: List<Track>,
        startIndex: Int,
        sourceTitle: String,
        startPositionMs: Long,
        isPlaying: Boolean,
    ) {
        if (tracks.isEmpty()) return
        val index = startIndex.coerceIn(0, tracks.lastIndex)
        val current = _state.value
        val sameQueue = queue.size == tracks.size &&
            queue.indices.all { queue[it].id == tracks[it].id }
        if (!sameQueue) sleepTimer.onTrackReplaced()
        else if (queueIndex != index) sleepTimer.onTrackSkipped()

        if (current.track?.id == tracks[index].id) {
            if (!sameQueue) resyncQueue(tracks, index)
            seekTo(startPositionMs)
            if (isPlaying && !_state.value.isPlaying) {
                togglePlayPause()
            } else if (!isPlaying && _state.value.isPlaying) {
                pause()
            }
            return
        }

        if (sameQueue) {
            // Same queue, different song: jump without rebuilding/resolving.
            queueIndex = index
            val c = controller
            if (c != null && c.isConnected && c.mediaItemCount == queue.size) {
                c.seekTo(index, startPositionMs.coerceAtLeast(0))
                if (isPlaying) c.play() else c.pause()
            } else {
                playTracks(
                    tracks = tracks,
                    startIndex = index,
                    sourceTitle = sourceTitle,
                    startPositionMs = startPositionMs,
                    keepSleepTimer = true,
                )
                if (!isPlaying) {
                    scope.launch {
                        val deadline = System.currentTimeMillis() + LOAD_WAIT_MS
                        while (_state.value.isPreparing && System.currentTimeMillis() < deadline) {
                            delay(100)
                        }
                        pause()
                    }
                }
                return
            }
            _state.update {
                it.copy(
                    track = tracks[index],
                    queueIndex = index,
                    positionMs = startPositionMs.coerceAtLeast(0),
                    isPlaying = isPlaying,
                )
            }
            persist(force = true)
            return
        }

        playTracks(
            tracks = tracks,
            startIndex = index,
            sourceTitle = sourceTitle,
            startPositionMs = startPositionMs,
        )
        if (!isPlaying) {
            scope.launch {
                val deadline = System.currentTimeMillis() + LOAD_WAIT_MS
                while (_state.value.isPreparing && System.currentTimeMillis() < deadline) {
                    delay(100)
                }
                pause()
            }
        }
    }

    private var dynamicQueueFetching = false
    @Volatile private var autoplayRevision = 0L

    private fun maybeExtendDynamicQueue(track: Track) {
        if (_state.value.sleepTimer.blocksAutoplay) return
        val revision = autoplayRevision
        val fetcher = onFetchRadioQueue ?: return
        if (settings?.settings?.value?.dynamicQueue != true) return
        if (track.localUri != null) return
        val remaining = queue.lastIndex - queueIndex
        if (remaining > 3) return
        if (dynamicQueueFetching) return
        dynamicQueueFetching = true
        val seed = queue.lastOrNull()?.takeIf { it.localUri == null } ?: track
        val myGeneration = generation
        scope.launch(Dispatchers.IO) {
            try {
                var related = runCatching { fetcher(seed) }.getOrDefault(emptyList())
                val existingIds = queue.mapTo(HashSet()) { it.id }
                var next = related.filterNot { it.id == seed.id || it.id in existingIds }.distinctBy { it.id }
                if (next.isEmpty() && seed.id != track.id) {
                    related = runCatching { fetcher(track) }.getOrDefault(emptyList())
                    next = related.filterNot { it.id == track.id || it.id in existingIds }.distinctBy { it.id }
                }
                if (next.isNotEmpty() && generation == myGeneration && _state.value.track?.id == track.id &&
                    revision == autoplayRevision && !_state.value.sleepTimer.blocksAutoplay
                ) {
                    addTracksToQueue(next, expectedTrackId = track.id, autoplayRevisionAtStart = revision)
                }
            } finally {
                dynamicQueueFetching = false
            }
        }
    }

    fun toggleShuffle() {
        val next = !_state.value.shuffle
        _state.update { it.copy(shuffle = next) }
        withController { it.shuffleModeEnabled = next }
        persist(force = true)
    }

    fun cycleRepeat() {
        val next = when (_state.value.repeatMode) {
            Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ALL
            Player.REPEAT_MODE_ALL -> Player.REPEAT_MODE_ONE
            else -> Player.REPEAT_MODE_OFF
        }
        preferredRepeatMode = next
        _state.update { it.copy(repeatMode = next) }
        publishSleepTimerPolicy()
        withController { it.repeatMode = _state.value.sleepTimer.effectiveRepeatMode(next) }
        persist(force = true)
    }

    fun playNext(track: Track) {
        addTrack(track, playNext = true)
    }

    fun addToQueue(track: Track) {
        addTrack(track, playNext = false)
    }

    private fun addTrack(track: Track, playNext: Boolean) {
        val c = controller
        if (queue.isEmpty() || c == null || !c.isConnected || (restored && c.mediaItemCount == 0)) {
            // The player is empty but the last session is still on screen: add
            // to that queue instead of replacing it with a single song.
            if (restored && queue.isNotEmpty()) {
                val mutable = queue.toMutableList()
                val insertAt = if (playNext) {
                    (queueIndex + 1).coerceIn(0, mutable.size)
                } else {
                    mutable.size
                }
                mutable.add(insertAt, track)
                queue = mutable
                _state.update { it.copy(queue = queue) }
                persist(force = true)
                _events.tryEmit(PlaybackEvent.Message(if (playNext) "Playing next" else "Added to queue"))
                return
            }
            playTracks(listOf(track), 0, "Queue")
            return
        }
        val myGeneration = generation
        scope.launch {
            loadingQueue {
                // A song may still be resolving when the listener adds another one.
                // Wait for it to load instead of replacing the session with the
                // newly added track.
                if (c.mediaItemCount == 0) {
                    val currentId = _state.value.track?.id
                    val loaded = currentId != null && awaitLoadedMedia(c, currentId, myGeneration)
                    if (!loaded) {
                        if (_state.value.track == null) playTracks(listOf(track), 0, "Queue")
                        return@launch
                    }
                }
                try {
                    val currentItem = c.currentMediaItem
                    val item = if (currentItem != null && currentItem.mediaId == track.id) {
                        currentItem.buildUpon().setMediaMetadata(
                            currentItem.mediaMetadata.buildUpon().setExtras(
                                Bundle(currentItem.mediaMetadata.extras ?: Bundle()).apply {
                                    putString(SLEEP_TIMER_ITEM_TOKEN, java.util.UUID.randomUUID().toString())
                                },
                            ).build(),
                        ).build()
                    } else {
                        track.toMediaItem(resolveAudio(track))
                    }
                    if (generation != myGeneration) return@launch
                    if (playNext) {
                        val controllerInsertAt = (c.currentMediaItemIndex + 1).coerceIn(0, c.mediaItemCount)
                        c.addMediaItem(controllerInsertAt, item)
                        val mutable = queue.toMutableList()
                        val insertAt = (queueIndex + 1).coerceIn(0, mutable.size)
                        mutable.add(insertAt, track)
                        queue = mutable
                    } else {
                        c.addMediaItem(item)
                        queue = queue + track
                    }
                    _state.update { it.copy(queue = queue) }
                    persist(force = true)
                    _events.tryEmit(PlaybackEvent.Message(if (playNext) "Playing next" else "Added to queue"))
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    _events.tryEmit(PlaybackEvent.Failure("Couldn't add “${track.title}” to the queue."))
                }
            }
        }
    }

    /**
     * Waits until the current song has finished loading into the player.
     * Returns false when playback moved on, failed, or took too long.
     */
    private suspend fun awaitLoadedMedia(
        c: MediaController,
        expectedTrackId: String,
        generationAtStart: Int,
    ): Boolean {
        val deadline = System.currentTimeMillis() + LOAD_WAIT_MS
        while (System.currentTimeMillis() < deadline) {
            if (generation != generationAtStart) return false
            if (_state.value.track?.id != expectedTrackId) return false
            if (c.mediaItemCount > 0) return true
            if (!_state.value.isPreparing) return false
            delay(80)
        }
        return c.mediaItemCount > 0
    }

    /**
     * Appends a group of follow-up songs without interrupting the current
     * song. [expectedTrackId] guards against a late radio response landing
     * after the listener already skipped or started something else.
     */
    fun addTracksToQueue(
        tracks: List<Track>,
        expectedTrackId: String? = null,
        playNext: Boolean = false,
        autoplayRevisionAtStart: Long = autoplayRevision,
    ) {
        fun canAppend(): Boolean = expectedTrackId == null ||
            (_state.value.track?.id == expectedTrackId && !_state.value.sleepTimer.blocksAutoplay &&
                autoplayRevisionAtStart == autoplayRevision)
        if (!canAppend()) return
        val candidates = tracks.distinctBy { it.id }
        if (candidates.isEmpty()) return
        val myGeneration = generation
        scope.launch {
            loadingQueue {
                val c = try {
                    awaitController()
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    return@launch
                }
                if (!canAppend()) {
                    return@launch
                }
                if (c.mediaItemCount == 0) {
                    if (expectedTrackId != null) {
                        // The song the listener picked is still resolving. Wait for
                        // it so the follow-up mix appends behind it instead of
                        // replacing it (which played the wrong song).
                        if (!awaitLoadedMedia(c, expectedTrackId, myGeneration)) return@launch
                    } else {
                        // Nothing is loaded yet: starting the collection is more
                        // useful than silently dropping it into an empty queue.
                        playTracks(candidates, 0, "Queue")
                        return@launch
                    }
                }

                val pending = candidates.filter { candidate ->
                    queue.none { it.id == candidate.id }
                }
                if (pending.isEmpty()) return@launch

                var added = 0
                // Resolving a whole playlist one song at a time is what made
                // "Add to queue" feel slow: every lookup is a network round trip.
                // Resolve in small parallel batches, then insert in playlist order.
                for (batch in pending.chunked(RESOLVE_BATCH)) {
                    if (generation != myGeneration) return@launch
                    if (!canAppend()) {
                        return@launch
                    }
                    val resolved = coroutineScope {
                        batch.map { track ->
                            async(Dispatchers.IO) {
                                if (generation != myGeneration) return@async null
                                runCatching { resolveAudio(track) }.getOrNull()?.let { track to it }
                            }
                        }
                    }
                    for (deferred in resolved) {
                        if (generation != myGeneration) return@launch
                        if (!canAppend()) {
                            return@launch
                        }
                        val pair = deferred.await() ?: continue
                        if (!canAppend() || generation != myGeneration) return@launch
                        val track = pair.first
                        val audio = pair.second
                        if (queue.any { it.id == track.id }) continue
                        try {
                            val item = track.toMediaItem(audio)
                            if (!canAppend() || generation != myGeneration) return@launch
                            if (playNext) {
                                val mediaAt = (c.currentMediaItemIndex + 1 + added)
                                    .coerceIn(0, c.mediaItemCount)
                                c.addMediaItem(mediaAt, item)
                                val mutable = queue.toMutableList()
                                val queueAt = (queueIndex + 1 + added).coerceIn(0, mutable.size)
                                mutable.add(queueAt, track)
                                queue = mutable
                            } else {
                                c.addMediaItem(item)
                                queue = queue + track
                            }
                            _state.update { it.copy(queue = queue) }
                            added++
                        } catch (e: CancellationException) {
                            throw e
                        } catch (e: Exception) {
                            // One unavailable song shouldn't drop the rest of the mix.
                        }
                    }
                }
                if (added > 0) {
                    persist(force = true)
                    _events.tryEmit(
                        PlaybackEvent.Message(
                            if (playNext) "Playing $added songs next" else "Added $added songs to the queue",
                        ),
                    )
                }
            }
        }
    }

    /** Moves an existing queue item, keeping the same song playing. */
    fun moveQueueItem(from: Int, to: Int) {
        if (from !in queue.indices || to !in queue.indices || from == to) return
        val next = queue.toMutableList().apply { add(to, removeAt(from)) }
        resyncQueue(next, QueueMath.indexAfterMove(queueIndex, from, to))
    }

    /** Moves a queue item to the slot right after the playing song. */
    fun playNextInQueue(index: Int) {
        if (index !in queue.indices || index == queueIndex) return
        moveQueueItem(index, QueueMath.playNextTarget(queueIndex, index))
    }

    fun removeFromQueue(index: Int) {
        if (index !in queue.indices) return
        if (index == queueIndex) sleepTimer.onTrackSkipped()
        val next = queue.toMutableList().apply { removeAt(index) }
        if (next.isEmpty()) {
            clearQueue()
            return
        }
        resyncQueue(
            next,
            QueueMath.indexAfterRemove(queueIndex, index, next.size),
            preserveCurrent = index != queueIndex,
        )
    }

    fun clearQueue() {
        sleepTimer.onTrackReplaced()
        generation++
        appendJob?.cancel()
        pendingItemToken = null
        intendedItemToken = null
        retriedTrackId = null
        restored = false
        finishAndRecordListen(positionOverride = null, completed = false)
        listenTracker.reset()
        queue = emptyList()
        queueIndex = -1
        _state.update {
            it.copy(
                track = null,
                queue = emptyList(),
                queueIndex = -1,
                isPlaying = false,
                isPreparing = false,
                isBuffering = false,
                positionMs = 0L,
                durationMs = 0L,
            )
        }
        playbackStore.clear()
        withController { c ->
            c.clearMediaItems()
            c.stop()
        }
        _events.tryEmit(PlaybackEvent.Message("Queue cleared"))
    }

    /**
     * Drops every upcoming item but leaves the playing song completely alone:
     * no stop, no re-prepare and no seek, so playback is never interrupted.
     */
    fun clearUpcoming() {
        if (queueIndex !in queue.indices) return
        // Keep an unresolved current item loading; its prefetch reads the trimmed queue.
        if (pendingItemToken == null) generation++
        val c = controller
        if (c != null && c.isConnected && c.mediaItemCount > 0) {
            val index = c.currentMediaItemIndex
            val count = c.mediaItemCount - index - 1
            if (count > 0) c.removeMediaItems(index + 1, c.mediaItemCount)
        }
        queue = queue.take(queueIndex + 1)
        _state.update { it.copy(queue = queue) }
        publishSleepTimerPolicy()
        persist(force = true)
        _events.tryEmit(PlaybackEvent.Message("Cleared upcoming songs"))
    }

    /**
     * Rebuilds the player's media items from an edited app queue. The current
     * song and its position are carried over so editing doesn't restart it.
     */
    private fun resyncQueue(next: List<Track>, nextIndex: Int, preserveCurrent: Boolean = true) {
        if (next.isEmpty()) {
            clearQueue()
            return
        }
        val position = controller?.takeIf { it.isConnected && it.mediaItemCount > 0 }
            ?.currentPosition
            ?: _state.value.positionMs
        playTracks(
            tracks = next,
            startIndex = nextIndex,
            sourceTitle = sourceTitle,
            startPositionMs = if (preserveCurrent) position else 0L,
            preservePlayback = preserveCurrent,
            keepSleepTimer = true,
        )
    }

    fun toggleLike(track: Track) {
        library.toggleLike(track)
    }

    private suspend fun awaitController(): MediaController {
        controller?.takeIf { it.isConnected && !serviceReleased }?.let { return it }
        val future = synchronized(this) {
            val stale = controller
            if (stale != null || serviceReleased) {
                // The service stopped (for example after the task was removed
                // while paused). Build a fresh connection for the next action.
                controller = null
                controllerFuture = buildController()
                serviceReleased = false
            }
            controllerFuture
        }
        return suspendCancellableCoroutine { continuation ->
            future.addListener(
                {
                    try {
                        continuation.resume(future.get())
                    } catch (e: Exception) {
                        continuation.resumeWithException(e)
                    }
                },
                ContextCompat.getMainExecutor(context),
            )
        }
    }

    /** Clears any accumulated in-flight listening time without interrupting playback. */
    fun resetListeningSession() {
        val track = _state.value.track
        val c = controller?.takeIf { it.isConnected }
        if (track != null && c != null && c.mediaItemCount > 0) {
            listenTracker.start(
                track = track,
                positionMs = c.currentPosition.coerceAtLeast(0L),
                isPlaying = c.isPlaying,
                nowMs = System.currentTimeMillis(),
                elapsedMs = SystemClock.elapsedRealtime(),
                knownDurationMs = safeDuration(c),
            )
        } else {
            listenTracker.reset()
        }
    }

    private fun finishAndRecordListen(
        positionOverride: Long?,
        completed: Boolean,
        knownDurationOverride: Long? = null,
    ) {
        val c = controller?.takeIf { it.isConnected }
        val position = positionOverride ?: c?.currentPosition ?: _state.value.positionMs
        val duration = knownDurationOverride ?: c?.let(::safeDuration) ?: _state.value.durationMs
        listenTracker.finishAndRecord(
            positionMs = position,
            completed = completed,
            elapsedMs = SystemClock.elapsedRealtime(),
            knownDurationMs = duration,
        )
    }

    private fun MediaItem.toTrackFallback(): Track? {
        val id = mediaId.takeIf { it.isNotBlank() } ?: return null
        val metadata = mediaMetadata
        return Track(
            id = id,
            title = metadata.title?.toString().orEmpty().ifBlank { "Unknown track" },
            artist = metadata.artist?.toString().orEmpty(),
            album = metadata.albumTitle?.toString(),
            durationMs = metadata.durationMs ?: 0L,
            thumbnailUrl = metadata.artworkUri?.toString(),
        )
    }

    private fun adoptControllerQueue(c: MediaController) {
        if (queue.isNotEmpty()) return
        val adopted = (0 until c.mediaItemCount).mapNotNull { index ->
            c.getMediaItemAt(index).toTrackFallback()
        }
        if (adopted.isEmpty()) return
        queue = adopted
        queueIndex = c.currentMediaItemIndex.coerceIn(0, adopted.lastIndex)
        sourceTitle = "YouTube Music"
        _state.update {
            it.copy(
                queue = queue,
                queueIndex = queueIndex,
                sourceTitle = sourceTitle,
                track = queue.getOrNull(queueIndex),
                streamDetails = c.currentMediaItem?.mediaMetadata?.streamDetails(),
            )
        }
    }

    private fun refresh() {
        val c = controller ?: return
        if (!c.isConnected) return
        if (pendingItemToken != null && c.currentMediaItem?.sleepItemToken() != pendingItemToken) return
        if (c.mediaItemCount == 0) {
            if (queue.isNotEmpty()) {
                // The service is gone but the last session is still on screen.
                restored = true
                _state.update {
                    it.copy(
                        isPlaying = false,
                        isPreparing = false,
                        isBuffering = false,
                        queue = queue,
                        queueIndex = queueIndex,
                        sourceTitle = sourceTitle,
                    )
                }
            }
            return
        }
        restored = false
        val item = c.currentMediaItem
        val track = item?.mediaId?.let { id ->
            queue.getOrNull(queueIndex)?.takeIf { it.id == id }
                ?: queue.firstOrNull { it.id == id }
                ?: Track(
                    id = id,
                    title = item.mediaMetadata.title?.toString().orEmpty(),
                    artist = item.mediaMetadata.artist?.toString().orEmpty(),
                    album = item.mediaMetadata.albumTitle?.toString(),
                    durationMs = item.mediaMetadata.durationMs ?: 0L,
                    thumbnailUrl = item.mediaMetadata.artworkUri?.toString(),
                )
        } ?: _state.value.track

        _state.update {
            it.copy(
                track = track,
                isPlaying = c.isPlaying,
                isBuffering = c.playbackState == Player.STATE_BUFFERING,
                positionMs = c.currentPosition.coerceAtLeast(0),
                durationMs = safeDuration(c),
                shuffle = c.shuffleModeEnabled,
                repeatMode = preferredRepeatMode,
                queue = queue.ifEmpty { it.queue },
                queueIndex = queueIndex,
                sourceTitle = sourceTitle,
                streamDetails = item?.mediaMetadata?.streamDetails(),
                volume = c.volume,
                muted = c.volume == 0f,
            )
        }
    }

    private fun safeDuration(c: MediaController): Long {
        val duration = c.duration
        return if (duration > 0 && duration != C.TIME_UNSET) {
            duration
        } else {
            _state.value.track?.durationMs ?: 0L
        }
    }

    /** Offline files and device audio take priority; network resolution is the fallback. */
    private suspend fun resolveAudio(track: Track, force: Boolean = false): ResolvedAudio {
        val local = downloads?.localAudio(track)
        if (local != null) return local
        val deviceUri = track.localUri?.takeIf { it.isNotBlank() }
        if (deviceUri != null) {
            return ResolvedAudio(
                url = deviceUri,
                bitrateKbps = null,
                format = "Local",
                note = "Device file",
            )
        }
        return resolver.resolve(track, force = force)
    }

    private fun MediaItem.sleepItemToken(): String? = mediaMetadata.extras?.getString(SLEEP_TIMER_ITEM_TOKEN)

    private suspend fun Track.toMediaItem(
        audio: ResolvedAudio,
        itemToken: String = java.util.UUID.randomUUID().toString(),
    ): MediaItem {
        // A retained cover keeps offline songs recognizable; otherwise use the
        // Spotify -> Apple iTunes -> YouTube Music lookup, never a video frame.
        val artwork = downloads?.coverUri(this)
            ?: coverArt?.cover(this)
            ?: Artwork.songArt(thumbnailUrl)
        val metadata = MediaMetadata.Builder()
            .setTitle(title)
            .setArtist(artist)
            .apply {
                album?.takeIf { it.isNotBlank() }?.let { setAlbumTitle(it) }
                if (durationMs > 0) setDurationMs(durationMs)
                artwork?.takeIf { it.isNotBlank() }?.let { setArtworkUri(Uri.parse(it)) }
                setExtras(
                    Bundle().apply {
                        putString(SLEEP_TIMER_ITEM_TOKEN, itemToken)
                        putStreamDetails(audio.asStreamDetails())
                    },
                )
            }
            .build()
        return MediaItem.Builder()
            .setMediaId(id)
            .setUri(audio.url)
            .apply { audio.mimeType?.let { setMimeType(it) } }
            .setMediaMetadata(metadata)
            .build()
    }

    private fun ResolvedAudio.asStreamDetails(): StreamDetails = StreamDetails(
        source = source.label,
        codec = format.takeIf { it.isNotBlank() },
        bitrateKbps = bitrateKbps,
        sampleRateHz = sampleRateHz,
        bitDepth = bitDepth,
        note = note,
    )

    private fun Bundle.putStreamDetails(details: StreamDetails) {
        putString(EXTRA_STREAM_SOURCE, details.source)
        putString(EXTRA_STREAM_CODEC, details.codec)
        if (details.bitrateKbps != null) putInt(EXTRA_STREAM_BITRATE_KBPS, details.bitrateKbps!!)
        if (details.sampleRateHz != null) putInt(EXTRA_STREAM_SAMPLE_RATE, details.sampleRateHz!!)
        if (details.bitDepth != null) putInt(EXTRA_STREAM_BIT_DEPTH, details.bitDepth!!)
        putString(EXTRA_STREAM_NOTE, details.note)
    }

    private fun MediaMetadata.streamDetails(): StreamDetails? {
        val extras = extras ?: return null
        val source = extras.getString(EXTRA_STREAM_SOURCE) ?: return null
        return StreamDetails(
            source = source,
            codec = extras.getString(EXTRA_STREAM_CODEC),
            bitrateKbps = if (extras.containsKey(EXTRA_STREAM_BITRATE_KBPS)) {
                extras.getInt(EXTRA_STREAM_BITRATE_KBPS)
            } else {
                null
            },
            sampleRateHz = if (extras.containsKey(EXTRA_STREAM_SAMPLE_RATE)) {
                extras.getInt(EXTRA_STREAM_SAMPLE_RATE)
            } else {
                null
            },
            bitDepth = if (extras.containsKey(EXTRA_STREAM_BIT_DEPTH)) {
                extras.getInt(EXTRA_STREAM_BIT_DEPTH)
            } else {
                null
            },
            note = extras.getString(EXTRA_STREAM_NOTE),
        )
    }

    private companion object {
        const val EXTRA_STREAM_SOURCE = "meoify.stream.source"
        const val EXTRA_STREAM_CODEC = "meoify.stream.codec"
        const val EXTRA_STREAM_BITRATE_KBPS = "meoify.stream.bitrate_kbps"
        const val EXTRA_STREAM_SAMPLE_RATE = "meoify.stream.sample_rate"
        const val EXTRA_STREAM_BIT_DEPTH = "meoify.stream.bit_depth"
        const val EXTRA_STREAM_NOTE = "meoify.stream.note"

        /** How many following tracks are resolved at the same time. */
        const val PARALLEL_PREFETCH = 3

        /** How many songs a bulk queue add resolves at once. */
        const val RESOLVE_BATCH = 6

        /** How long a queue edit waits for the current song to finish loading. */
        const val LOAD_WAIT_MS = 12_000L

        /** How many following tracks are tried when the selected one fails. */
        const val SKIP_WINDOW = 8

        /** Stop auto-advancing after this many failures in a row. */
        const val MAX_CONSECUTIVE_FAILURES = 3

        /** How often the playback position is written while music plays. */
        const val PERSIST_INTERVAL_MS = 5_000L

        /** Shortest listen that is still saved to the local history. */
        const val MIN_LISTEN_MS = 20_000L

        /** How often an active listening session is checkpointed while playing. */
        const val LISTEN_CHECKPOINT_INTERVAL_MS = 10_000L
    }
}
