package com.musicstreaming.storage

import org.springframework.boot.context.properties.ConfigurationProperties

@ConfigurationProperties(prefix = "storage.s3")
data class S3StorageProperties(
    val endpoint: String = "http://localhost:9000",
    val accessKey: String = "minioadmin",
    val secretKey: String = "minioadmin",
    val region: String = "us-east-1",
    val bucket: String = "media",
    val presignTtlSeconds: Long = 900,
)
