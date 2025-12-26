package com.musicstreaming.auth

import com.auth0.jwt.JWT
import com.auth0.jwt.JWTVerifier
import com.auth0.jwt.algorithms.Algorithm
import com.auth0.jwt.interfaces.DecodedJWT
import java.time.Clock
import java.time.Instant
import java.util.Date
import java.util.UUID

class JwtService(
    issuer: String,
    audience: String,
    secret: String,
    private val accessTtlSeconds: Long,
    private val clock: Clock,
) {
    private val algorithm = Algorithm.HMAC256(secret)
    private val verifier: JWTVerifier =
        JWT.require(algorithm)
            .withIssuer(issuer)
            .withAudience(audience)
            .build()

    private val tokenIssuer = issuer
    private val tokenAudience = audience

    fun issueAccessToken(
        userId: UUID,
        sessionId: UUID,
    ): String {
        val now = Instant.now(clock)
        val expiresAt = now.plusSeconds(accessTtlSeconds)
        return JWT.create()
            .withIssuer(tokenIssuer)
            .withAudience(tokenAudience)
            .withSubject(userId.toString())
            .withClaim("sid", sessionId.toString())
            .withIssuedAt(Date.from(now))
            .withExpiresAt(Date.from(expiresAt))
            .sign(algorithm)
    }

    fun verify(token: String): DecodedJWT = verifier.verify(token)

    fun accessTokenTtlSeconds(): Long = accessTtlSeconds
}
