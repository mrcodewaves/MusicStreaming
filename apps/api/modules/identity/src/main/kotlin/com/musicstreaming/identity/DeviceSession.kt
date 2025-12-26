package com.musicstreaming.identity

import java.time.Instant
import java.util.UUID

@JvmInline
value class DeviceSessionId(
    val value: UUID,
)

data class DeviceSession(
    val id: DeviceSessionId,
    val userId: UserId,
    val deviceName: String?,
    val userAgent: String?,
    val ip: String?,
    val refreshTokenHash: String,
    val refreshTokenExpiresAt: Instant,
    val createdAt: Instant,
    val lastUsedAt: Instant,
    val revokedAt: Instant?,
    val revokedReason: String?,
)
