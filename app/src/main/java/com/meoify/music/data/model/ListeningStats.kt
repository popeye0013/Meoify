package com.meoify.music.data.model

import kotlinx.serialization.Serializable

@Serializable
data class ListeningEvent(
    val trackId: String,
    val title: String,
    val artist: String,
    val album: String? = null,
    val albumId: String? = null,
    val thumbnailUrl: String? = null,
    val durationMs: Long = 0L,
    val listenedMs: Long = 0L,
    val timestampMs: Long = System.currentTimeMillis(),
    val sessionId: String? = null,
)
