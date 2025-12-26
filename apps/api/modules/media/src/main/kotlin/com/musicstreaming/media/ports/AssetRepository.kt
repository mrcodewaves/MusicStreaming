package com.musicstreaming.media.ports

import com.musicstreaming.media.Asset
import com.musicstreaming.media.AssetId
import java.time.Instant
import java.util.UUID

interface AssetRepository {
    fun insert(asset: Asset)

    fun findById(id: AssetId): Asset?

    fun findByIdAndOwner(
        id: AssetId,
        ownerUserId: UUID,
    ): Asset?

    fun markUploaded(
        id: AssetId,
        eTag: String?,
        uploadedAt: Instant,
    ): Boolean
}
