package com.musicstreaming.catalog.persistence

import com.musicstreaming.catalog.Track
import com.musicstreaming.catalog.TrackId
import com.musicstreaming.catalog.TrackStatus
import com.musicstreaming.catalog.ports.TrackRepository
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate
import org.springframework.stereotype.Repository
import java.sql.ResultSet
import java.time.Instant
import java.time.OffsetDateTime
import java.time.ZoneOffset
import java.util.UUID

@Repository
class JdbcTrackRepository(
    private val jdbc: NamedParameterJdbcTemplate,
) : TrackRepository {
    override fun insert(track: Track) {
        jdbc.update(
            """
            insert into catalog.tracks (
              id,
              owner_user_id,
              title,
              status,
              rights_attested_at,
              created_at,
              updated_at
            ) values (
              :id,
              :ownerUserId,
              :title,
              :status,
              :rightsAttestedAt,
              :createdAt,
              :updatedAt
            )
            """.trimIndent(),
            mapOf(
                "id" to track.id.value,
                "ownerUserId" to track.ownerUserId,
                "title" to track.title,
                "status" to track.status.name,
                "rightsAttestedAt" to track.rightsAttestedAt.atOffset(ZoneOffset.UTC),
                "createdAt" to track.createdAt.atOffset(ZoneOffset.UTC),
                "updatedAt" to track.updatedAt.atOffset(ZoneOffset.UTC),
            ),
        )
    }

    override fun findById(id: TrackId): Track? {
        val results =
            jdbc.query(
                """
                select
                  id,
                  owner_user_id,
                  title,
                  status,
                  rights_attested_at,
                  created_at,
                  updated_at
                from catalog.tracks
                where id = :id
                """.trimIndent(),
                mapOf("id" to id.value),
            ) { rs, _ -> map(rs) }

        return results.firstOrNull()
    }

    override fun findByIdAndOwner(
        id: TrackId,
        ownerUserId: UUID,
    ): Track? {
        val results =
            jdbc.query(
                """
                select
                  id,
                  owner_user_id,
                  title,
                  status,
                  rights_attested_at,
                  created_at,
                  updated_at
                from catalog.tracks
                where id = :id and owner_user_id = :ownerUserId
                """.trimIndent(),
                mapOf("id" to id.value, "ownerUserId" to ownerUserId),
            ) { rs, _ -> map(rs) }

        return results.firstOrNull()
    }

    override fun listByOwner(
        ownerUserId: UUID,
        limit: Int,
        offset: Int,
    ): List<Track> {
        return jdbc.query(
            """
            select
              id,
              owner_user_id,
              title,
              status,
              rights_attested_at,
              created_at,
              updated_at
            from catalog.tracks
            where owner_user_id = :ownerUserId
            order by updated_at desc, id desc
            limit :limit
            offset :offset
            """.trimIndent(),
            mapOf(
                "ownerUserId" to ownerUserId,
                "limit" to limit,
                "offset" to offset,
            ),
        ) { rs, _ -> map(rs) }
    }

    override fun listPublished(
        limit: Int,
        offset: Int,
    ): List<Track> {
        return jdbc.query(
            """
            select
              id,
              owner_user_id,
              title,
              status,
              rights_attested_at,
              created_at,
              updated_at
            from catalog.tracks
            where status = :status
            order by updated_at desc, id desc
            limit :limit
            offset :offset
            """.trimIndent(),
            mapOf(
                "status" to TrackStatus.PUBLISHED.name,
                "limit" to limit,
                "offset" to offset,
            ),
        ) { rs, _ -> map(rs) }
    }

    override fun updateStatusForOwner(
        id: TrackId,
        ownerUserId: UUID,
        status: TrackStatus,
        updatedAt: Instant,
    ): Boolean {
        val updated =
            jdbc.update(
                """
                update catalog.tracks
                set
                  status = :status,
                  updated_at = :updatedAt
                where
                  id = :id
                  and owner_user_id = :ownerUserId
                """.trimIndent(),
                mapOf(
                    "id" to id.value,
                    "ownerUserId" to ownerUserId,
                    "status" to status.name,
                    "updatedAt" to updatedAt.atOffset(ZoneOffset.UTC),
                ),
            )

        return updated == 1
    }

    private fun map(rs: ResultSet): Track {
        return Track(
            id = TrackId(UUID.fromString(rs.getString("id"))),
            ownerUserId = UUID.fromString(rs.getString("owner_user_id")),
            title = rs.getString("title"),
            status = TrackStatus.valueOf(rs.getString("status")),
            rightsAttestedAt = rs.getObject("rights_attested_at", OffsetDateTime::class.java).toInstant(),
            createdAt = rs.getObject("created_at", OffsetDateTime::class.java).toInstant(),
            updatedAt = rs.getObject("updated_at", OffsetDateTime::class.java).toInstant(),
        )
    }
}
