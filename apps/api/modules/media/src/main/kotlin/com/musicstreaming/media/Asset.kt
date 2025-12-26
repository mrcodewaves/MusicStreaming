package com.musicstreaming.media

import java.time.Instant
import java.util.UUID

@JvmInline
value class AssetId(
    val value: UUID,
)

enum class AssetType {
    ORIGINAL_AUDIO,
}

enum class AssetState {
    PENDING_UPLOAD,
    UPLOADED,
    FAILED,
}

data class Asset(
    val id: AssetId,
    val ownerUserId: UUID,
    val trackId: UUID,
    val type: AssetType,
    val state: AssetState,
    val bucket: String,
    val objectKey: String,
    val contentType: String,
    val sizeBytes: Long,
    val eTag: String?,
    val createdAt: Instant,
    val uploadedAt: Instant?,
)
