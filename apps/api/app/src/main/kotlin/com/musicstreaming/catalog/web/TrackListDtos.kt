package com.musicstreaming.catalog.web

/**
 * Minimal HLS packaging status summary used by track list endpoints.
 *
 * The media pipeline is async; exposing this state allows clients to show progress and to gate
 * playback actions until a track is streamable.
 */
data class TrackHlsStatusSummary(
    val state: String,
    val error: String?,
    val updatedAt: String?,
)

/**
 * Track list item DTO used for creator and public lists.
 *
 * We keep the fields intentionally stable and small so the endpoint can be used by multiple
 * screens (creator library, public browse) without overfetching.
 */
data class TrackListItemResponse(
    val id: String,
    val title: String,
    val status: String,
    val createdAt: String,
    val updatedAt: String,
    val hls: TrackHlsStatusSummary,
)

/**
 * Offset-based pagination response for track list endpoints.
 *
 * We use offset pagination for the initial MVP; it’s easy to debug and is sufficient for small
 * catalogs. Cursor pagination can replace this later without breaking the module boundaries.
 */
data class TrackListResponse(
    val items: List<TrackListItemResponse>,
    val nextOffset: Int?,
)
