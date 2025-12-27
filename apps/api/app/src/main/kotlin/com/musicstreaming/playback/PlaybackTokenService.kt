package com.musicstreaming.playback

import com.auth0.jwt.JWT
import com.auth0.jwt.JWTVerifier
import com.auth0.jwt.algorithms.Algorithm
import java.time.Instant
import java.util.UUID

data class PlaybackTokenClaims(
    val userId: UUID,
    val trackId: UUID,
    val bucket: String,
    val prefix: String,
    val expiresAt: Instant,
)

class PlaybackTokenService(
    private val properties: PlaybackTokenProperties,
) {
    private val algorithm: Algorithm = Algorithm.HMAC256(properties.secret)
    private val verifier: JWTVerifier =
        JWT.require(algorithm)
            .withIssuer(properties.issuer)
            .withAudience(properties.audience)
            .build()

    fun mint(
        userId: UUID,
        trackId: UUID,
        bucket: String,
        prefix: String,
        expiresAt: Instant,
    ): String {
        return JWT.create()
            .withIssuer(properties.issuer)
            .withAudience(properties.audience)
            .withSubject(userId.toString())
            .withClaim("tid", trackId.toString())
            .withClaim("b", bucket)
            .withClaim("p", prefix)
            .withExpiresAt(expiresAt)
            .sign(algorithm)
    }

    fun verify(token: String): PlaybackTokenClaims {
        val jwt = verifier.verify(token)
        val userId = UUID.fromString(jwt.subject)
        val trackId = UUID.fromString(jwt.getClaim("tid").asString())
        val bucket = jwt.getClaim("b").asString()
        val prefix = jwt.getClaim("p").asString()
        val expiresAt = jwt.expiresAtAsInstant
        return PlaybackTokenClaims(
            userId = userId,
            trackId = trackId,
            bucket = bucket,
            prefix = prefix,
            expiresAt = expiresAt,
        )
    }
}
