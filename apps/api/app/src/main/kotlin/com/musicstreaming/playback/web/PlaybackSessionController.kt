package com.musicstreaming.playback.web

import com.musicstreaming.api.web.exception.ApiException
import com.musicstreaming.auth.security.UserPrincipal
import com.musicstreaming.catalog.TrackId
import com.musicstreaming.catalog.ports.TrackRepository
import com.musicstreaming.media.persistence.JdbcHlsOutputRepository
import com.musicstreaming.storage.S3StorageProperties
import jakarta.validation.Valid
import org.springframework.http.HttpStatus
import org.springframework.security.core.annotation.AuthenticationPrincipal
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController
import software.amazon.awssdk.services.s3.model.GetObjectRequest
import software.amazon.awssdk.services.s3.presigner.S3Presigner
import software.amazon.awssdk.services.s3.presigner.model.GetObjectPresignRequest
import java.time.Clock
import java.time.Duration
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
    private val s3Presigner: S3Presigner,
    private val s3Properties: S3StorageProperties,
    private val clock: Clock,
) {
    @PostMapping
    fun createSession(
        @AuthenticationPrincipal principal: UserPrincipal,
        @Valid @RequestBody body: CreatePlaybackSessionRequest,
    ): PlaybackSessionResponse {
        val trackId = parseUuid(body.trackId, "trackId")
        val track =
            trackRepository.findByIdAndOwner(TrackId(trackId), principal.userId)
                ?: throw ApiException(
                    httpStatus = HttpStatus.NOT_FOUND,
                    code = "TRACK_NOT_FOUND",
                    message = "Track not found.",
                    retryable = false,
                )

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
        val getRequest =
            GetObjectRequest.builder()
                .bucket(output.bucket)
                .key(output.masterKey)
                .responseContentType("application/vnd.apple.mpegurl")
                .build()

        val presigned =
            s3Presigner.presignGetObject(
                GetObjectPresignRequest.builder()
                    .signatureDuration(Duration.ofSeconds(s3Properties.presignTtlSeconds))
                    .getObjectRequest(getRequest)
                    .build(),
            )

        return PlaybackSessionResponse(
            sessionId = UUID.randomUUID().toString(),
            manifestUrl = presigned.url().toString(),
            expiresAt = now.plusSeconds(s3Properties.presignTtlSeconds).toString(),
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
