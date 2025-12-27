package com.musicstreaming.queue

import org.springframework.boot.context.properties.ConfigurationProperties

@ConfigurationProperties(prefix = "queue.media")
data class MediaQueueProperties(
    val key: String,
)
