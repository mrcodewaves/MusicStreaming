package com.musicstreaming.catalog.ports

import com.musicstreaming.catalog.Track
import com.musicstreaming.catalog.TrackId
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
}
