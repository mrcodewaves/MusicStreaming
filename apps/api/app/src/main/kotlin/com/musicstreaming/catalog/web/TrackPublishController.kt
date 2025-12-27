package com.musicstreaming.catalog.web

import com.musicstreaming.api.web.exception.ApiException
import com.musicstreaming.auth.security.UserPrincipal
import com.musicstreaming.catalog.TrackId
import com.musicstreaming.catalog.TrackStatus
import com.musicstreaming.catalog.ports.TrackRepository
import org.springframework.http.HttpStatus
import org.springframework.security.core.annotation.AuthenticationPrincipal
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController
import java.time.Clock
import java.time.Instant
import java.util.UUID

/**
 * Publishing endpoints for track owners.
 *
 * Publishing a track makes it visible in the public browse endpoint and allows non-owners to
 * request playback sessions (subject to future entitlements).
 */
@RestController
@RequestMapping("/api/v1/catalog/tracks")
class TrackPublishController(
    private val trackRepository: TrackRepository,
    private val clock: Clock,
) {
    @PostMapping("/{trackId}/publish")
    fun publish(
        @AuthenticationPrincipal principal: UserPrincipal,
        @PathVariable trackId: String,
    ) {
        val id = parseUuid(trackId, "trackId")

        val track =
            trackRepository.findByIdAndOwner(TrackId(id), principal.userId)
                ?: throw ApiException(
                    httpStatus = HttpStatus.NOT_FOUND,
                    code = "TRACK_NOT_FOUND",
                    message = "Track not found.",
                    retryable = false,
                )

        if (track.status == TrackStatus.PUBLISHED) return

        val now = Instant.now(clock)
        val updated =
            trackRepository.updateStatusForOwner(
                id = track.id,
                ownerUserId = principal.userId,
                status = TrackStatus.PUBLISHED,
                updatedAt = now,
            )

        if (!updated) {
            throw ApiException(
                httpStatus = HttpStatus.CONFLICT,
                code = "TRACK_STATUS_UPDATE_FAILED",
                message = "Track could not be published; retry.",
                retryable = true,
            )
        }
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
