package com.musicstreaming.worker.media.config

import org.springframework.boot.context.properties.ConfigurationProperties

@ConfigurationProperties(prefix = "storage.s3")
data class S3StorageProperties(
    val endpoint: String,
    val accessKey: String,
    val secretKey: String,
    val region: String,
    val bucket: String,
    val presignTtlSeconds: Long,
)
