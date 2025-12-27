package com.musicstreaming.worker.media.queue

import io.lettuce.core.RedisClient
import org.springframework.boot.context.properties.EnableConfigurationProperties
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration

@Configuration
@EnableConfigurationProperties(RedisQueueProperties::class, MediaQueueProperties::class)
class RedisQueueConfiguration {
    @Bean(destroyMethod = "shutdown")
    fun redisClient(properties: RedisQueueProperties): RedisClient {
        return RedisClient.create("redis://${properties.host}:${properties.port}")
    }
}
