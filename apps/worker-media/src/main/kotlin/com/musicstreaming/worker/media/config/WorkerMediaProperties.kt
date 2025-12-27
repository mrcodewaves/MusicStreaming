package com.musicstreaming.worker.media.config

import org.springframework.boot.context.properties.ConfigurationProperties

@ConfigurationProperties(prefix = "worker.media")
data class WorkerMediaProperties(
    val pollTimeoutSeconds: Long,
    val workDir: String,
    val segmentSeconds: Int,
    val audioBitrateKbps: Int,
)
