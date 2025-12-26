package com.musicstreaming.catalog

import java.time.Instant
import java.util.UUID

@JvmInline
value class TrackId(
    val value: UUID,
)

enum class TrackStatus {
    DRAFT,
    PUBLISHED,
}

data class Track(
    val id: TrackId,
    val ownerUserId: UUID,
    val title: String,
    val status: TrackStatus,
    val rightsAttestedAt: Instant,
    val createdAt: Instant,
    val updatedAt: Instant,
)
