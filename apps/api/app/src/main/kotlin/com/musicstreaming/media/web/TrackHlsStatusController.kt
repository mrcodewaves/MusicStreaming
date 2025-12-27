package com.musicstreaming.media.web

import com.musicstreaming.api.web.exception.ApiException
import com.musicstreaming.auth.security.UserPrincipal
import com.musicstreaming.catalog.TrackId
import com.musicstreaming.catalog.ports.TrackRepository
import com.musicstreaming.media.persistence.JdbcHlsOutputRepository
import org.springframework.http.HttpStatus
import org.springframework.security.core.annotation.AuthenticationPrincipal
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController
import java.util.UUID

data class TrackHlsStatusResponse(
    val trackId: String,
    val state: String,
    val error: String?,
    val updatedAt: String?,
)

/**
 * Exposes a small, pollable view of HLS packaging state for a track.
 *
 * This is used by the web dev UI so creators can see when the async media worker has produced
 * playable HLS assets (or failed), rather than guessing based on playback errors.
 */
@RestController
@RequestMapping("/api/v1/media/tracks")
class TrackHlsStatusController(
    private val trackRepository: TrackRepository,
    private val hlsOutputRepository: JdbcHlsOutputRepository,
) {
    @GetMapping("/{trackId}/hls")
    fun getTrackHlsStatus(
        @AuthenticationPrincipal principal: UserPrincipal,
        @PathVariable trackId: String,
    ): TrackHlsStatusResponse {
        val id = parseUuid(trackId, "trackId")
        val track =
            trackRepository.findByIdAndOwner(TrackId(id), principal.userId)
                ?: throw ApiException(
                    httpStatus = HttpStatus.NOT_FOUND,
                    code = "TRACK_NOT_FOUND",
                    message = "Track not found.",
                    retryable = false,
                )

        val output = hlsOutputRepository.findByTrackId(track.id.value)
        if (output == null) {
            return TrackHlsStatusResponse(
                trackId = track.id.value.toString(),
                state = "MISSING",
                error = null,
                updatedAt = null,
            )
        }

        return TrackHlsStatusResponse(
            trackId = output.trackId.toString(),
            state = output.state,
            error = output.error,
            updatedAt = output.updatedAt.toString(),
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

