package com.musicstreaming.media.jobs

import com.fasterxml.jackson.databind.ObjectMapper
import com.musicstreaming.queue.MediaQueueProperties
import io.lettuce.core.RedisClient
import org.springframework.stereotype.Component
import java.time.Clock
import java.time.Instant
import java.util.UUID

@Component
class MediaJobQueue(
    private val redisClient: RedisClient,
    private val mediaQueueProperties: MediaQueueProperties,
    private val objectMapper: ObjectMapper,
    private val clock: Clock,
) {
    fun enqueueHlsPackageV1(
        trackId: UUID,
        assetId: UUID,
    ) {
        val job =
            MediaJob(
                type = MediaJobType.HLS_PACKAGE_V1,
                trackId = trackId.toString(),
                assetId = assetId.toString(),
                enqueuedAt = Instant.now(clock).toString(),
            )
        val json = objectMapper.writeValueAsString(job)

        redisClient.connect().use { conn ->
            conn.sync().lpush(mediaQueueProperties.key, json)
        }
    }
}
