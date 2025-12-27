package com.musicstreaming.worker.media.queue

import org.springframework.boot.context.properties.ConfigurationProperties

@ConfigurationProperties(prefix = "queue.media")
data class MediaQueueProperties(
    val key: String,
    val processingKey: String,
    val dlqKey: String,
)
