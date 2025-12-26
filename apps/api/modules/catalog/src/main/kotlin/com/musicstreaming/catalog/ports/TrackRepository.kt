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
}
