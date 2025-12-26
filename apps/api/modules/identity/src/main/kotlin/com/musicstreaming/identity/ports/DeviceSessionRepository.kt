package com.musicstreaming.identity.ports

import com.musicstreaming.identity.DeviceSession
import com.musicstreaming.identity.DeviceSessionId
import com.musicstreaming.identity.UserId
import java.time.Instant

interface DeviceSessionRepository {
    fun insert(session: DeviceSession)

    fun findById(id: DeviceSessionId): DeviceSession?

    fun findByRefreshTokenHash(refreshTokenHash: String): DeviceSession?

    fun findActiveByUserId(userId: UserId): List<DeviceSession>

    fun rotateRefreshToken(
        sessionId: DeviceSessionId,
        expectedRefreshTokenHash: String,
        newRefreshTokenHash: String,
        newRefreshTokenExpiresAt: Instant,
        lastUsedAt: Instant,
    ): Boolean

    fun revoke(
        sessionId: DeviceSessionId,
        revokedAt: Instant,
        reason: String?,
    ): Boolean
}
