package com.musicstreaming.auth

import com.musicstreaming.api.web.exception.ApiException
import com.musicstreaming.identity.DeviceSession
import com.musicstreaming.identity.DeviceSessionId
import com.musicstreaming.identity.User
import com.musicstreaming.identity.UserId
import com.musicstreaming.identity.ports.DeviceSessionRepository
import com.musicstreaming.identity.ports.UserRepository
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.catchThrowable
import org.junit.jupiter.api.Test
import org.springframework.http.HttpStatus
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.util.UUID

class AuthServiceTest {
    private val clock: Clock = Clock.systemUTC()
    private val userRepository = InMemoryUserRepository()
    private val sessionRepository = InMemoryDeviceSessionRepository()
    private val passwordEncoder = BCryptPasswordEncoder(4)
    private val jwtService =
        JwtService(
            issuer = "musicstreaming",
            audience = "musicstreaming-web",
            secret = "test-secret",
            accessTtlSeconds = 900,
            clock = clock,
        )
    private val refreshTokenHasher = RefreshTokenHasher("test-pepper")

    private val authService =
        AuthService(
            userRepository = userRepository,
            deviceSessionRepository = sessionRepository,
            passwordEncoder = passwordEncoder,
            jwtService = jwtService,
            refreshTokenHasher = refreshTokenHasher,
            refreshTokenTtl = Duration.ofDays(30),
            clock = clock,
        )

    @Test
    fun `register creates user and returns tokens`() {
        val result =
            authService.register(
                email = "User@Example.com",
                password = "password123",
                deviceName = "Chrome",
                userAgent = "UA",
                ip = "127.0.0.1",
            )

        assertThat(result.user.email).isEqualTo("user@example.com")
        assertThat(result.accessToken).isNotBlank()
        assertThat(result.refreshToken).isNotBlank()
        assertThat(result.accessTokenExpiresInSeconds).isEqualTo(900)
        assertThat(jwtService.verify(result.accessToken).subject).isEqualTo(result.user.id.value.toString())
    }

    @Test
    fun `login rejects wrong password`() {
        authService.register(
            email = "user@example.com",
            password = "password123",
            deviceName = null,
            userAgent = null,
            ip = null,
        )

        val thrown =
            catchThrowable {
                authService.login(
                    email = "user@example.com",
                    password = "wrong",
                    deviceName = null,
                    userAgent = null,
                    ip = null,
                )
            }

        assertThat(thrown).isInstanceOf(ApiException::class.java)
        val apiEx = thrown as ApiException
        assertThat(apiEx.httpStatus).isEqualTo(HttpStatus.UNAUTHORIZED)
        assertThat(apiEx.code).isEqualTo("INVALID_CREDENTIALS")
    }

    @Test
    fun `refresh rotates refresh token and invalidates old one`() {
        val initial =
            authService.register(
                email = "user@example.com",
                password = "password123",
                deviceName = null,
                userAgent = null,
                ip = null,
            )

        val refreshed = authService.refresh(initial.refreshToken)
        assertThat(refreshed.refreshToken).isNotEqualTo(initial.refreshToken)

        val thrown = catchThrowable { authService.refresh(initial.refreshToken) }

        assertThat(thrown).isInstanceOf(ApiException::class.java)
        val apiEx = thrown as ApiException
        assertThat(apiEx.httpStatus).isEqualTo(HttpStatus.UNAUTHORIZED)
        assertThat(apiEx.code).isEqualTo("INVALID_REFRESH_TOKEN")
    }

    @Test
    fun `logout revokes refresh token`() {
        val initial =
            authService.register(
                email = "user@example.com",
                password = "password123",
                deviceName = null,
                userAgent = null,
                ip = null,
            )

        authService.logout(initial.refreshToken)

        val thrown = catchThrowable { authService.refresh(initial.refreshToken) }

        assertThat(thrown).isInstanceOf(ApiException::class.java)
        val apiEx = thrown as ApiException
        assertThat(apiEx.httpStatus).isEqualTo(HttpStatus.UNAUTHORIZED)
        assertThat(apiEx.code).isEqualTo("REFRESH_TOKEN_REVOKED")
    }

    private class InMemoryUserRepository : UserRepository {
        private val byId = mutableMapOf<UUID, User>()
        private val byEmail = mutableMapOf<String, UUID>()

        override fun insert(user: User) {
            val key = user.email.lowercase()
            if (byEmail.containsKey(key)) {
                throw org.springframework.dao.DuplicateKeyException("duplicate email")
            }
            byEmail[key] = user.id.value
            byId[user.id.value] = user
        }

        override fun findById(id: UserId): User? = byId[id.value]

        override fun findByEmail(email: String): User? {
            val userId = byEmail[email.lowercase()] ?: return null
            return byId[userId]
        }
    }

    private class InMemoryDeviceSessionRepository : DeviceSessionRepository {
        private val byId = mutableMapOf<UUID, DeviceSession>()
        private val byRefreshHash = mutableMapOf<String, UUID>()

        override fun insert(session: DeviceSession) {
            byId[session.id.value] = session
            byRefreshHash[session.refreshTokenHash] = session.id.value
        }

        override fun findById(id: DeviceSessionId): DeviceSession? = byId[id.value]

        override fun findByRefreshTokenHash(refreshTokenHash: String): DeviceSession? {
            val sessionId = byRefreshHash[refreshTokenHash] ?: return null
            return byId[sessionId]
        }

        override fun findActiveByUserId(userId: UserId): List<DeviceSession> =
            byId.values.filter { it.userId == userId && it.revokedAt == null }

        override fun rotateRefreshToken(
            sessionId: DeviceSessionId,
            expectedRefreshTokenHash: String,
            newRefreshTokenHash: String,
            newRefreshTokenExpiresAt: Instant,
            lastUsedAt: Instant,
        ): Boolean {
            val current = byId[sessionId.value] ?: return false
            if (current.revokedAt != null) return false
            if (current.refreshTokenHash != expectedRefreshTokenHash) return false

            byRefreshHash.remove(current.refreshTokenHash)
            val updated =
                current.copy(
                    refreshTokenHash = newRefreshTokenHash,
                    refreshTokenExpiresAt = newRefreshTokenExpiresAt,
                    lastUsedAt = lastUsedAt,
                )
            byId[sessionId.value] = updated
            byRefreshHash[newRefreshTokenHash] = sessionId.value
            return true
        }

        override fun revoke(
            sessionId: DeviceSessionId,
            revokedAt: Instant,
            reason: String?,
        ): Boolean {
            val current = byId[sessionId.value] ?: return false
            if (current.revokedAt != null) return false

            val updated = current.copy(revokedAt = revokedAt, revokedReason = reason)
            byId[sessionId.value] = updated
            return true
        }
    }
}
