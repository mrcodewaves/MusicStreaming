package com.musicstreaming.media.web

import com.musicstreaming.api.web.exception.ApiException
import com.musicstreaming.auth.security.UserPrincipal
import com.musicstreaming.catalog.Track
import com.musicstreaming.catalog.TrackId
import com.musicstreaming.catalog.TrackStatus
import com.musicstreaming.catalog.ports.TrackRepository
import com.musicstreaming.media.persistence.HlsOutputRecord
import com.musicstreaming.media.persistence.JdbcHlsOutputRepository
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import org.mockito.Mockito
import java.time.Instant
import java.util.UUID

class TrackHlsStatusControllerTest {
    private val trackRepository: TrackRepository = Mockito.mock(TrackRepository::class.java)
    private val hlsOutputRepository: JdbcHlsOutputRepository = Mockito.mock(JdbcHlsOutputRepository::class.java)

    private val controller =
        TrackHlsStatusController(
            trackRepository = trackRepository,
            hlsOutputRepository = hlsOutputRepository,
        )

    @Test
    fun `throws TRACK_NOT_FOUND when track not found`() {
        val userId = UUID.randomUUID()
        val principal = UserPrincipal(userId = userId, sessionId = null)

        val trackId = UUID.randomUUID()
        Mockito.`when`(trackRepository.findByIdAndOwner(TrackId(trackId), userId)).thenReturn(null)

        val ex =
            assertThrows<ApiException> {
                controller.getTrackHlsStatus(principal = principal, trackId = trackId.toString())
            }

        assertEquals("TRACK_NOT_FOUND", ex.code)
    }

    @Test
    fun `returns MISSING when no output row exists`() {
        val userId = UUID.randomUUID()
        val principal = UserPrincipal(userId = userId, sessionId = null)

        val trackId = UUID.randomUUID()
        val now = Instant.now()
        Mockito.`when`(trackRepository.findByIdAndOwner(TrackId(trackId), userId)).thenReturn(
            Track(
                id = TrackId(trackId),
                ownerUserId = userId,
                title = "t",
                status = TrackStatus.DRAFT,
                rightsAttestedAt = now,
                createdAt = now,
                updatedAt = now,
            ),
        )
        Mockito.`when`(hlsOutputRepository.findByTrackId(trackId)).thenReturn(null)

        val res = controller.getTrackHlsStatus(principal = principal, trackId = trackId.toString())
        assertEquals(trackId.toString(), res.trackId)
        assertEquals("MISSING", res.state)
        assertEquals(null, res.error)
        assertEquals(null, res.updatedAt)
    }

    @Test
    fun `returns READY when output exists`() {
        val userId = UUID.randomUUID()
        val principal = UserPrincipal(userId = userId, sessionId = null)

        val trackId = UUID.randomUUID()
        val trackNow = Instant.now()
        Mockito.`when`(trackRepository.findByIdAndOwner(TrackId(trackId), userId)).thenReturn(
            Track(
                id = TrackId(trackId),
                ownerUserId = userId,
                title = "t",
                status = TrackStatus.DRAFT,
                rightsAttestedAt = trackNow,
                createdAt = trackNow,
                updatedAt = trackNow,
            ),
        )

        val now = Instant.now()
        Mockito.`when`(hlsOutputRepository.findByTrackId(trackId)).thenReturn(
            HlsOutputRecord(
                trackId = trackId,
                sourceAssetId = UUID.randomUUID(),
                state = "READY",
                bucket = "media",
                masterKey = "hls/v1/$trackId/x/master.m3u8",
                error = null,
                createdAt = now,
                updatedAt = now,
            ),
        )

        val res = controller.getTrackHlsStatus(principal = principal, trackId = trackId.toString())
        assertEquals("READY", res.state)
        assertEquals(now.toString(), res.updatedAt)
    }
}
