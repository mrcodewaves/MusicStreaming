package com.musicstreaming.catalog.web

import com.musicstreaming.api.web.exception.ApiException
import com.musicstreaming.catalog.ports.TrackRepository
import com.musicstreaming.media.persistence.JdbcHlsOutputRepository
import org.springframework.http.HttpStatus
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.RestController

/**
 * Lists published tracks for browse and playback.
 *
 * For MVP we keep this endpoint authenticated (requires `USER`) and serve it via the same web app.
 * We can relax this later (public browsing) once we have rate limiting and abuse protections in
 * place.
 */
@RestController
@RequestMapping("/api/v1/catalog/tracks")
class PublicTracksController(
    private val trackRepository: TrackRepository,
    private val hlsOutputRepository: JdbcHlsOutputRepository,
) {
    @GetMapping("/public")
    fun listPublic(
        @RequestParam(name = "limit", required = false, defaultValue = "20") limit: Int,
        @RequestParam(name = "offset", required = false, defaultValue = "0") offset: Int,
    ): TrackListResponse {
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

        val page = trackRepository.listPublished(limit = limit + 1, offset = offset)
        val hasMore = page.size > limit
        val tracks = if (hasMore) page.take(limit) else page

        val hlsByTrackId = hlsOutputRepository.findByTrackIds(tracks.map { it.id.value })

        val items =
            tracks.map { track ->
                val hls = hlsByTrackId[track.id.value]
                TrackListItemResponse(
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

        return TrackListResponse(
            items = items,
            nextOffset = if (hasMore) offset + limit else null,
        )
    }
}
