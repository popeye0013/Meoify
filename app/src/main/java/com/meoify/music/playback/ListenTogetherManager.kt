package com.meoify.music.playback

import com.meoify.music.data.local.SettingsStore
import com.meoify.music.data.model.AccountInfo
import com.meoify.music.data.model.Track
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.Call
import okhttp3.Callback
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import java.io.IOException
import java.util.UUID

@Serializable
enum class SyncAction {
    PLAY,
    PAUSE,
    SEEK,
    CHANGE_TRACK,
    /** The shared play queue was reordered, trimmed or extended. */
    QUEUE,
    SYNC_STATE,
    JOIN_REQUEST,
    JOIN_ACCEPT,
    JOIN_REJECT,
    JOIN,
    LEAVE,
    PING,
    /** Ephemeral emoji reaction sent by any listener in the room. */
    REACTION,
    /** Short chat message sent in the room feed. */
    CHAT,
    /** Host toggled whether guests can control playback. */
    PERMISSIONS,
}

/**
 * A queue entry stripped down to what is needed to keep playback and the
 * up-next list in sync. Relay messages are capped at a few kilobytes, so the
 * full Track (with artwork, ids and flags) is too heavy for a whole playlist.
 */
@Serializable
data class SyncTrack(
    val id: String,
    val title: String,
    val artist: String = "",
    val durationMs: Long = 0L,
) {
    fun toTrack(): Track = Track(
        id = id,
        title = title,
        artist = artist,
        durationMs = durationMs,
    )

    companion object {
        fun from(track: Track): SyncTrack = SyncTrack(
            id = track.id,
            title = track.title,
            artist = track.artist,
            durationMs = track.durationMs,
        )
    }
}

@Serializable
data class SyncPayload(
    val senderId: String,
    val action: SyncAction,
    val track: Track? = null,
    val positionMs: Long = 0L,
    val isPlaying: Boolean = false,
    /** Shared queue window around [queueIndex], so every listener can skip. */
    val queue: List<SyncTrack> = emptyList(),
    /** Index of [track] inside [queue]. */
    val queueIndex: Int = -1,
    /** Display name of the listener who sent this message. */
    val senderName: String? = null,
    /** Public avatar URL from YouTube Music; local pictures are not uploaded. */
    val senderAvatarUrl: String? = null,
    /** Optional text payload for CHAT or emoji for REACTION. */
    val message: String? = null,
    /** Optional room playback permission flag (true = host only). */
    val hostControlsOnly: Boolean? = null,
    /** Target client ID for targeted actions like JOIN_ACCEPT / JOIN_REJECT. */
    val targetId: String? = null,
    val timestampMs: Long = System.currentTimeMillis(),
)

/** The identity shown to other listeners in a session. */
data class SessionProfile(
    val name: String,
    val avatarUrl: String? = null,
    /** Local file path for the signed-in device's own avatar. */
    val localAvatarPath: String? = null,
)

data class SessionPeer(
    val id: String,
    val name: String,
    val avatarUrl: String? = null,
    val isHost: Boolean = false,
    val lastSeenMs: Long = System.currentTimeMillis(),
)

data class SessionChatMessage(
    val id: String = UUID.randomUUID().toString(),
    val senderId: String,
    val senderName: String,
    val text: String,
    val isSystem: Boolean = false,
    val isReaction: Boolean = false,
    val timestampMs: Long = System.currentTimeMillis(),
)

data class SessionReaction(
    val id: String = UUID.randomUUID().toString(),
    val senderName: String,
    val emoji: String,
    val timestampMs: Long = System.currentTimeMillis(),
)

data class JoinRequest(
    val requesterId: String,
    val requesterName: String,
)

data class SessionState(
    val connected: Boolean = false,
    val isConnecting: Boolean = false,
    val roomCode: String? = null,
    val isHost: Boolean = false,
    val hostControlsOnly: Boolean = false,
    val statusMessage: String? = null,
    val error: String? = null,
    val selfName: String? = null,
    val selfAvatarUrl: String? = null,
    val selfLocalAvatarPath: String? = null,
    val peerName: String? = null,
    val peerAvatarUrl: String? = null,
    val peers: List<SessionPeer> = emptyList(),
    val messages: List<SessionChatMessage> = emptyList(),
    val latestReaction: SessionReaction? = null,
    val latencyMs: Long? = null,
    val chatBubbleEnabled: Boolean = false,
    val pendingJoinRequests: List<JoinRequest> = emptyList(),
)

class ListenTogetherManager(
    private val player: PlayerConnection,
    private val settings: SettingsStore,
    private val http: OkHttpClient = OkHttpClient(),
    private val relayServerBase: String = "https://ntfy.sh",
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    val clientId: String = UUID.randomUUID().toString()

    /**
     * YouTube Music account identity when signed in, otherwise the Meoify local
     * profile. Local avatar images stay on this device; only a public URL can be
     * shared with peers over the relay.
     */
    private fun currentProfile(): SessionProfile {
        val current = settings.settings.value
        val ytName = AccountInfo.realName(current.accountName)
        return if (current.ytCookies != null && ytName != null) {
            SessionProfile(
                name = ytName,
                avatarUrl = current.accountAvatarUrl?.takeIf { it.startsWith("http") },
            )
        } else {
            SessionProfile(
                name = current.localProfileName?.takeIf { it.isNotBlank() } ?: "Listener",
                localAvatarPath = current.localAvatarPath,
            )
        }
    }

    private val _session = MutableStateFlow(SessionState())
    val session: StateFlow<SessionState> = _session.asStateFlow()

    private var activeWebSocket: WebSocket? = null
    private var isApplyingRemoteUpdate = false
    private var lastObservedTrackId: String? = null
    private var lastObservedIsPlaying: Boolean = false
    private var lastObservedPositionMs: Long = 0L
    private var lastObservedQueueIds: List<String> = emptyList()
    private var heartbeatJob: Job? = null

    init {
        // Monitor player state to broadcast changes to peers
        scope.launch {
            player.state.collectLatest { state ->
                onLocalPlayerStateChange(state)
            }
        }
    }

    private fun topicForRoom(code: String): String = "meoify_sync_${code.trim()}"

    fun hostSession(code: String, hostControlsOnly: Boolean = false) {
        val cleanCode = code.trim()
        if (cleanCode.length < 4) return
        connectToRoom(cleanCode, isHost = true, hostControlsOnly = hostControlsOnly)
    }

    fun joinSession(code: String) {
        val cleanCode = code.trim()
        if (cleanCode.length < 4) return
        connectToRoom(cleanCode, isHost = false, hostControlsOnly = false)
    }

    private fun connectToRoom(code: String, isHost: Boolean, hostControlsOnly: Boolean = false) {
        disconnect()

        val profile = currentProfile()
        _session.update {
            it.copy(
                isConnecting = true,
                roomCode = code,
                isHost = isHost,
                hostControlsOnly = hostControlsOnly,
                statusMessage = "Connecting to session $code…",
                error = null,
                selfName = profile.name,
                selfAvatarUrl = profile.avatarUrl,
                selfLocalAvatarPath = profile.localAvatarPath,
                peerName = null,
                peerAvatarUrl = null,
                peers = emptyList(),
                messages = emptyList(),
                latestReaction = null,
                latencyMs = null,
            )
        }

        val topic = topicForRoom(code)
        val wsHost = relayServerBase
            .replace("http://", "ws://")
            .replace("https://", "wss://")
            .trimEnd('/')

        val wsUrl = "$wsHost/$topic/ws"
        val request = Request.Builder()
            .url(wsUrl)
            .build()

        activeWebSocket = http.newWebSocket(request, object : WebSocketListener() {
            override fun onOpen(webSocket: WebSocket, response: Response) {
                scope.launch {
                    if (isHost) {
                        _session.update {
                            it.copy(
                                connected = true,
                                isConnecting = false,
                                statusMessage = "Hosting session $code. Waiting for friends…",
                                error = null,
                            )
                        }
                        val state = player.state.value
                        broadcast(buildSyncPayload(SyncAction.SYNC_STATE, state))
                        startHostHeartbeat()
                    } else {
                        _session.update {
                            it.copy(
                                connected = false,
                                isConnecting = true,
                                statusMessage = "Waiting for host approval…",
                                error = null,
                            )
                        }
                        broadcast(
                            SyncPayload(
                                senderId = clientId,
                                action = SyncAction.JOIN_REQUEST,
                            )
                        )
                    }
                }
            }

            override fun onMessage(webSocket: WebSocket, text: String) {
                scope.launch {
                    handleIncomingMessage(text)
                }
            }

            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                scope.launch {
                    _session.update {
                        it.copy(
                            connected = false,
                            isConnecting = false,
                            error = "Connection failed: ${t.localizedMessage ?: "Network error"}",
                        )
                    }
                }
            }

            override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                scope.launch {
                    _session.update {
                        it.copy(connected = false, isConnecting = false, statusMessage = "Session closed")
                    }
                }
            }
        })
    }

    fun disconnect() {
        heartbeatJob?.cancel()
        heartbeatJob = null
        if (_session.value.connected) {
            broadcast(
                SyncPayload(
                    senderId = clientId,
                    action = SyncAction.LEAVE,
                )
            )
        }
        runCatching { activeWebSocket?.close(1000, "User left") }
        activeWebSocket = null
        _session.update { SessionState() }
    }

    fun broadcast(payload: SyncPayload) {
        val code = _session.value.roomCode ?: return
        val topic = topicForRoom(code)
        val url = "${relayServerBase.trimEnd('/')}/$topic"

        // Stamp every outgoing message with the current identity so peers can
        // show who is hosting and who joined without a separate handshake.
        val profile = currentProfile()
        val outgoing = payload.copy(
            senderName = payload.senderName ?: profile.name,
            senderAvatarUrl = payload.senderAvatarUrl ?: profile.avatarUrl,
        )
        val body = json.encodeToString(outgoing).toRequestBody("application/json".toMediaType())
        val req = Request.Builder()
            .url(url)
            .post(body)
            .build()

        http.newCall(req).enqueue(object : Callback {
            override fun onFailure(call: Call, e: IOException) {
                // Silently ignore transient relay post failures
            }

            override fun onResponse(call: Call, response: Response) {
                response.close()
            }
        })
    }

    fun canControlPlayback(): Boolean {
        val s = _session.value
        return !s.connected || !s.hostControlsOnly || s.isHost
    }

    fun acceptJoinRequest(requesterId: String) {
        val s = _session.value
        if (!s.connected || !s.isHost) return
        _session.update { current ->
            current.copy(
                pendingJoinRequests = current.pendingJoinRequests.filterNot { it.requesterId == requesterId },
            )
        }
        scope.launch {
            broadcast(
                SyncPayload(
                    senderId = clientId,
                    action = SyncAction.JOIN_ACCEPT,
                    targetId = requesterId,
                )
            )
            broadcast(buildSyncPayload(SyncAction.SYNC_STATE, player.state.value))
        }
    }

    fun rejectJoinRequest(requesterId: String) {
        val s = _session.value
        if (!s.connected || !s.isHost) return
        _session.update { current ->
            current.copy(
                pendingJoinRequests = current.pendingJoinRequests.filterNot { it.requesterId == requesterId },
            )
        }
        scope.launch {
            broadcast(
                SyncPayload(
                    senderId = clientId,
                    action = SyncAction.JOIN_REJECT,
                    targetId = requesterId,
                )
            )
        }
    }

    fun ignoreJoinRequest(requesterId: String) {
        _session.update { current ->
            current.copy(
                pendingJoinRequests = current.pendingJoinRequests.filterNot { it.requesterId == requesterId },
            )
        }
    }

    fun setChatBubbleEnabled(enabled: Boolean) {
        val s = _session.value
        if (!s.connected) return
        _session.update { it.copy(chatBubbleEnabled = enabled) }
    }

    fun setHostControlsOnly(enabled: Boolean) {
        val s = _session.value
        if (!s.connected || !s.isHost) return
        _session.update {
            it.copy(
                hostControlsOnly = enabled,
                statusMessage = if (enabled) "Host-only playback controls enabled" else "Everyone can control playback",
            )
        }
        appendMessage(
            SessionChatMessage(
                senderId = clientId,
                senderName = "Room",
                text = if (enabled) "Host locked playback controls" else "Everyone can control playback",
                isSystem = true,
            )
        )
        broadcast(
            SyncPayload(
                senderId = clientId,
                action = SyncAction.PERMISSIONS,
                hostControlsOnly = enabled,
            )
        )
    }

    fun syncEveryoneToHost() {
        val s = _session.value
        if (!s.connected || !s.isHost) return
        val state = player.state.value
        broadcast(buildSyncPayload(SyncAction.SYNC_STATE, state))
        _session.update { it.copy(statusMessage = "Sent live sync pulse to all listeners") }
    }

    fun sendReaction(emoji: String) {
        val clean = emoji.trim()
        if (!_session.value.connected || clean.isEmpty()) return
        val name = _session.value.selfName ?: currentProfile().name
        val reaction = SessionReaction(senderName = name, emoji = clean)
        _session.update { it.copy(latestReaction = reaction) }
        appendMessage(
            SessionChatMessage(
                senderId = clientId,
                senderName = name,
                text = clean,
                isReaction = true,
            )
        )
        broadcast(
            SyncPayload(
                senderId = clientId,
                action = SyncAction.REACTION,
                message = clean,
            )
        )
    }

    fun sendChatMessage(text: String) {
        val clean = text.trim()
        if (!_session.value.connected || clean.isEmpty()) return
        val name = _session.value.selfName ?: currentProfile().name
        appendMessage(
            SessionChatMessage(
                senderId = clientId,
                senderName = name,
                text = clean,
            )
        )
        broadcast(
            SyncPayload(
                senderId = clientId,
                action = SyncAction.CHAT,
                message = clean,
            )
        )
    }

    private fun appendMessage(msg: SessionChatMessage) {
        _session.update { state ->
            state.copy(messages = (state.messages + msg).takeLast(MAX_ROOM_MESSAGES))
        }
    }

    fun requestSyncWithHost() {
        broadcast(
            SyncPayload(
                senderId = clientId,
                action = SyncAction.JOIN,
            )
        )
        _session.update { it.copy(statusMessage = "Requesting state from host…") }
    }

    fun broadcastSeek(positionMs: Long) {
        broadcast(
            SyncPayload(
                senderId = clientId,
                action = SyncAction.SEEK,
                positionMs = positionMs,
            )
        )
    }

    internal fun handleIncomingMessage(rawText: String) {
        // ntfy wraps the payload as: {"id": "...", "event": "message", "message": "<SyncPayload JSON>"}
        val payloadJson = runCatching {
            val root = json.parseToJsonElement(rawText).jsonObject
            root["message"]?.jsonPrimitive?.content ?: rawText
        }.getOrDefault(rawText)

        val payload = runCatching {
            json.decodeFromString<SyncPayload>(payloadJson)
        }.getOrNull() ?: return

        // Ignore our own echo
        if (payload.senderId == clientId) return

        applyRemotePayload(payload)
    }

    private fun applyRemotePayload(payload: SyncPayload) {
        val now = System.currentTimeMillis()
        val measuredLatency = if (payload.timestampMs in 1..now) {
            (now - payload.timestampMs).takeIf { it < 10_000L }
        } else null

        _session.update { current ->
            val skipPeerUpdate = payload.action == SyncAction.JOIN_REQUEST ||
                payload.action == SyncAction.JOIN_ACCEPT ||
                payload.action == SyncAction.JOIN_REJECT
            val updatedPeers = when {
                skipPeerUpdate -> current.peers
                payload.action == SyncAction.LEAVE -> current.peers.filterNot { it.id == payload.senderId }
                else -> {
                    val peerName = payload.senderName?.takeIf { it.isNotBlank() }
                        ?: current.peers.find { it.id == payload.senderId }?.name
                        ?: "Listener"
                    val existing = current.peers.find { it.id == payload.senderId }
                    val isHostPeer = existing?.isHost == true ||
                        (!current.isHost && (payload.action == SyncAction.SYNC_STATE || payload.action == SyncAction.PING || payload.action == SyncAction.PERMISSIONS))
                    val updated = SessionPeer(
                        id = payload.senderId,
                        name = peerName,
                        avatarUrl = payload.senderAvatarUrl ?: existing?.avatarUrl,
                        isHost = isHostPeer,
                        lastSeenMs = now,
                    )
                    current.peers.filterNot { it.id == payload.senderId } + updated
                }
            }
            current.copy(
                peerName = if (skipPeerUpdate) current.peerName else (payload.senderName?.takeIf { it.isNotBlank() } ?: current.peerName),
                peerAvatarUrl = if (skipPeerUpdate) current.peerAvatarUrl else (payload.senderAvatarUrl ?: current.peerAvatarUrl),
                peers = updatedPeers,
                latencyMs = measuredLatency ?: current.latencyMs,
            )
        }

        // Chat & reactions do not touch the local player.
        when (payload.action) {
            SyncAction.REACTION -> {
                val emoji = payload.message?.takeIf { it.isNotBlank() } ?: return
                val sender = payload.senderName?.takeIf { it.isNotBlank() } ?: "Listener"
                _session.update {
                    it.copy(latestReaction = SessionReaction(senderName = sender, emoji = emoji))
                }
                appendMessage(
                    SessionChatMessage(
                        senderId = payload.senderId,
                        senderName = sender,
                        text = emoji,
                        isReaction = true,
                    )
                )
                return
            }

            SyncAction.CHAT -> {
                val text = payload.message?.takeIf { it.isNotBlank() } ?: return
                val sender = payload.senderName?.takeIf { it.isNotBlank() } ?: "Listener"
                appendMessage(
                    SessionChatMessage(
                        senderId = payload.senderId,
                        senderName = sender,
                        text = text,
                    )
                )
                return
            }

            SyncAction.PERMISSIONS -> {
                val locked = payload.hostControlsOnly ?: return
                _session.update {
                    it.copy(
                        hostControlsOnly = locked,
                        statusMessage = if (locked) "Host locked playback controls" else "Everyone can control playback",
                    )
                }
                appendMessage(
                    SessionChatMessage(
                        senderId = payload.senderId,
                        senderName = "Room",
                        text = if (locked) "Host locked playback controls" else "Everyone can control playback",
                        isSystem = true,
                    )
                )
                return
            }

            else -> Unit
        }

        isApplyingRemoteUpdate = true
        scope.launch {
            try {
                when (payload.action) {
                    SyncAction.JOIN_REQUEST -> {
                        if (_session.value.isHost) {
                            val requesterName = payload.senderName?.takeIf { it.isNotBlank() } ?: "Someone"
                            _session.update { current ->
                                val filtered = current.pendingJoinRequests.filterNot { it.requesterId == payload.senderId }
                                current.copy(
                                    pendingJoinRequests = filtered + JoinRequest(payload.senderId, requesterName),
                                )
                            }
                        }
                    }

                    SyncAction.JOIN_ACCEPT -> {
                        if (!_session.value.isHost && payload.targetId == clientId) {
                            _session.update {
                                it.copy(
                                    connected = true,
                                    isConnecting = false,
                                    statusMessage = "Joined session ${it.roomCode}!",
                                    error = null,
                                )
                            }
                            broadcast(
                                SyncPayload(
                                    senderId = clientId,
                                    action = SyncAction.JOIN,
                                )
                            )
                        }
                    }

                    SyncAction.JOIN_REJECT -> {
                        if (!_session.value.isHost && payload.targetId == clientId) {
                            activeWebSocket?.close(1000, "Rejected")
                            activeWebSocket = null
                            _session.update { SessionState(error = "Host declined your request to join") }
                        }
                    }

                    SyncAction.JOIN -> {
                        val sender = payload.senderName?.takeIf { it.isNotBlank() } ?: "A friend"
                        appendMessage(
                            SessionChatMessage(
                                senderId = payload.senderId,
                                senderName = "Room",
                                text = "$sender joined the room",
                                isSystem = true,
                            )
                        )
                        if (_session.value.isHost) {
                            val state = player.state.value
                            broadcast(buildSyncPayload(SyncAction.SYNC_STATE, state))
                            _session.update { it.copy(statusMessage = "$sender connected to your session!") }
                        }
                    }

                    SyncAction.SYNC_STATE -> {
                        payload.hostControlsOnly?.let { locked ->
                            _session.update { it.copy(hostControlsOnly = locked) }
                        }
                        val targetTrack = payload.track
                        if (targetTrack != null) {
                            applyPeerState(payload)
                            _session.update { it.copy(statusMessage = "Synced with host: ${targetTrack.title}") }
                        }
                    }

                    SyncAction.CHANGE_TRACK -> {
                        val targetTrack = payload.track
                        if (targetTrack != null) {
                            applyPeerState(payload)
                            _session.update { it.copy(statusMessage = "Track changed: ${targetTrack.title}") }
                        }
                    }

                    SyncAction.QUEUE -> {
                        if (payload.queue.isNotEmpty() || payload.track != null) {
                            applyPeerState(payload)
                            _session.update { it.copy(statusMessage = "Queue updated by peer") }
                        }
                    }

                    SyncAction.PLAY -> {
                        val state = player.state.value
                        val targetPos = compensatedPosition(payload)
                        if (payload.track != null && state.track?.id != payload.track.id) {
                            applyPeerState(payload.copy(positionMs = targetPos))
                        } else {
                            player.seekTo(targetPos)
                            if (!state.isPlaying) player.togglePlayPause()
                        }
                        _session.update { it.copy(statusMessage = "Playback resumed by peer") }
                    }

                    SyncAction.PAUSE -> {
                        player.seekTo(payload.positionMs)
                        if (player.state.value.isPlaying) player.pause()
                        _session.update { it.copy(statusMessage = "Playback paused by peer") }
                    }

                    SyncAction.SEEK -> {
                        player.seekTo(compensatedPosition(payload))
                        _session.update { it.copy(statusMessage = "Seeked by peer to ${payload.positionMs / 1000}s") }
                    }

                    SyncAction.PING -> {
                        payload.hostControlsOnly?.let { locked ->
                            _session.update { it.copy(hostControlsOnly = locked) }
                        }
                        // Check for significant drift (> 2.0 seconds) while playing
                        val currentPos = player.state.value.positionMs
                        val targetPos = compensatedPosition(payload)
                        if (kotlin.math.abs(currentPos - targetPos) > 2000) {
                            player.seekTo(targetPos)
                        }
                    }

                    SyncAction.LEAVE -> {
                        val sender = payload.senderName?.takeIf { it.isNotBlank() } ?: "A peer"
                        appendMessage(
                            SessionChatMessage(
                                senderId = payload.senderId,
                                senderName = "Room",
                                text = "$sender left the room",
                                isSystem = true,
                            )
                        )
                        _session.update { it.copy(statusMessage = "$sender left the room") }
                    }

                    SyncAction.REACTION, SyncAction.CHAT, SyncAction.PERMISSIONS -> Unit
                }
            } finally {
                delay(300)
                isApplyingRemoteUpdate = false
            }
        }
    }

    private fun compensatedPosition(payload: SyncPayload): Long {
        if (!payload.isPlaying || payload.timestampMs <= 0L) return payload.positionMs
        val delta = (System.currentTimeMillis() - payload.timestampMs).coerceIn(0L, 4_000L)
        return payload.positionMs + delta
    }

    private fun onLocalPlayerStateChange(state: PlayerUiState) {
        val queueIds = state.queue.map { it.id }
        val trackChanged = state.track != null && state.track.id != lastObservedTrackId
        val queueChanged = queueIds != lastObservedQueueIds
        val playStateChanged = state.isPlaying != lastObservedIsPlaying

        lastObservedTrackId = state.track?.id
        lastObservedIsPlaying = state.isPlaying
        lastObservedPositionMs = state.positionMs
        lastObservedQueueIds = queueIds

        if (!_session.value.connected || isApplyingRemoteUpdate || !canControlPlayback()) return

        when {
            trackChanged && state.track != null ->
                broadcast(buildSyncPayload(SyncAction.CHANGE_TRACK, state))

            queueChanged ->
                broadcast(buildSyncPayload(SyncAction.QUEUE, state))

            playStateChanged ->
                broadcast(
                    buildSyncPayload(
                        if (state.isPlaying) SyncAction.PLAY else SyncAction.PAUSE,
                        state,
                    ),
                )
        }
    }

    /**
     * The relay caps messages at a few kilobytes, so a whole playlist cannot be
     * sent every time a song changes. A window around the current song is
     * enough for the queue list and for skipping forwards and backwards, and a
     * fresh window is sent on every track change.
     */
    private fun queueWindow(state: PlayerUiState): Pair<List<SyncTrack>, Int> {
        val queue = state.queue
        if (queue.isEmpty()) return emptyList<SyncTrack>() to -1
        val index = state.queueIndex.coerceIn(0, queue.lastIndex)
        val from = (index - QUEUE_PREVIOUS_CONTEXT).coerceAtLeast(0)
        val to = (from + QUEUE_SYNC_LIMIT).coerceAtMost(queue.size)
        val window = queue.subList(from, to).map(SyncTrack::from)
        return window to (index - from)
    }

    private fun buildSyncPayload(action: SyncAction, state: PlayerUiState): SyncPayload {
        val (queue, index) = queueWindow(state)
        return SyncPayload(
            senderId = clientId,
            action = action,
            track = state.track,
            positionMs = state.positionMs,
            isPlaying = state.isPlaying,
            queue = queue,
            queueIndex = index,
            hostControlsOnly = _session.value.hostControlsOnly,
        )
    }

    /** Applies a peer's playback position, play state and shared queue. */
    private fun applyPeerState(payload: SyncPayload) {
        val remoteQueue = payload.queue.map { it.toTrack() }
        if (remoteQueue.isNotEmpty()) {
            val requested = payload.queueIndex
            val index = if (requested in remoteQueue.indices) {
                requested
            } else {
                val match = remoteQueue.indexOfFirst { it.id == payload.track?.id }
                if (match >= 0) match else 0
            }
            player.applySyncedQueue(
                tracks = remoteQueue,
                startIndex = index,
                sourceTitle = "MeoJam",
                startPositionMs = payload.positionMs,
                isPlaying = payload.isPlaying,
            )
            return
        }

        // Older peers only send the current song.
        val target = payload.track ?: return
        val state = player.state.value
        if (state.track?.id == target.id) {
            player.seekTo(payload.positionMs)
            if (payload.isPlaying && !state.isPlaying) {
                player.togglePlayPause()
            } else if (!payload.isPlaying && state.isPlaying) {
                player.pause()
            }
        } else {
            player.playTracks(
                tracks = listOf(target),
                startIndex = 0,
                sourceTitle = "MeoJam",
                startPositionMs = payload.positionMs,
            )
            if (!payload.isPlaying) {
                scope.launch {
                    delay(400)
                    player.pause()
                }
            }
        }
    }

    private fun startHostHeartbeat() {
        heartbeatJob?.cancel()
        heartbeatJob = scope.launch {
            while (true) {
                delay(8000)
                if (!_session.value.connected || !_session.value.isHost) break
                val state = player.state.value
                if (state.isPlaying && state.track != null) {
                    broadcast(
                        SyncPayload(
                            senderId = clientId,
                            action = SyncAction.PING,
                            positionMs = state.positionMs,
                            isPlaying = true,
                        )
                    )
                }
            }
        }
    }

    private companion object {
        /** How many queue entries are shared with peers at a time. */
        const val QUEUE_SYNC_LIMIT = 30

        /** How many already-played songs are kept before the current one. */
        const val QUEUE_PREVIOUS_CONTEXT = 5

        /** Maximum number of chat/system messages kept in memory per room. */
        const val MAX_ROOM_MESSAGES = 40
    }
}
