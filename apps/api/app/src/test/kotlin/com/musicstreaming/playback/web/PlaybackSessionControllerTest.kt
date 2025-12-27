package com.musicstreaming.playback.web

import com.musicstreaming.api.web.exception.ApiException
import com.musicstreaming.auth.security.UserPrincipal
import com.musicstreaming.catalog.Track
import com.musicstreaming.catalog.TrackId
import com.musicstreaming.catalog.TrackStatus
import com.musicstreaming.catalog.ports.TrackRepository
import com.musicstreaming.media.persistence.HlsOutputRecord
import com.musicstreaming.media.persistence.JdbcHlsOutputRepository
import com.musicstreaming.playback.PlaybackTokenProperties
import com.musicstreaming.playback.PlaybackTokenService
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import org.mockito.Mockito
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import java.util.UUID

class PlaybackSessionControllerTest {
    private val trackRepository: TrackRepository = Mockito.mock(TrackRepository::class.java)
    private val hlsOutputRepository: JdbcHlsOutputRepository = Mockito.mock(JdbcHlsOutputRepository::class.java)
    private val tokenService: PlaybackTokenService = Mockito.mock(PlaybackTokenService::class.java)
    private val tokenProperties =
        PlaybackTokenProperties(
            issuer = "test",
            audience = "test",
            secret = "test-secret",
            ttlSeconds = 60,
        )
    private val clock = Clock.fixed(Instant.parse("2025-01-01T00:00:00Z"), ZoneOffset.UTC)

    private val controller =
        PlaybackSessionController(
            trackRepository = trackRepository,
            hlsOutputRepository = hlsOutputRepository,
            tokenService = tokenService,
            tokenProperties = tokenProperties,
            clock = clock,
        )

    @Test
    fun `non-owner can create playback session for published track`() {
        val ownerUserId = UUID.randomUUID()
        val listenerUserId = UUID.randomUUID()
        val principal = UserPrincipal(userId = listenerUserId, sessionId = null)

        val trackId = UUID.randomUUID()
        val track =
            Track(
                id = TrackId(trackId),
                ownerUserId = ownerUserId,
                title = "t",
                status = TrackStatus.PUBLISHED,
                rightsAttestedAt = Instant.now(clock),
                createdAt = Instant.now(clock),
                updatedAt = Instant.now(clock),
            )

        Mockito.`when`(trackRepository.findById(TrackId(trackId))).thenReturn(track)

        val now = Instant.now(clock)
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

        Mockito.`when`(
            tokenService.mint(
                userId = listenerUserId,
                trackId = trackId,
                bucket = "media",
                prefix = "hls/v1/$trackId/x/",
                expiresAt = now.plusSeconds(60),
            ),
        ).thenReturn("token")

        val res =
            controller.createSession(
                principal = principal,
                body = CreatePlaybackSessionRequest(trackId = trackId.toString()),
            )

        assertEquals("/api/v1/playback/hls/master.m3u8?token=token", res.manifestUrl)
    }

    @Test
    fun `non-owner cannot create playback session for draft track`() {
        val ownerUserId = UUID.randomUUID()
        val listenerUserId = UUID.randomUUID()
        val principal = UserPrincipal(userId = listenerUserId, sessionId = null)

        val trackId = UUID.randomUUID()
        val track =
            Track(
                id = TrackId(trackId),
                ownerUserId = ownerUserId,
                title = "t",
                status = TrackStatus.DRAFT,
                rightsAttestedAt = Instant.now(clock),
                createdAt = Instant.now(clock),
                updatedAt = Instant.now(clock),
            )

        Mockito.`when`(trackRepository.findById(TrackId(trackId))).thenReturn(track)

        val ex =
            assertThrows<ApiException> {
                controller.createSession(
                    principal = principal,
                    body = CreatePlaybackSessionRequest(trackId = trackId.toString()),
                )
            }

        assertEquals("TRACK_NOT_FOUND", ex.code)
    }
}
