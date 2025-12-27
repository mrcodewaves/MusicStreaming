package com.musicstreaming.worker.media.jobs

import com.fasterxml.jackson.databind.ObjectMapper
import com.musicstreaming.worker.media.config.WorkerMediaProperties
import com.musicstreaming.worker.media.queue.MediaQueueProperties
import io.lettuce.core.RedisClient
import io.lettuce.core.api.sync.RedisCommands
import jakarta.annotation.PreDestroy
import org.slf4j.LoggerFactory
import org.springframework.boot.context.event.ApplicationReadyEvent
import org.springframework.context.event.EventListener
import org.springframework.stereotype.Component
import java.time.Instant
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

@Component
class MediaJobWorker(
    private val redisClient: RedisClient,
    private val mediaQueueProperties: MediaQueueProperties,
    private val objectMapper: ObjectMapper,
    private val processor: MediaJobProcessor,
    private val workerMediaProperties: WorkerMediaProperties,
) {
    private val log = LoggerFactory.getLogger(javaClass)
    private val executor = Executors.newSingleThreadExecutor { r -> Thread(r, "media-job-worker") }

    @Volatile
    private var running = true

    @EventListener(ApplicationReadyEvent::class)
    fun start() {
        executor.submit {
            redisClient.connect().use { conn ->
                val redis: RedisCommands<String, String> = conn.sync()

                while (running) {
                    try {
                        val jobJson =
                            redis.brpoplpush(
                                workerMediaProperties.pollTimeoutSeconds,
                                mediaQueueProperties.key,
                                mediaQueueProperties.processingKey,
                            ) ?: continue

                        handle(redis, jobJson)
                    } catch (ex: Exception) {
                        log.error("Worker loop error", ex)
                        sleepQuietly(1)
                    }
                }
            }
        }
    }

    private fun handle(
        redis: RedisCommands<String, String>,
        jobJson: String,
    ) {
        val startedAt = Instant.now()
        try {
            val job = objectMapper.readValue(jobJson, MediaJob::class.java)
            processor.process(job)

            redis.lrem(mediaQueueProperties.processingKey, 1, jobJson)
            log.info(
                "Processed job type={} trackId={} assetId={} in {}ms",
                job.type,
                job.trackId,
                job.assetId,
                elapsedMs(startedAt),
            )
        } catch (ex: Exception) {
            log.error("Job failed; moving to DLQ", ex)
            redis.lrem(mediaQueueProperties.processingKey, 1, jobJson)
            redis.lpush(mediaQueueProperties.dlqKey, jobJson)
        }
    }

    @PreDestroy
    fun stop() {
        running = false
        executor.shutdown()
        executor.awaitTermination(3, TimeUnit.SECONDS)
    }

    private fun sleepQuietly(seconds: Long) {
        try {
            Thread.sleep(seconds * 1000)
        } catch (_: InterruptedException) {
        }
    }

    private fun elapsedMs(startedAt: Instant): Long {
        return Instant.now().toEpochMilli() - startedAt.toEpochMilli()
    }
}
