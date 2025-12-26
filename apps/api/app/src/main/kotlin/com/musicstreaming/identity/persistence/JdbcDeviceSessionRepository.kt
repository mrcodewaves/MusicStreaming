package com.musicstreaming.identity.persistence

import com.musicstreaming.identity.DeviceSession
import com.musicstreaming.identity.DeviceSessionId
import com.musicstreaming.identity.UserId
import com.musicstreaming.identity.ports.DeviceSessionRepository
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate
import org.springframework.stereotype.Repository
import java.sql.ResultSet
import java.time.Instant
import java.time.OffsetDateTime
import java.time.ZoneOffset
import java.util.UUID

@Repository
class JdbcDeviceSessionRepository(
    private val jdbc: NamedParameterJdbcTemplate,
) : DeviceSessionRepository {
    override fun insert(session: DeviceSession) {
        jdbc.update(
            """
            insert into identity.device_sessions (
              id,
              user_id,
              device_name,
              user_agent,
              ip,
              refresh_token_hash,
              refresh_token_expires_at,
              created_at,
              last_used_at,
              revoked_at,
              revoked_reason
            ) values (
              :id,
              :userId,
              :deviceName,
              :userAgent,
              cast(:ip as inet),
              :refreshTokenHash,
              :refreshTokenExpiresAt,
              :createdAt,
              :lastUsedAt,
              :revokedAt,
              :revokedReason
            )
            """.trimIndent(),
            mapOf(
                "id" to session.id.value,
                "userId" to session.userId.value,
                "deviceName" to session.deviceName,
                "userAgent" to session.userAgent,
                "ip" to session.ip,
                "refreshTokenHash" to session.refreshTokenHash,
                "refreshTokenExpiresAt" to session.refreshTokenExpiresAt.atOffset(ZoneOffset.UTC),
                "createdAt" to session.createdAt.atOffset(ZoneOffset.UTC),
                "lastUsedAt" to session.lastUsedAt.atOffset(ZoneOffset.UTC),
                "revokedAt" to session.revokedAt?.atOffset(ZoneOffset.UTC),
                "revokedReason" to session.revokedReason,
            ),
        )
    }

    override fun findById(id: DeviceSessionId): DeviceSession? {
        val results =
            jdbc.query(
                """
                select
                  id,
                  user_id,
                  device_name,
                  user_agent,
                  ip::text as ip,
                  refresh_token_hash,
                  refresh_token_expires_at,
                  created_at,
                  last_used_at,
                  revoked_at,
                  revoked_reason
                from identity.device_sessions
                where id = :id
                """.trimIndent(),
                mapOf("id" to id.value),
            ) { rs, _ -> map(rs) }

        return results.firstOrNull()
    }

    override fun findByRefreshTokenHash(refreshTokenHash: String): DeviceSession? {
        val results =
            jdbc.query(
                """
                select
                  id,
                  user_id,
                  device_name,
                  user_agent,
                  ip::text as ip,
                  refresh_token_hash,
                  refresh_token_expires_at,
                  created_at,
                  last_used_at,
                  revoked_at,
                  revoked_reason
                from identity.device_sessions
                where refresh_token_hash = :refreshTokenHash
                """.trimIndent(),
                mapOf("refreshTokenHash" to refreshTokenHash),
            ) { rs, _ -> map(rs) }

        return results.firstOrNull()
    }

    override fun findActiveByUserId(userId: UserId): List<DeviceSession> {
        return jdbc.query(
            """
            select
              id,
              user_id,
              device_name,
              user_agent,
              ip::text as ip,
              refresh_token_hash,
              refresh_token_expires_at,
              created_at,
              last_used_at,
              revoked_at,
              revoked_reason
            from identity.device_sessions
            where user_id = :userId and revoked_at is null
            order by last_used_at desc
            """.trimIndent(),
            mapOf("userId" to userId.value),
        ) { rs, _ -> map(rs) }
    }

    override fun rotateRefreshToken(
        sessionId: DeviceSessionId,
        expectedRefreshTokenHash: String,
        newRefreshTokenHash: String,
        newRefreshTokenExpiresAt: Instant,
        lastUsedAt: Instant,
    ): Boolean {
        val updated =
            jdbc.update(
                """
                update identity.device_sessions
                set
                  refresh_token_hash = :newHash,
                  refresh_token_expires_at = :newExpiresAt,
                  last_used_at = :lastUsedAt
                where
                  id = :id
                  and refresh_token_hash = :expectedHash
                  and revoked_at is null
                """.trimIndent(),
                mapOf(
                    "id" to sessionId.value,
                    "expectedHash" to expectedRefreshTokenHash,
                    "newHash" to newRefreshTokenHash,
                    "newExpiresAt" to newRefreshTokenExpiresAt.atOffset(ZoneOffset.UTC),
                    "lastUsedAt" to lastUsedAt.atOffset(ZoneOffset.UTC),
                ),
            )

        return updated == 1
    }

    override fun revoke(
        sessionId: DeviceSessionId,
        revokedAt: Instant,
        reason: String?,
    ): Boolean {
        val updated =
            jdbc.update(
                """
                update identity.device_sessions
                set revoked_at = :revokedAt, revoked_reason = :reason
                where id = :id and revoked_at is null
                """.trimIndent(),
                mapOf(
                    "id" to sessionId.value,
                    "revokedAt" to revokedAt.atOffset(ZoneOffset.UTC),
                    "reason" to reason,
                ),
            )

        return updated == 1
    }

    private fun map(rs: ResultSet): DeviceSession {
        return DeviceSession(
            id = DeviceSessionId(UUID.fromString(rs.getString("id"))),
            userId = UserId(UUID.fromString(rs.getString("user_id"))),
            deviceName = rs.getString("device_name"),
            userAgent = rs.getString("user_agent"),
            ip = rs.getString("ip"),
            refreshTokenHash = rs.getString("refresh_token_hash"),
            refreshTokenExpiresAt = rs.getObject("refresh_token_expires_at", OffsetDateTime::class.java).toInstant(),
            createdAt = rs.getObject("created_at", OffsetDateTime::class.java).toInstant(),
            lastUsedAt = rs.getObject("last_used_at", OffsetDateTime::class.java).toInstant(),
            revokedAt = rs.getObject("revoked_at", OffsetDateTime::class.java)?.toInstant(),
            revokedReason = rs.getString("revoked_reason"),
        )
    }
}
