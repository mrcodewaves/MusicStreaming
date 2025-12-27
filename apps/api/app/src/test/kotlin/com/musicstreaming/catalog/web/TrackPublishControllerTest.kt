package com.musicstreaming.catalog.web

import com.musicstreaming.api.web.exception.ApiException
import com.musicstreaming.auth.security.UserPrincipal
import com.musicstreaming.catalog.Track
import com.musicstreaming.catalog.TrackId
import com.musicstreaming.catalog.TrackStatus
import com.musicstreaming.catalog.ports.TrackRepository
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import org.mockito.Mockito
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import java.util.UUID

class TrackPublishControllerTest {
    private val trackRepository: TrackRepository = Mockito.mock(TrackRepository::class.java)
    private val clock = Clock.fixed(Instant.parse("2025-01-01T00:00:00Z"), ZoneOffset.UTC)

    private val controller =
        TrackPublishController(
            trackRepository = trackRepository,
            clock = clock,
        )

    @Test
    fun `publishing a missing track returns TRACK_NOT_FOUND`() {
        val userId = UUID.randomUUID()
        val principal = UserPrincipal(userId = userId, sessionId = null)
        val trackId = UUID.randomUUID()

        Mockito.`when`(trackRepository.findByIdAndOwner(TrackId(trackId), userId)).thenReturn(null)

        val ex =
            assertThrows<ApiException> {
                controller.publish(principal = principal, trackId = trackId.toString())
            }

        assertEquals("TRACK_NOT_FOUND", ex.code)
    }

    @Test
    fun `publishing a draft updates status`() {
        val userId = UUID.randomUUID()
        val principal = UserPrincipal(userId = userId, sessionId = null)
        val trackId = UUID.randomUUID()
        val now = Instant.now(clock)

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
        Mockito.`when`(
            trackRepository.updateStatusForOwner(
                id = TrackId(trackId),
                ownerUserId = userId,
                status = TrackStatus.PUBLISHED,
                updatedAt = now,
            ),
        ).thenReturn(true)

        controller.publish(principal = principal, trackId = trackId.toString())
        Mockito.verify(trackRepository).updateStatusForOwner(
            id = TrackId(trackId),
            ownerUserId = userId,
            status = TrackStatus.PUBLISHED,
            updatedAt = now,
        )
    }

    @Test
    fun `publishing is idempotent when already published`() {
        val userId = UUID.randomUUID()
        val principal = UserPrincipal(userId = userId, sessionId = null)
        val trackId = UUID.randomUUID()
        val now = Instant.now(clock)

        Mockito.`when`(trackRepository.findByIdAndOwner(TrackId(trackId), userId)).thenReturn(
            Track(
                id = TrackId(trackId),
                ownerUserId = userId,
                title = "t",
                status = TrackStatus.PUBLISHED,
                rightsAttestedAt = now,
                createdAt = now,
                updatedAt = now,
            ),
        )

        controller.publish(principal = principal, trackId = trackId.toString())
        Mockito.verify(trackRepository).findByIdAndOwner(TrackId(trackId), userId)
        Mockito.verifyNoMoreInteractions(trackRepository)
    }
}
