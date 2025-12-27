package com.musicstreaming.catalog.web

import com.musicstreaming.api.web.exception.ApiException
import com.musicstreaming.auth.security.UserPrincipal
import com.musicstreaming.catalog.Track
import com.musicstreaming.catalog.TrackId
import com.musicstreaming.catalog.TrackStatus
import com.musicstreaming.catalog.ports.TrackRepository
import com.musicstreaming.media.persistence.HlsOutputRecord
import com.musicstreaming.media.persistence.JdbcHlsOutputRepository
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import org.mockito.Mockito
import java.time.Instant
import java.util.UUID

class MyTracksControllerTest {
    private val trackRepository: TrackRepository = Mockito.mock(TrackRepository::class.java)
    private val hlsOutputRepository: JdbcHlsOutputRepository = Mockito.mock(JdbcHlsOutputRepository::class.java)

    private val controller =
        MyTracksController(
            trackRepository = trackRepository,
            hlsOutputRepository = hlsOutputRepository,
        )

    @Test
    fun `lists tracks enriched with HLS status`() {
        val userId = UUID.randomUUID()
        val principal = UserPrincipal(userId = userId, sessionId = null)

        val now = Instant.now()
        val t1Id = UUID.randomUUID()
        val t2Id = UUID.randomUUID()
        val t1 =
            Track(
                id = TrackId(t1Id),
                ownerUserId = userId,
                title = "one",
                status = TrackStatus.DRAFT,
                rightsAttestedAt = now,
                createdAt = now,
                updatedAt = now,
            )
        val t2 =
            Track(
                id = TrackId(t2Id),
                ownerUserId = userId,
                title = "two",
                status = TrackStatus.DRAFT,
                rightsAttestedAt = now,
                createdAt = now,
                updatedAt = now,
            )

        Mockito.`when`(trackRepository.listByOwner(ownerUserId = userId, limit = 21, offset = 0)).thenReturn(listOf(t1, t2))
        Mockito.`when`(hlsOutputRepository.findByTrackIds(listOf(t1Id, t2Id))).thenReturn(
            mapOf(
                t2Id to
                    HlsOutputRecord(
                        trackId = t2Id,
                        sourceAssetId = UUID.randomUUID(),
                        state = "READY",
                        bucket = "media",
                        masterKey = "hls/v1/$t2Id/x/master.m3u8",
                        error = null,
                        createdAt = now,
                        updatedAt = now,
                    ),
            ),
        )

        val res = controller.listMine(principal = principal, limit = 20, offset = 0)
        assertEquals(2, res.items.size)
        assertEquals(t1Id.toString(), res.items[0].id)
        assertEquals("MISSING", res.items[0].hls.state)
        assertEquals(t2Id.toString(), res.items[1].id)
        assertEquals("READY", res.items[1].hls.state)
        assertNull(res.nextOffset)
    }

    @Test
    fun `invalid pagination throws ApiException`() {
        val userId = UUID.randomUUID()
        val principal = UserPrincipal(userId = userId, sessionId = null)

        val ex1 = assertThrows<ApiException> { controller.listMine(principal = principal, limit = 0, offset = 0) }
        assertEquals("INVALID_PAGINATION", ex1.code)

        val ex2 = assertThrows<ApiException> { controller.listMine(principal = principal, limit = 20, offset = -1) }
        assertEquals("INVALID_PAGINATION", ex2.code)
    }
}
