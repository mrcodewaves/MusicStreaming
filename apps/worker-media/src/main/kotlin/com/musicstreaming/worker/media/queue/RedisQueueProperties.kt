package com.musicstreaming.worker.media.queue

import org.springframework.boot.context.properties.ConfigurationProperties

@ConfigurationProperties(prefix = "queue.redis")
data class RedisQueueProperties(
    val host: String,
    val port: Int,
)
