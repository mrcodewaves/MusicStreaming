package com.musicstreaming.media.persistence

import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate
import org.springframework.stereotype.Repository
import java.time.Instant
import java.time.ZoneOffset
import java.util.UUID

data class HlsOutputRecord(
    val trackId: UUID,
    val sourceAssetId: UUID,
    val state: String,
    val bucket: String,
    val masterKey: String,
    val error: String?,
    val createdAt: Instant,
    val updatedAt: Instant,
)

@Repository
class JdbcHlsOutputRepository(
    private val jdbc: NamedParameterJdbcTemplate,
) {
    fun upsertPending(
        trackId: UUID,
        sourceAssetId: UUID,
        bucket: String,
        masterKey: String,
        now: Instant,
    ) {
        jdbc.update(
            """
            insert into media.hls_outputs (
              track_id,
              source_asset_id,
              state,
              bucket,
              master_key,
              error,
              created_at,
              updated_at
            ) values (
              :trackId,
              :sourceAssetId,
              :state,
              :bucket,
              :masterKey,
              null,
              :now,
              :now
            )
            on conflict (track_id) do update
            set
              source_asset_id = excluded.source_asset_id,
              state = excluded.state,
              bucket = excluded.bucket,
              master_key = excluded.master_key,
              error = null,
              updated_at = excluded.updated_at
            """.trimIndent(),
            mapOf(
                "trackId" to trackId,
                "sourceAssetId" to sourceAssetId,
                "state" to "PENDING",
                "bucket" to bucket,
                "masterKey" to masterKey,
                "now" to now.atOffset(ZoneOffset.UTC),
            ),
        )
    }

    fun findByTrackId(trackId: UUID): HlsOutputRecord? {
        val results =
            jdbc.query(
                """
                select
                  track_id,
                  source_asset_id,
                  state,
                  bucket,
                  master_key,
                  error,
                  created_at,
                  updated_at
                from media.hls_outputs
                where track_id = :trackId
                """.trimIndent(),
                mapOf("trackId" to trackId),
            ) { rs, _ ->
                HlsOutputRecord(
                    trackId = UUID.fromString(rs.getString("track_id")),
                    sourceAssetId = UUID.fromString(rs.getString("source_asset_id")),
                    state = rs.getString("state"),
                    bucket = rs.getString("bucket"),
                    masterKey = rs.getString("master_key"),
                    error = rs.getString("error"),
                    createdAt = rs.getObject("created_at", java.time.OffsetDateTime::class.java).toInstant(),
                    updatedAt = rs.getObject("updated_at", java.time.OffsetDateTime::class.java).toInstant(),
                )
            }

        return results.firstOrNull()
    }

    /**
     * Returns HLS packaging outputs for the given track IDs.
     *
     * This is used by list endpoints (e.g., “My Tracks”) to avoid N+1 calls when rendering track
     * libraries with packaging status.
     */
    fun findByTrackIds(trackIds: List<UUID>): Map<UUID, HlsOutputRecord> {
        if (trackIds.isEmpty()) return emptyMap()

        val results =
            jdbc.query(
                """
                select
                  track_id,
                  source_asset_id,
                  state,
                  bucket,
                  master_key,
                  error,
                  created_at,
                  updated_at
                from media.hls_outputs
                where track_id in (:trackIds)
                """.trimIndent(),
                mapOf("trackIds" to trackIds),
            ) { rs, _ ->
                HlsOutputRecord(
                    trackId = UUID.fromString(rs.getString("track_id")),
                    sourceAssetId = UUID.fromString(rs.getString("source_asset_id")),
                    state = rs.getString("state"),
                    bucket = rs.getString("bucket"),
                    masterKey = rs.getString("master_key"),
                    error = rs.getString("error"),
                    createdAt = rs.getObject("created_at", java.time.OffsetDateTime::class.java).toInstant(),
                    updatedAt = rs.getObject("updated_at", java.time.OffsetDateTime::class.java).toInstant(),
                )
            }

        return results.associateBy { it.trackId }
    }
}
