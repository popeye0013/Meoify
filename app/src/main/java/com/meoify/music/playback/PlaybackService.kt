package com.meoify.music.playback

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.media.AudioManager
import android.net.wifi.WifiManager
import android.os.Build
import android.os.Bundle
import android.os.PowerManager
import android.view.KeyEvent
import com.meoify.music.util.showTimedToast
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.Timeline
import androidx.media3.common.TrackSelectionParameters
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.datasource.cache.CacheDataSource
import androidx.media3.datasource.cache.LeastRecentlyUsedCacheEvictor
import androidx.media3.datasource.cache.SimpleCache
import androidx.media3.database.StandaloneDatabaseProvider
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.audio.DefaultAudioSink
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.exoplayer.upstream.DefaultLoadErrorHandlingPolicy
import java.io.File
import androidx.media3.session.CommandButton
import androidx.media3.session.DefaultMediaNotificationProvider
import androidx.media3.session.MediaNotification
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSession.ConnectionResult
import androidx.media3.session.MediaSessionService
import androidx.media3.session.SessionCommand
import androidx.media3.session.SessionResult
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import com.meoify.music.MainActivity
import com.meoify.music.MeoifyApplication
import com.meoify.music.R
import com.meoify.music.data.model.Track
import com.meoify.music.data.remote.InnerTube
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Hosts the ExoPlayer and the media session.
 *
 * The media session is also the source of the lockscreen and notification
 * controls, so the queue, the Like state and shuffle stay usable without the
 * activity being open.
 */
@OptIn(UnstableApi::class)
class PlaybackService : MediaSessionService() {

    private var mediaSession: MediaSession? = null
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val container get() = (application as MeoifyApplication).container

    /**
     * Shared switch for the PCM leveler. Renderers are built once, so toggling
     * normalization only flips this flag instead of rebuilding the player.
     */
    private val normalizationEnabled = AtomicBoolean(false)

    /** Owns the short-lived second player used for crossfade overlaps. */
    private var crossfade: CrossfadeController? = null
    private var settingsJob: Job? = null

    /** Track ids currently in Liked Music, mirrored from the library store. */
    private var likedIds: Set<String> = emptySet()

    /** Last button state pushed to the notification, to avoid needless rebuilds. */
    private var lastButtonState: Triple<Boolean, Boolean, Boolean>? = null

    /** Stops the service a moment after playback pauses in the background. */
    private var idleStopJob: Job? = null

    /** Keeps CPU & Wi-Fi awake while streaming with the screen off. */
    private var cpuWakeLock: PowerManager.WakeLock? = null
    private var wifiLock: WifiManager.WifiLock? = null

    private val likeCommand = SessionCommand(ACTION_TOGGLE_LIKE, Bundle.EMPTY)
    private val shuffleCommand = SessionCommand(ACTION_TOGGLE_SHUFFLE, Bundle.EMPTY)
    private val setDeviceCommand = SessionCommand(ACTION_SET_AUDIO_DEVICE, Bundle.EMPTY)

    override fun onCreate() {
        super.onCreate()

        val initialSettings = container.settings.settings.value
        normalizationEnabled.set(initialSettings.volumeNormalization)

        // YouTube's CDN rejects some stream URLs when the request carries
        // ExoPlayer's default user agent, and some hosts expect a browser
        // Referer/Origin. Use the same identity as the catalogue client so a
        // resolved URL keeps working when playback starts.
        val dataSourceFactory = DefaultHttpDataSource.Factory()
            .setUserAgent(InnerTube.USER_AGENT)
            .setConnectTimeoutMs(10_000)
            .setReadTimeoutMs(15_000)
            .setAllowCrossProtocolRedirects(true)
            .setDefaultRequestProperties(
                mapOf(
                    "Referer" to "https://music.youtube.com/",
                    "Origin" to "https://music.youtube.com",
                    "Accept-Encoding" to "identity",
                ),
            )

        val upstreamFactory = DefaultDataSource.Factory(this, dataSourceFactory)
        val cacheDataSourceFactory = CacheDataSource.Factory()
            .setCache(MediaStreamCache.get(this))
            .setUpstreamDataSourceFactory(upstreamFactory)
            .setFlags(CacheDataSource.FLAG_IGNORE_CACHE_ON_ERROR)

        val audioAttributes = AudioAttributes.Builder()
            .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
            .setUsage(C.USAGE_MEDIA)
            .build()

        // Instant start cushion (350ms) paired with a deep rolling buffer (45s–120s),
        // 15s back buffer, and 2s rebuffer cushion for smooth playback without stalls.
        fun newLoadControl() = DefaultLoadControl.Builder()
            .setBufferDurationsMs(
                45_000, // min buffer
                120_000, // max buffer
                350,    // start playback almost instantly on tap
                2_000,  // rebuild cushion after a rebuffer
            )
            .setBackBuffer(15_000, true)
            .setPrioritizeTimeOverSizeThresholds(true)
            .build()

        // Audio processors must never be shared between sinks, so every player
        // gets its own leveler reading the same live on/off flag.
        val renderersFactory = object : DefaultRenderersFactory(this) {
            override fun buildAudioSink(
                context: Context,
                enableFloatOutput: Boolean,
                enableAudioTrackPlaybackParams: Boolean,
            ): AudioSink? = DefaultAudioSink.Builder(context)
                // Standard 16-bit PCM ensures compatibility with older Bluetooth A2DP
                // speakers and legacy audio HALs that go silent with float PCM.
                .setEnableFloatOutput(false)
                .setEnableAudioTrackPlaybackParams(enableAudioTrackPlaybackParams)
                .setAudioProcessors(
                    arrayOf<AudioProcessor>(VolumeNormalizerAudioProcessor(normalizationEnabled)),
                )
                .build()
        }

        fun applyGapless(player: ExoPlayer, enabled: Boolean) {
            // Keep hardware audio offload disabled so playback routes reliably
            // to older Bluetooth speakers and A2DP devices without dropping audio.
            val preferences = TrackSelectionParameters.AudioOffloadPreferences.Builder()
                .setAudioOffloadMode(
                    TrackSelectionParameters.AudioOffloadPreferences.AUDIO_OFFLOAD_MODE_DISABLED,
                )
                .setIsGaplessSupportRequired(false)
                .build()
            player.trackSelectionParameters = player.trackSelectionParameters.buildUpon()
                .setAudioOffloadPreferences(preferences)
                .build()
        }

        fun buildPlayer(handleAudioFocus: Boolean): ExoPlayer {
            val built = ExoPlayer.Builder(this)
                // DefaultDataSource delegates file:// to FileDataSource and http(s)
                // to the configured YouTube-aware factory, so offline tracks and
                // network streams share one media source chain.
                .setMediaSourceFactory(
                    DefaultMediaSourceFactory(cacheDataSourceFactory)
                        .setLoadErrorHandlingPolicy(DefaultLoadErrorHandlingPolicy(5)),
                )
                .setLoadControl(newLoadControl())
                .setRenderersFactory(renderersFactory)
                // handleAudioFocus = true: Media3 ducks on transient focus loss
                // (calls, notifications) and pauses on permanent loss. The
                // crossfade player shares the stream and must not request focus.
                .setAudioAttributes(audioAttributes, handleAudioFocus)
                // Pauses automatically when headphones/headset are disconnected.
                .setHandleAudioBecomingNoisy(true)
                .setWakeMode(if (handleAudioFocus) C.WAKE_MODE_NETWORK else C.WAKE_MODE_NONE)
                .build()
            val current = container.settings.settings.value
            applyGapless(built, current.gaplessEnabled && current.crossfadeSeconds == 0)
            return built
        }

        val player = buildPlayer(handleAudioFocus = true)
        if (player.audioSessionId > 0) {
            container.audioEngine.attachSession(player.audioSessionId)
        }

        val sleepTimerPlayback = container.player.sleepTimerPlayback
        // Remember which timer actually armed ExoPlayer. A delayed end callback
        // must never complete a replacement timer selected in the meantime.
        var pauseAtEndToken: Long? = null
        var applyingRepeatPolicy = false
        // STATE_ENDED can survive a playlist replacement until prepare arrives.
        // Only recover/finish the installed window that actually reported ending.
        var endedWindowUid: Any? = null

        fun applyRepeatPolicy(mode: Int) {
            if (player.repeatMode == mode) return
            applyingRepeatPolicy = true
            try {
                player.repeatMode = mode
            } finally {
                applyingRepeatPolicy = false
            }
        }

        fun itemToken(item: MediaItem?): String? =
            item?.mediaMetadata?.extras?.getString(SLEEP_TIMER_ITEM_TOKEN)

        fun updateEndOfTrackArming() {
            val policy = sleepTimerPlayback.value
            val canArm = policy.canArmEndOfTrack(itemToken(player.currentMediaItem))
            pauseAtEndToken = policy.timer.token.takeIf { canArm }
            // The UI may already show the next requested song while the service
            // still holds the old one. Only the intended queue item may arm it.
            player.setPauseAtEndOfMediaItems(canArm)
        }

        fun completeBoundaryTimer(token: Long) {
            val policy = sleepTimerPlayback.value
            val timer = policy.timer
            if (!timer.isBoundary || timer.token != token) return
            if (timer.option == SleepTimerOption.EndOfTrack &&
                !policy.canArmEndOfTrack(itemToken(player.currentMediaItem))
            ) return
            // Stop the actual service player, including while buffering, before
            // clearing the guard can restore repeat or permit another overlap.
            player.pause()
            crossfade?.cancel()
            container.player.completeSleepTimer(token)
        }

        fun currentWindowUid(): Any? {
            val timeline = player.currentTimeline
            if (timeline.isEmpty) return null
            return timeline.getWindow(player.currentMediaItemIndex, Timeline.Window()).uid
        }

        fun reconcileEndedQueue() {
            val policy = sleepTimerPlayback.value
            if (policy.timer.option != SleepTimerOption.EndOfQueue ||
                player.playbackState != Player.STATE_ENDED ||
                endedWindowUid == null || endedWindowUid != currentWindowUid()
            ) return

            if (!policy.canFinishQueue) return
            val actualItemTokens = (0 until player.mediaItemCount).map { index ->
                itemToken(player.getMediaItemAt(index))
            }
            // A zero pending count does not acknowledge controller commands.
            // Match the entire ordered occurrence snapshot before acting, even
            // when a queue edit leaves the last item's token unchanged.
            if (!policy.hasSettledQueue(actualItemTokens)) return

            // A boundary policy can arrive before its collector applies repeat.
            // Do not mistake a repeat-all wrap for an unplayed queue successor.
            applyRepeatPolicy(Player.REPEAT_MODE_OFF)
            if (player.hasNextMediaItem()) {
                if (player.playWhenReady) {
                    // Appending to an ended player does not restart it. Retain
                    // its existing intent rather than overriding a user pause.
                    endedWindowUid = null
                    player.seekToNextMediaItem()
                    player.prepare()
                }
                return
            }

            completeBoundaryTimer(policy.timer.token)
        }

        fun completeEndedTimer() {
            if (player.playbackState != Player.STATE_ENDED) return
            val policy = sleepTimerPlayback.value
            when (policy.timer.option) {
                SleepTimerOption.EndOfTrack -> {
                    if (pauseAtEndToken == policy.timer.token &&
                        endedWindowUid != null && endedWindowUid == currentWindowUid() &&
                        policy.canArmEndOfTrack(itemToken(player.currentMediaItem))
                    ) {
                        completeBoundaryTimer(policy.timer.token)
                    }
                }
                SleepTimerOption.EndOfQueue -> reconcileEndedQueue()
                else -> Unit
            }
        }

        player.addListener(object : Player.Listener {
            override fun onPlayWhenReadyChanged(playWhenReady: Boolean, reason: Int) {
                if (!playWhenReady &&
                    reason == Player.PLAY_WHEN_READY_CHANGE_REASON_END_OF_MEDIA_ITEM
                ) {
                    pauseAtEndToken?.let { token ->
                        if (sleepTimerPlayback.value.canArmEndOfTrack(itemToken(player.currentMediaItem))) {
                            completeBoundaryTimer(token)
                        }
                    }
                }
                if (playWhenReady) reconcileEndedQueue()
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                // A listener may have sought during an earlier callback in the
                // same batch, so consult the live state rather than a stale event.
                endedWindowUid = if (player.playbackState == Player.STATE_ENDED) currentWindowUid() else null
                if (playbackState == Player.STATE_ENDED) completeEndedTimer()
            }

            override fun onRepeatModeChanged(repeatMode: Int) {
                // External controllers can also request repeat. Boundary timers
                // temporarily override it without changing the saved preference.
                if (applyingRepeatPolicy) return
                if (sleepTimerPlayback.value.timer.isBoundary) {
                    applyRepeatPolicy(Player.REPEAT_MODE_OFF)
                } else {
                    container.player.updateRepeatPreference(repeatMode)
                }
            }

            override fun onAudioSessionIdChanged(audioSessionId: Int) {
                if (audioSessionId > 0) {
                    container.audioEngine.attachSession(audioSessionId)
                }
            }

            override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                updateEndOfTrackArming()
                // The heart follows the current song.
                refreshMediaButtons()
            }

            override fun onTimelineChanged(timeline: Timeline, reason: Int) {
                // Track timers only re-arm here: a replacement can retain the
                // ended state until prepare. Queue reconciliation additionally
                // requires the window that actually reported STATE_ENDED.
                updateEndOfTrackArming()
                // The policy's expected snapshot may precede its controller commands.
                // Retry once the service's timeline catches up, without waiting
                // for another policy emission or playback-state transition.
                reconcileEndedQueue()
            }

            override fun onIsPlayingChanged(isPlaying: Boolean) {
                // A pause or an error must never leave a hidden second stream
                // playing over the notification's player.
                if (!isPlaying) crossfade?.cancel()
                refreshMediaButtons()
                if (isPlaying) {
                    idleStopJob?.cancel()
                    acquirePlaybackLocks()
                } else {
                    releasePlaybackLocks()
                    scheduleIdleStop()
                }
            }

            override fun onPositionDiscontinuity(
                oldPosition: Player.PositionInfo,
                newPosition: Player.PositionInfo,
                reason: Int,
            ) {
                // Seeks and skips are explicit user actions; drop any overlap.
                if (reason == Player.DISCONTINUITY_REASON_SEEK ||
                    reason == Player.DISCONTINUITY_REASON_SEEK_ADJUSTMENT
                ) {
                    crossfade?.cancel()
                }
                val departingTarget = sleepTimerPlayback.value.canArmEndOfTrack(itemToken(oldPosition.mediaItem))
                if (reason == Player.DISCONTINUITY_REASON_SEEK && departingTarget) {
                    val changedWindow = if (oldPosition.windowUid != null || newPosition.windowUid != null) {
                        oldPosition.windowUid != newPosition.windowUid
                    } else {
                        oldPosition.mediaItemIndex != newPosition.mediaItemIndex
                    }
                    val changedPeriod = if (oldPosition.periodUid != null || newPosition.periodUid != null) {
                        oldPosition.periodUid != newPosition.periodUid
                    } else {
                        oldPosition.periodIndex != newPosition.periodIndex
                    }
                    if (changedWindow || changedPeriod) container.player.sleepTimerTrackSkipped()
                } else if (reason == Player.DISCONTINUITY_REASON_REMOVE && departingTarget &&
                    itemToken(oldPosition.mediaItem) != itemToken(newPosition.mediaItem)
                ) {
                    // A same-item reload can replace timeline UIDs but retains
                    // its queue token. Removing the target, even when the next
                    // entry is the same song, must cancel the track timer.
                    container.player.sleepTimerTrackSkipped()
                }
            }

            override fun onShuffleModeEnabledChanged(shuffleModeEnabled: Boolean) {
                refreshMediaButtons()
            }
        })

        crossfade = CrossfadeController(
            primary = player,
            createSecondary = { buildPlayer(handleAudioFocus = false) },
            settings = container.settings.settings,
            sleepTimerPlayback = sleepTimerPlayback,
            scope = scope,
        )

        // Service-owned Main.immediate collection shares the lifetime of the
        // player and is cancelled by scope.cancel() during service teardown.
        scope.launch {
            sleepTimerPlayback.collect { policy ->
                if (policy.timer.isBoundary) crossfade?.cancel()
                // Media3 1.8.0 pauses before advancing the playing window and
                // reports END_OF_MEDIA_ITEM; EndOfQueue must not pause each song.
                updateEndOfTrackArming()
                applyRepeatPolicy(policy.effectiveRepeatMode)
                // Finish only after loaders settle and the service acknowledges
                // the committed snapshot; recover a late-loaded successor first.
                completeEndedTimer()
            }
        }

        // Settings take effect on the next PCM buffer / renderer configuration,
        // without rebuilding the player or dropping the current queue.
        var lastGapless: Boolean? = null
        settingsJob = scope.launch {
            container.settings.settings.collect { state ->
                normalizationEnabled.set(state.volumeNormalization)
                val effective = state.gaplessEnabled && state.crossfadeSeconds == 0
                if (lastGapless != effective) {
                    applyGapless(player, effective)
                    lastGapless = effective
                }
            }
        }

        val sessionActivity = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val callback = object : MediaSession.Callback {
            override fun onConnect(
                session: MediaSession,
                controller: MediaSession.ControllerInfo,
            ): ConnectionResult {
                val appSettings = container.settings.settings.value
                val isInternalOrSystem =
                    controller.packageName == packageName ||
                        controller.packageName == "com.android.systemui"
                if (!appSettings.continueOnConnectedDevices && !isInternalOrSystem) {
                    return ConnectionResult.reject()
                }
                // Custom commands must be advertised to controllers, otherwise
                // the notification drops the Like and Shuffle buttons.
                val commands = ConnectionResult.DEFAULT_SESSION_COMMANDS.buildUpon()
                    .add(likeCommand)
                    .add(shuffleCommand)
                    .add(setDeviceCommand)
                    .build()
                return ConnectionResult.AcceptedResultBuilder(session)
                    .setAvailableSessionCommands(commands)
                    .build()
            }

            override fun onMediaButtonEvent(
                session: MediaSession,
                controllerInfo: MediaSession.ControllerInfo,
                intent: Intent,
            ): Boolean {
                val appSettings = container.settings.settings.value
                if (!appSettings.allowExternalDevicesPlayback &&
                    controllerInfo.packageName != packageName &&
                    !session.player.isPlaying
                ) {
                    val keyEvent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        intent.getParcelableExtra(Intent.EXTRA_KEY_EVENT, KeyEvent::class.java)
                    } else {
                        @Suppress("DEPRECATION")
                        intent.getParcelableExtra(Intent.EXTRA_KEY_EVENT)
                    }
                    val code = keyEvent?.keyCode
                    if (code == KeyEvent.KEYCODE_MEDIA_PLAY ||
                        code == KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE ||
                        code == KeyEvent.KEYCODE_HEADSETHOOK
                    ) {
                        return true // Consume without starting playback
                    }
                }
                return super.onMediaButtonEvent(session, controllerInfo, intent)
            }

            override fun onCustomCommand(
                session: MediaSession,
                controller: MediaSession.ControllerInfo,
                customCommand: SessionCommand,
                args: Bundle,
            ): ListenableFuture<SessionResult> = when (customCommand.customAction) {
                ACTION_TOGGLE_LIKE -> {
                    toggleLike()
                    Futures.immediateFuture(SessionResult(SessionResult.RESULT_SUCCESS))
                }

                ACTION_TOGGLE_SHUFFLE -> {
                    toggleShuffle()
                    Futures.immediateFuture(SessionResult(SessionResult.RESULT_SUCCESS))
                }

                ACTION_SET_AUDIO_DEVICE -> {
                    val id = args.getInt(EXTRA_AUDIO_DEVICE_ID, -1)
                    val audio = getSystemService(Context.AUDIO_SERVICE) as AudioManager
                    val device = runCatching { audio.getDevices(AudioManager.GET_DEVICES_OUTPUTS) }
                        .getOrDefault(emptyArray())
                        .firstOrNull { it.id == id }
                    val exoPlayer = mediaSession?.player as? ExoPlayer
                    if (device != null && exoPlayer != null) {
                        exoPlayer.setPreferredAudioDevice(device)
                        Futures.immediateFuture(SessionResult(SessionResult.RESULT_SUCCESS))
                    } else {
                        Futures.immediateFuture(SessionResult(SessionResult.RESULT_ERROR_UNKNOWN))
                    }
                }

                else -> super.onCustomCommand(session, controller, customCommand, args)
            }
        }

        mediaSession = MediaSession.Builder(this, player)
            .setSessionActivity(sessionActivity)
            .setCallback(callback)
            .setMediaButtonPreferences(buildPreferences())
            .build()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            val channel = nm.getNotificationChannel(DefaultMediaNotificationProvider.DEFAULT_CHANNEL_ID)
            if (channel == null) {
                nm.createNotificationChannel(
                    NotificationChannel(
                        DefaultMediaNotificationProvider.DEFAULT_CHANNEL_ID,
                        "Playback",
                        NotificationManager.IMPORTANCE_LOW,
                    ).apply {
                        lockscreenVisibility = Notification.VISIBILITY_PUBLIC
                    },
                )
            } else {
                channel.lockscreenVisibility = Notification.VISIBILITY_PUBLIC
                nm.createNotificationChannel(channel)
            }
        }
        val baseProvider = DefaultMediaNotificationProvider(this).apply {
            setSmallIcon(R.drawable.ic_notification)
        }
        val pinnedProvider = object : MediaNotification.Provider {
            override fun createNotification(
                mediaSession: MediaSession,
                mediaButtonPreferences: com.google.common.collect.ImmutableList<CommandButton>,
                actionFactory: MediaNotification.ActionFactory,
                onNotificationChangedCallback: MediaNotification.Provider.Callback,
            ): MediaNotification {
                val created = baseProvider.createNotification(
                    mediaSession,
                    mediaButtonPreferences,
                    actionFactory,
                    onNotificationChangedCallback,
                )
                created.notification.apply {
                    visibility = Notification.VISIBILITY_PUBLIC
                    if (container.settings.settings.value.pinMediaPlayer || mediaSession.player.isPlaying) {
                        flags = flags or Notification.FLAG_ONGOING_EVENT or Notification.FLAG_NO_CLEAR
                    }
                }
                return created
            }

            override fun handleCustomCommand(
                session: MediaSession,
                action: String,
                extras: Bundle,
            ): Boolean = baseProvider.handleCustomCommand(session, action, extras)
        }
        setMediaNotificationProvider(pinnedProvider)

        // Watching the library keeps the notification heart in step with likes
        // made in the app (or mirrored from YouTube Music).
        scope.launch {
            container.library.library.collect { data ->
                likedIds = data.liked.mapTo(HashSet()) { it.id }
                refreshMediaButtons()
            }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        super.onStartCommand(intent, flags, startId)
        return START_STICKY
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? = mediaSession

    override fun onTaskRemoved(rootIntent: Intent?) {
        val player = mediaSession?.player
        val pinPlayer = container.settings.settings.value.pinMediaPlayer
        // Only genuinely playing audio (or Pin media player enabled) keeps the
        // service alive after the task is removed.
        if (player == null || player.mediaItemCount == 0 || (!player.playWhenReady && !pinPlayer)) {
            container.player.saveSnapshotNow()
            pauseAllPlayersAndStopSelf()
        }
    }

    /**
     * A pause in the background stops the foreground service after a short
     * grace period unless "Pin media player" is enabled.
     */
    private fun scheduleIdleStop() {
        if (container.inForeground) return
        idleStopJob?.cancel()
        idleStopJob = scope.launch {
            delay(IDLE_STOP_DELAY_MS)
            val player = mediaSession?.player ?: return@launch
            if (container.settings.settings.value.pinMediaPlayer && player.mediaItemCount > 0) {
                return@launch
            }
            if (player.isPlaying || player.playbackState == Player.STATE_BUFFERING) return@launch
            if (container.inForeground) return@launch
            container.player.saveSnapshotNow()
            pauseAllPlayersAndStopSelf()
        }
    }

    override fun onDestroy() {
        releasePlaybackLocks()
        crossfade?.dispose()
        crossfade = null
        settingsJob?.cancel()
        scope.cancel()
        mediaSession?.run {
            player.release()
            release()
        }
        mediaSession = null
        super.onDestroy()
    }

    // ------------------------------------------------------------ media buttons

    private fun currentTrack(): Track? {
        val mediaItem = mediaSession?.player?.currentMediaItem ?: return null
        val id = mediaItem.mediaId.takeIf { it.isNotBlank() } ?: return null
        // The app's own state has the richest metadata (album, artwork, ...).
        container.player.state.value.track?.takeIf { it.id == id }?.let { return it }
        val metadata = mediaItem.mediaMetadata
        return Track(
            id = id,
            title = metadata.title?.toString()?.takeIf { it.isNotBlank() } ?: "Unknown track",
            artist = metadata.artist?.toString().orEmpty(),
            album = metadata.albumTitle?.toString()?.takeIf { it.isNotBlank() },
            durationMs = metadata.durationMs ?: 0L,
            thumbnailUrl = metadata.artworkUri?.toString(),
        )
    }

    private fun buildPreferences(): List<CommandButton> {
        val track = currentTrack()
        val liked = track != null && track.id in likedIds
        val shuffle = mediaSession?.player?.shuffleModeEnabled == true
        return listOf(
            CommandButton.Builder(
                if (liked) CommandButton.ICON_HEART_FILLED else CommandButton.ICON_HEART_UNFILLED,
            )
                .setSessionCommand(likeCommand)
                .setDisplayName(if (liked) "Remove from Liked Music" else "Like")
                .setEnabled(track != null)
                .build(),
            CommandButton.Builder(
                if (shuffle) CommandButton.ICON_SHUFFLE_ON else CommandButton.ICON_SHUFFLE_OFF,
            )
                .setSessionCommand(shuffleCommand)
                .setDisplayName(if (shuffle) "Turn shuffle off" else "Turn shuffle on")
                .build(),
        )
    }

    private fun refreshMediaButtons() {
        val session = mediaSession ?: return
        val track = currentTrack()
        val liked = track != null && track.id in likedIds
        val shuffle = session.player.shuffleModeEnabled
        val state = Triple(liked, shuffle, track != null)
        if (state == lastButtonState) return
        lastButtonState = state
        val preferences = buildPreferences()
        session.setMediaButtonPreferences(preferences)
        // The session-wide call refreshes the notification. Calling it for
        // each controller as well makes the platform session (the lockscreen
        // and system media controls) redraw its custom actions right away
        // instead of waiting for the next playback state change.
        for (controller in session.connectedControllers) {
            session.setMediaButtonPreferences(controller, preferences)
        }
    }

    private fun acquirePlaybackLocks() {
        if (cpuWakeLock == null) {
            val pm = getSystemService(Context.POWER_SERVICE) as PowerManager
            cpuWakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "Meoify:PlaybackWakeLock").apply {
                setReferenceCounted(false)
            }
        }
        if (cpuWakeLock?.isHeld == false) {
            runCatching { cpuWakeLock?.acquire(60 * 60 * 1000L) }
        }
        if (wifiLock == null) {
            val wm = applicationContext.getSystemService(Context.WIFI_SERVICE) as WifiManager
            @Suppress("DEPRECATION")
            val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                WifiManager.WIFI_MODE_FULL_LOW_LATENCY
            } else {
                WifiManager.WIFI_MODE_FULL_HIGH_PERF
            }
            wifiLock = wm.createWifiLock(mode, "Meoify:PlaybackWifiLock").apply {
                setReferenceCounted(false)
            }
        }
        if (wifiLock?.isHeld == false) {
            runCatching { wifiLock?.acquire() }
        }
    }

    private fun releasePlaybackLocks() {
        if (cpuWakeLock?.isHeld == true) {
            runCatching { cpuWakeLock?.release() }
        }
        if (wifiLock?.isHeld == true) {
            runCatching { wifiLock?.release() }
        }
    }

    private fun toggleLike() {
        val track = currentTrack() ?: return
        val wasLiked = track.id in likedIds
        scope.launch {
            if (container.repository.signedIn) {
                val ok = runCatching { container.ytLibrary.setLiked(track, !wasLiked) }
                    .getOrDefault(false)
                if (!ok) {
                    this@PlaybackService.showTimedToast(
                        "Couldn't update Liked Music on YouTube Music",
                    )
                }
            } else {
                container.library.toggleLike(track)
            }
        }
    }

    private fun toggleShuffle() {
        val player = mediaSession?.player ?: return
        player.shuffleModeEnabled = !player.shuffleModeEnabled
    }

    companion object {
        const val ACTION_TOGGLE_LIKE = "com.meoify.music.action.TOGGLE_LIKE"
        const val ACTION_TOGGLE_SHUFFLE = "com.meoify.music.action.TOGGLE_SHUFFLE"
        const val ACTION_SET_AUDIO_DEVICE = "com.meoify.music.action.SET_AUDIO_DEVICE"
        const val EXTRA_AUDIO_DEVICE_ID = "com.meoify.music.extra.AUDIO_DEVICE_ID"

        /** Grace period before a background pause tears the service down (10 minutes). */
        const val IDLE_STOP_DELAY_MS = 10 * 60_000L
    }
}

@UnstableApi
private object MediaStreamCache {
    private const val MAX_CACHE_BYTES = 128L * 1024L * 1024L

    @Volatile
    private var instance: SimpleCache? = null

    fun get(context: Context): SimpleCache = instance ?: synchronized(this) {
        instance ?: SimpleCache(
            File(context.applicationContext.cacheDir, "media_cache"),
            LeastRecentlyUsedCacheEvictor(MAX_CACHE_BYTES),
            StandaloneDatabaseProvider(context.applicationContext),
        ).also { instance = it }
    }
}
