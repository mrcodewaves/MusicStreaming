package com.musicstreaming.media.persistence

import com.musicstreaming.media.Asset
import com.musicstreaming.media.AssetId
import com.musicstreaming.media.AssetState
import com.musicstreaming.media.AssetType
import com.musicstreaming.media.ports.AssetRepository
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate
import org.springframework.stereotype.Repository
import java.sql.ResultSet
import java.time.Instant
import java.time.OffsetDateTime
import java.time.ZoneOffset
import java.util.UUID

@Repository
class JdbcAssetRepository(
    private val jdbc: NamedParameterJdbcTemplate,
) : AssetRepository {
    override fun insert(asset: Asset) {
        jdbc.update(
            """
            insert into media.assets (
              id,
              owner_user_id,
              track_id,
              type,
              state,
              bucket,
              object_key,
              content_type,
              size_bytes,
              etag,
              created_at,
              uploaded_at
            ) values (
              :id,
              :ownerUserId,
              :trackId,
              :type,
              :state,
              :bucket,
              :objectKey,
              :contentType,
              :sizeBytes,
              :etag,
              :createdAt,
              :uploadedAt
            )
            """.trimIndent(),
            mapOf(
                "id" to asset.id.value,
                "ownerUserId" to asset.ownerUserId,
                "trackId" to asset.trackId,
                "type" to asset.type.name,
                "state" to asset.state.name,
                "bucket" to asset.bucket,
                "objectKey" to asset.objectKey,
                "contentType" to asset.contentType,
                "sizeBytes" to asset.sizeBytes,
                "etag" to asset.eTag,
                "createdAt" to asset.createdAt.atOffset(ZoneOffset.UTC),
                "uploadedAt" to asset.uploadedAt?.atOffset(ZoneOffset.UTC),
            ),
        )
    }

    override fun findById(id: AssetId): Asset? {
        val results =
            jdbc.query(
                """
                select
                  id,
                  owner_user_id,
                  track_id,
                  type,
                  state,
                  bucket,
                  object_key,
                  content_type,
                  size_bytes,
                  etag,
                  created_at,
                  uploaded_at
                from media.assets
                where id = :id
                """.trimIndent(),
                mapOf("id" to id.value),
            ) { rs, _ -> map(rs) }

        return results.firstOrNull()
    }

    override fun findByIdAndOwner(
        id: AssetId,
        ownerUserId: UUID,
    ): Asset? {
        val results =
            jdbc.query(
                """
                select
                  id,
                  owner_user_id,
                  track_id,
                  type,
                  state,
                  bucket,
                  object_key,
                  content_type,
                  size_bytes,
                  etag,
                  created_at,
                  uploaded_at
                from media.assets
                where id = :id and owner_user_id = :ownerUserId
                """.trimIndent(),
                mapOf("id" to id.value, "ownerUserId" to ownerUserId),
            ) { rs, _ -> map(rs) }

        return results.firstOrNull()
    }

    override fun markUploaded(
        id: AssetId,
        eTag: String?,
        uploadedAt: Instant,
    ): Boolean {
        val updated =
            jdbc.update(
                """
                update media.assets
                set state = :state, etag = :etag, uploaded_at = :uploadedAt
                where id = :id and state = :pendingState
                """.trimIndent(),
                mapOf(
                    "id" to id.value,
                    "state" to AssetState.UPLOADED.name,
                    "pendingState" to AssetState.PENDING_UPLOAD.name,
                    "etag" to eTag,
                    "uploadedAt" to uploadedAt.atOffset(ZoneOffset.UTC),
                ),
            )

        return updated == 1
    }

    private fun map(rs: ResultSet): Asset {
        return Asset(
            id = AssetId(UUID.fromString(rs.getString("id"))),
            ownerUserId = UUID.fromString(rs.getString("owner_user_id")),
            trackId = UUID.fromString(rs.getString("track_id")),
            type = AssetType.valueOf(rs.getString("type")),
            state = AssetState.valueOf(rs.getString("state")),
            bucket = rs.getString("bucket"),
            objectKey = rs.getString("object_key"),
            contentType = rs.getString("content_type"),
            sizeBytes = rs.getLong("size_bytes"),
            eTag = rs.getString("etag"),
            createdAt = rs.getObject("created_at", OffsetDateTime::class.java).toInstant(),
            uploadedAt = rs.getObject("uploaded_at", OffsetDateTime::class.java)?.toInstant(),
        )
    }
}
