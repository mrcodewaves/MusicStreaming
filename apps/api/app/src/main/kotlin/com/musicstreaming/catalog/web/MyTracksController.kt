package com.musicstreaming.catalog.web

import com.musicstreaming.api.web.exception.ApiException
import com.musicstreaming.auth.security.UserPrincipal
import com.musicstreaming.catalog.ports.TrackRepository
import com.musicstreaming.media.persistence.JdbcHlsOutputRepository
import org.springframework.http.HttpStatus
import org.springframework.security.core.annotation.AuthenticationPrincipal
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.RestController

data class TrackHlsStatusSummary(
    val state: String,
    val error: String?,
    val updatedAt: String?,
)

data class MyTrackItemResponse(
    val id: String,
    val title: String,
    val status: String,
    val createdAt: String,
    val updatedAt: String,
    val hls: TrackHlsStatusSummary,
)

data class MyTracksResponse(
    val items: List<MyTrackItemResponse>,
    val nextOffset: Int?,
)

/**
 * Creator-facing list endpoint for the signed-in user’s tracks.
 *
 * This is an API composition layer: it reads track metadata from the Catalog module and enriches
 * it with HLS packaging state from the Media module, so the web UI can render a useful library
 * without making N+1 calls.
 */
@RestController
@RequestMapping("/api/v1/catalog/tracks")
class MyTracksController(
    private val trackRepository: TrackRepository,
    private val hlsOutputRepository: JdbcHlsOutputRepository,
) {
    @GetMapping("/mine")
    fun listMine(
        @AuthenticationPrincipal principal: UserPrincipal,
        @RequestParam(name = "limit", required = false, defaultValue = "20") limit: Int,
        @RequestParam(name = "offset", required = false, defaultValue = "0") offset: Int,
    ): MyTracksResponse {
        if (limit !in 1..100) {
            throw ApiException(
                httpStatus = HttpStatus.BAD_REQUEST,
                code = "INVALID_PAGINATION",
                message = "Invalid limit.",
                details = mapOf("limit" to limit),
                retryable = false,
            )
        }
        if (offset < 0) {
            throw ApiException(
                httpStatus = HttpStatus.BAD_REQUEST,
                code = "INVALID_PAGINATION",
                message = "Invalid offset.",
                details = mapOf("offset" to offset),
                retryable = false,
            )
        }

        val page = trackRepository.listByOwner(ownerUserId = principal.userId, limit = limit + 1, offset = offset)
        val hasMore = page.size > limit
        val tracks = if (hasMore) page.take(limit) else page

        val hlsByTrackId = hlsOutputRepository.findByTrackIds(tracks.map { it.id.value })

        val items =
            tracks.map { track ->
                val hls = hlsByTrackId[track.id.value]
                MyTrackItemResponse(
                    id = track.id.value.toString(),
                    title = track.title,
                    status = track.status.name,
                    createdAt = track.createdAt.toString(),
                    updatedAt = track.updatedAt.toString(),
                    hls =
                        if (hls == null) {
                            TrackHlsStatusSummary(state = "MISSING", error = null, updatedAt = null)
                        } else {
                            TrackHlsStatusSummary(state = hls.state, error = hls.error, updatedAt = hls.updatedAt.toString())
                        },
                )
            }

        return MyTracksResponse(
            items = items,
            nextOffset = if (hasMore) offset + limit else null,
        )
    }
}
