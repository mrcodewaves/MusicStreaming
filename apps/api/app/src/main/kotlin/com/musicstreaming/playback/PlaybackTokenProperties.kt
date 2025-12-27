package com.musicstreaming.playback

import org.springframework.boot.context.properties.ConfigurationProperties

@ConfigurationProperties(prefix = "playback.token")
data class PlaybackTokenProperties(
    val issuer: String,
    val audience: String,
    val secret: String,
    val ttlSeconds: Long,
)
