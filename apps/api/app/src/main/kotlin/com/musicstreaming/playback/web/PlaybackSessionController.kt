package com.musicstreaming.playback.web

import com.musicstreaming.api.web.exception.ApiException
import com.musicstreaming.auth.security.UserPrincipal
import com.musicstreaming.catalog.TrackId
import com.musicstreaming.catalog.TrackStatus
import com.musicstreaming.catalog.ports.TrackRepository
import com.musicstreaming.media.persistence.JdbcHlsOutputRepository
import com.musicstreaming.playback.PlaybackTokenProperties
import com.musicstreaming.playback.PlaybackTokenService
import jakarta.validation.Valid
import org.springframework.http.HttpStatus
import org.springframework.security.core.annotation.AuthenticationPrincipal
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController
import java.net.URLEncoder
import java.nio.charset.StandardCharsets
import java.time.Clock
import java.time.Instant
import java.util.UUID

data class CreatePlaybackSessionRequest(
    val trackId: String,
)

data class PlaybackSessionResponse(
    val sessionId: String,
    val manifestUrl: String,
    val expiresAt: String,
)

@RestController
@RequestMapping("/api/v1/playback/sessions")
class PlaybackSessionController(
    private val trackRepository: TrackRepository,
    private val hlsOutputRepository: JdbcHlsOutputRepository,
    private val tokenService: PlaybackTokenService,
    private val tokenProperties: PlaybackTokenProperties,
    private val clock: Clock,
) {
    @PostMapping
    fun createSession(
        @AuthenticationPrincipal principal: UserPrincipal,
        @Valid @RequestBody body: CreatePlaybackSessionRequest,
    ): PlaybackSessionResponse {
        val trackId = parseUuid(body.trackId, "trackId")
        val track = trackRepository.findById(TrackId(trackId))
        if (track == null) {
            throw ApiException(
                httpStatus = HttpStatus.NOT_FOUND,
                code = "TRACK_NOT_FOUND",
                message = "Track not found.",
                retryable = false,
            )
        }

        val isOwner = track.ownerUserId == principal.userId
        val canPlay =
            isOwner ||
                (track.status == TrackStatus.PUBLISHED)

        if (!canPlay) {
            throw ApiException(
                httpStatus = HttpStatus.NOT_FOUND,
                code = "TRACK_NOT_FOUND",
                message = "Track not found.",
                retryable = false,
            )
        }

        val output =
            hlsOutputRepository.findByTrackId(track.id.value)
                ?: throw ApiException(
                    httpStatus = HttpStatus.CONFLICT,
                    code = "HLS_NOT_READY",
                    message = "Track is not packaged for streaming yet.",
                    details = mapOf("state" to "MISSING"),
                    retryable = true,
                )

        if (output.state != "READY") {
            throw ApiException(
                httpStatus = HttpStatus.CONFLICT,
                code = "HLS_NOT_READY",
                message = "Track is not packaged for streaming yet.",
                details = mapOf("state" to output.state, "error" to output.error),
                retryable = true,
            )
        }

        val now = Instant.now(clock)
        val expiresAt = now.plusSeconds(tokenProperties.ttlSeconds)
        val prefix = output.masterKey.removeSuffix("master.m3u8")
        val token =
            tokenService.mint(
                userId = principal.userId,
                trackId = track.id.value,
                bucket = output.bucket,
                prefix = prefix,
                expiresAt = expiresAt,
            )
        val encoded = URLEncoder.encode(token, StandardCharsets.UTF_8)

        return PlaybackSessionResponse(
            sessionId = UUID.randomUUID().toString(),
            manifestUrl = "/api/v1/playback/hls/master.m3u8?token=$encoded",
            expiresAt = expiresAt.toString(),
        )
    }

    private fun parseUuid(
        value: String,
        field: String,
    ): UUID {
        return try {
            UUID.fromString(value)
        } catch (ex: IllegalArgumentException) {
            throw ApiException(
                httpStatus = HttpStatus.BAD_REQUEST,
                code = "INVALID_UUID",
                message = "Invalid UUID.",
                details = mapOf("field" to field),
                retryable = false,
                cause = ex,
            )
        }
    }
}
