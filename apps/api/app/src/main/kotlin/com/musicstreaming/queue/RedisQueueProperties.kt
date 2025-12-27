package com.musicstreaming.queue

import org.springframework.boot.context.properties.ConfigurationProperties

@ConfigurationProperties(prefix = "queue.redis")
data class RedisQueueProperties(
    val host: String,
    val port: Int,
)
