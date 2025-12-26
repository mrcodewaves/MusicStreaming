package com.musicstreaming.catalog.web

import com.musicstreaming.api.web.exception.ApiException
import com.musicstreaming.auth.security.UserPrincipal
import com.musicstreaming.catalog.Track
import com.musicstreaming.catalog.TrackId
import com.musicstreaming.catalog.TrackStatus
import com.musicstreaming.catalog.ports.TrackRepository
import jakarta.validation.Valid
import jakarta.validation.constraints.Size
import org.springframework.http.HttpStatus
import org.springframework.security.core.annotation.AuthenticationPrincipal
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController
import java.time.Clock
import java.time.Instant
import java.util.UUID

data class CreateTrackDraftRequest(
    @field:Size(min = 1, max = 200)
    val title: String,
    val rightsAttestationAccepted: Boolean,
)

data class TrackDraftResponse(
    val id: String,
    val title: String,
    val status: String,
    val createdAt: String,
)

@RestController
@RequestMapping("/api/v1/catalog/tracks")
class TrackDraftController(
    private val trackRepository: TrackRepository,
    private val clock: Clock,
) {
    @PostMapping("/drafts")
    fun createDraft(
        @AuthenticationPrincipal principal: UserPrincipal,
        @Valid @RequestBody body: CreateTrackDraftRequest,
    ): TrackDraftResponse {
        if (!body.rightsAttestationAccepted) {
            throw ApiException(
                httpStatus = HttpStatus.BAD_REQUEST,
                code = "RIGHTS_ATTESTATION_REQUIRED",
                message = "You must accept the rights attestation to upload content.",
                retryable = false,
            )
        }

        val now = Instant.now(clock)
        val track =
            Track(
                id = TrackId(UUID.randomUUID()),
                ownerUserId = principal.userId,
                title = body.title.trim(),
                status = TrackStatus.DRAFT,
                rightsAttestedAt = now,
                createdAt = now,
                updatedAt = now,
            )
        trackRepository.insert(track)

        return TrackDraftResponse(
            id = track.id.value.toString(),
            title = track.title,
            status = track.status.name,
            createdAt = track.createdAt.toString(),
        )
    }
}
