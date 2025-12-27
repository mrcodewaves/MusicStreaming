package com.musicstreaming.catalog.ports

import com.musicstreaming.catalog.Track
import com.musicstreaming.catalog.TrackId
import com.musicstreaming.catalog.TrackStatus
import java.time.Instant
import java.util.UUID

interface TrackRepository {
    fun insert(track: Track)

    fun findById(id: TrackId): Track?

    fun findByIdAndOwner(
        id: TrackId,
        ownerUserId: UUID,
    ): Track?

    /**
     * Lists tracks owned by the given user, ordered most-recently-updated first.
     *
     * This is primarily used for creator dashboards / libraries where a user needs to see their
     * drafts and published tracks with stable pagination.
     */
    fun listByOwner(
        ownerUserId: UUID,
        limit: Int,
        offset: Int,
    ): List<Track>

    /**
     * Lists published tracks (for browse/playback) ordered most-recently-updated first.
     *
     * This is intentionally conservative for MVP (no ranking/search); discovery/search will be
     * layered on later via OpenSearch and recommendation pipelines.
     */
    fun listPublished(
        limit: Int,
        offset: Int,
    ): List<Track>

    /**
     * Updates a track’s status for the given owner.
     *
     * Returns `true` when a row was updated. Callers should use this return value to detect
     * ownership or concurrency mismatches and respond with a stable error.
     */
    fun updateStatusForOwner(
        id: TrackId,
        ownerUserId: UUID,
        status: TrackStatus,
        updatedAt: Instant,
    ): Boolean
}
