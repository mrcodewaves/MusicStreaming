package com.musicstreaming.auth

import com.musicstreaming.api.web.exception.ApiException
import com.musicstreaming.identity.DeviceSession
import com.musicstreaming.identity.DeviceSessionId
import com.musicstreaming.identity.User
import com.musicstreaming.identity.UserId
import com.musicstreaming.identity.ports.DeviceSessionRepository
import com.musicstreaming.identity.ports.UserRepository
import org.springframework.dao.DuplicateKeyException
import org.springframework.http.HttpStatus
import org.springframework.security.crypto.password.PasswordEncoder
import java.security.SecureRandom
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.util.Base64
import java.util.UUID

class AuthService(
    private val userRepository: UserRepository,
    private val deviceSessionRepository: DeviceSessionRepository,
    private val passwordEncoder: PasswordEncoder,
    private val jwtService: JwtService,
    private val refreshTokenHasher: RefreshTokenHasher,
    private val refreshTokenTtl: Duration,
    private val clock: Clock,
) {
    fun register(
        email: String,
        password: String,
        deviceName: String?,
        userAgent: String?,
        ip: String?,
    ): AuthResult {
        val normalizedEmail = normalizeEmail(email)
        if (userRepository.findByEmail(normalizedEmail) != null) {
            throw ApiException(
                httpStatus = HttpStatus.CONFLICT,
                code = "EMAIL_TAKEN",
                message = "Email is already registered.",
            )
        }

        val now = Instant.now(clock)
        val user =
            User(
                id = UserId(UUID.randomUUID()),
                email = normalizedEmail,
                passwordHash = passwordEncoder.encode(password),
                createdAt = now,
            )
        try {
            userRepository.insert(user)
        } catch (ex: DuplicateKeyException) {
            throw ApiException(
                httpStatus = HttpStatus.CONFLICT,
                code = "EMAIL_TAKEN",
                message = "Email is already registered.",
                cause = ex,
            )
        }

        return createSessionAndTokens(
            user = user,
            deviceName = deviceName,
            userAgent = userAgent,
            ip = ip,
        )
    }

    fun login(
        email: String,
        password: String,
        deviceName: String?,
        userAgent: String?,
        ip: String?,
    ): AuthResult {
        val normalizedEmail = normalizeEmail(email)
        val user =
            userRepository.findByEmail(normalizedEmail)
                ?: throw ApiException(
                    httpStatus = HttpStatus.UNAUTHORIZED,
                    code = "INVALID_CREDENTIALS",
                    message = "Invalid email or password.",
                )
        if (!passwordEncoder.matches(password, user.passwordHash)) {
            throw ApiException(
                httpStatus = HttpStatus.UNAUTHORIZED,
                code = "INVALID_CREDENTIALS",
                message = "Invalid email or password.",
            )
        }

        return createSessionAndTokens(
            user = user,
            deviceName = deviceName,
            userAgent = userAgent,
            ip = ip,
        )
    }

    fun refresh(refreshToken: String): AuthResult {
        val now = Instant.now(clock)
        val refreshTokenHash = refreshTokenHasher.hash(refreshToken)
        val session =
            deviceSessionRepository.findByRefreshTokenHash(refreshTokenHash)
                ?: throw ApiException(
                    httpStatus = HttpStatus.UNAUTHORIZED,
                    code = "INVALID_REFRESH_TOKEN",
                    message = "Refresh token is invalid.",
                )

        if (session.revokedAt != null) {
            throw ApiException(
                httpStatus = HttpStatus.UNAUTHORIZED,
                code = "REFRESH_TOKEN_REVOKED",
                message = "Refresh token is revoked.",
                retryable = false,
            )
        }

        if (session.refreshTokenExpiresAt.isBefore(now)) {
            throw ApiException(
                httpStatus = HttpStatus.UNAUTHORIZED,
                code = "REFRESH_TOKEN_EXPIRED",
                message = "Refresh token is expired.",
                retryable = false,
            )
        }

        val user =
            userRepository.findById(session.userId)
                ?: throw ApiException(
                    httpStatus = HttpStatus.UNAUTHORIZED,
                    code = "USER_NOT_FOUND",
                    message = "User no longer exists.",
                    retryable = false,
                )

        val newRefreshToken = generateRefreshToken()
        val newRefreshHash = refreshTokenHasher.hash(newRefreshToken)
        val newRefreshExpiresAt = now.plus(refreshTokenTtl)

        val rotated =
            deviceSessionRepository.rotateRefreshToken(
                sessionId = session.id,
                expectedRefreshTokenHash = refreshTokenHash,
                newRefreshTokenHash = newRefreshHash,
                newRefreshTokenExpiresAt = newRefreshExpiresAt,
                lastUsedAt = now,
            )

        if (!rotated) {
            throw ApiException(
                httpStatus = HttpStatus.CONFLICT,
                code = "REFRESH_ROTATION_FAILED",
                message = "Refresh rotation failed; try logging in again.",
                retryable = true,
            )
        }

        val accessToken = jwtService.issueAccessToken(userId = user.id.value, sessionId = session.id.value)
        return AuthResult(
            user = user,
            accessToken = accessToken,
            accessTokenExpiresInSeconds = jwtService.accessTokenTtlSeconds(),
            refreshToken = newRefreshToken,
        )
    }

    fun logout(refreshToken: String): Boolean {
        val now = Instant.now(clock)
        val refreshTokenHash = refreshTokenHasher.hash(refreshToken)
        val session =
            deviceSessionRepository.findByRefreshTokenHash(refreshTokenHash)
                ?: return true

        return deviceSessionRepository.revoke(
            sessionId = session.id,
            revokedAt = now,
            reason = "logout",
        )
    }

    private fun createSessionAndTokens(
        user: User,
        deviceName: String?,
        userAgent: String?,
        ip: String?,
    ): AuthResult {
        val now = Instant.now(clock)
        val sessionId = DeviceSessionId(UUID.randomUUID())
        val refreshToken = generateRefreshToken()
        val refreshTokenHash = refreshTokenHasher.hash(refreshToken)
        val refreshExpiresAt = now.plus(refreshTokenTtl)

        deviceSessionRepository.insert(
            DeviceSession(
                id = sessionId,
                userId = user.id,
                deviceName = deviceName,
                userAgent = userAgent,
                ip = ip,
                refreshTokenHash = refreshTokenHash,
                refreshTokenExpiresAt = refreshExpiresAt,
                createdAt = now,
                lastUsedAt = now,
                revokedAt = null,
                revokedReason = null,
            ),
        )

        val accessToken = jwtService.issueAccessToken(userId = user.id.value, sessionId = sessionId.value)
        return AuthResult(
            user = user,
            accessToken = accessToken,
            accessTokenExpiresInSeconds = jwtService.accessTokenTtlSeconds(),
            refreshToken = refreshToken,
        )
    }

    private fun normalizeEmail(email: String): String = email.trim().lowercase()

    private fun generateRefreshToken(): String {
        val bytes = ByteArray(32)
        secureRandom.nextBytes(bytes)
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes)
    }

    data class AuthResult(
        val user: User,
        val accessToken: String,
        val accessTokenExpiresInSeconds: Long,
        val refreshToken: String,
    )

    companion object {
        private val secureRandom = SecureRandom()
    }
}
