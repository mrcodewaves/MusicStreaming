package com.musicstreaming.playback.web

import com.musicstreaming.api.web.exception.ApiException
import com.musicstreaming.playback.PlaybackTokenService
import com.musicstreaming.storage.S3StorageProperties
import jakarta.servlet.http.HttpServletResponse
import org.springframework.http.HttpHeaders
import org.springframework.http.HttpStatus
import org.springframework.http.MediaType
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.RestController
import software.amazon.awssdk.services.s3.S3Client
import software.amazon.awssdk.services.s3.model.GetObjectRequest
import software.amazon.awssdk.services.s3.model.NoSuchKeyException
import software.amazon.awssdk.services.s3.model.S3Exception
import software.amazon.awssdk.services.s3.presigner.S3Presigner
import software.amazon.awssdk.services.s3.presigner.model.GetObjectPresignRequest
import java.net.URLEncoder
import java.nio.charset.StandardCharsets
import java.time.Duration

@RestController
@RequestMapping("/api/v1/playback/hls")
class PlaybackHlsController(
    private val tokenService: PlaybackTokenService,
    private val s3Client: S3Client,
    private val s3Presigner: S3Presigner,
    private val s3Properties: S3StorageProperties,
) {
    @GetMapping("/master.m3u8")
    fun master(
        @RequestParam token: String,
    ): ResponseEntity<String> {
        val claims = verifyToken(token)
        val raw = loadText(bucket = claims.bucket, key = "${claims.prefix}master.m3u8")
        val rewritten = rewriteMasterPlaylist(raw = raw, token = token)

        return ResponseEntity.ok()
            .contentType(MediaType.parseMediaType("application/vnd.apple.mpegurl"))
            .body(rewritten)
    }

    @GetMapping("/audio.m3u8")
    fun audio(
        @RequestParam token: String,
    ): ResponseEntity<String> {
        val claims = verifyToken(token)
        val raw = loadText(bucket = claims.bucket, key = "${claims.prefix}audio.m3u8")
        val rewritten = rewriteAudioPlaylist(raw = raw, token = token)

        return ResponseEntity.ok()
            .contentType(MediaType.parseMediaType("application/vnd.apple.mpegurl"))
            .body(rewritten)
    }

    @GetMapping("/file/{name}")
    fun file(
        @PathVariable name: String,
        @RequestParam token: String,
        response: HttpServletResponse,
    ) {
        val claims = verifyToken(token)
        validateFileName(name)
        val key = "${claims.prefix}$name"

        val presigned =
            s3Presigner.presignGetObject(
                GetObjectPresignRequest.builder()
                    .signatureDuration(Duration.ofSeconds(s3Properties.presignTtlSeconds))
                    .getObjectRequest(
                        GetObjectRequest.builder()
                            .bucket(claims.bucket)
                            .key(key)
                            .build(),
                    )
                    .build(),
            )

        response.status = HttpStatus.FOUND.value()
        response.setHeader(HttpHeaders.LOCATION, presigned.url().toString())
    }

    private fun verifyToken(token: String) =
        try {
            tokenService.verify(token)
        } catch (ex: Exception) {
            throw ApiException(
                httpStatus = HttpStatus.UNAUTHORIZED,
                code = "INVALID_PLAYBACK_TOKEN",
                message = "Invalid or expired playback token.",
                retryable = false,
                cause = ex,
            )
        }

    private fun validateFileName(name: String) {
        if (!name.matches(Regex("^[A-Za-z0-9._-]{1,200}$")) || name.contains("..")) {
            throw ApiException(
                httpStatus = HttpStatus.BAD_REQUEST,
                code = "INVALID_HLS_FILE_NAME",
                message = "Invalid HLS file name.",
                retryable = false,
            )
        }
    }

    private fun loadText(
        bucket: String,
        key: String,
    ): String {
        try {
            val request =
                GetObjectRequest.builder()
                    .bucket(bucket)
                    .key(key)
                    .build()
            val bytes = s3Client.getObject(request).use { it.readAllBytes() }
            return String(bytes, StandardCharsets.UTF_8)
        } catch (ex: NoSuchKeyException) {
            throw ApiException(
                httpStatus = HttpStatus.NOT_FOUND,
                code = "HLS_OBJECT_NOT_FOUND",
                message = "HLS object not found.",
                details = mapOf("key" to key),
                retryable = false,
                cause = ex,
            )
        } catch (ex: S3Exception) {
            throw ApiException(
                httpStatus = HttpStatus.BAD_GATEWAY,
                code = "STORAGE_ERROR",
                message = "Storage error when loading HLS object.",
                details = mapOf("key" to key),
                retryable = true,
                cause = ex,
            )
        }
    }

    private fun rewriteMasterPlaylist(
        raw: String,
        token: String,
    ): String {
        val encoded = URLEncoder.encode(token, StandardCharsets.UTF_8)
        val lines = raw.replace("\r\n", "\n").split("\n")
        return lines.joinToString(separator = "\n", postfix = "\n") { line ->
            if (line.isNotBlank() && !line.startsWith("#")) {
                "audio.m3u8?token=$encoded"
            } else {
                line
            }
        }
    }

    private fun rewriteAudioPlaylist(
        raw: String,
        token: String,
    ): String {
        val encoded = URLEncoder.encode(token, StandardCharsets.UTF_8)
        val lines = raw.replace("\r\n", "\n").split("\n")
        return lines.joinToString(separator = "\n", postfix = "\n") { line ->
            if (line.startsWith("#EXT-X-MAP:")) {
                line.replace(Regex("URI=\"([^\"]+)\"")) { match ->
                    val name = match.groupValues[1]
                    "URI=\"file/$name?token=$encoded\""
                }
            } else if (line.isNotBlank() && !line.startsWith("#")) {
                "file/$line?token=$encoded"
            } else {
                line
            }
        }
    }
}
