package com.musicstreaming.worker.media.jobs

import com.fasterxml.jackson.databind.ObjectMapper
import com.musicstreaming.worker.media.config.S3StorageProperties
import com.musicstreaming.worker.media.config.WorkerMediaProperties
import org.slf4j.LoggerFactory
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate
import org.springframework.stereotype.Component
import software.amazon.awssdk.core.sync.RequestBody
import software.amazon.awssdk.core.sync.ResponseTransformer
import software.amazon.awssdk.services.s3.S3Client
import software.amazon.awssdk.services.s3.model.GetObjectRequest
import software.amazon.awssdk.services.s3.model.PutObjectRequest
import java.nio.file.Files
import java.nio.file.Path
import java.time.Instant
import java.time.OffsetDateTime
import java.time.ZoneOffset
import java.util.UUID
import kotlin.io.path.absolutePathString
import kotlin.io.path.name

@Component
class HlsPackageJobProcessor(
    private val jdbc: NamedParameterJdbcTemplate,
    private val s3Client: S3Client,
    private val s3StorageProperties: S3StorageProperties,
    private val workerMediaProperties: WorkerMediaProperties,
    private val objectMapper: ObjectMapper,
) : MediaJobProcessor {
    private val log = LoggerFactory.getLogger(javaClass)

    override fun process(job: MediaJob) {
        if (job.type != MediaJobType.HLS_PACKAGE_V1) return

        val trackId = UUID.fromString(job.trackId)
        val assetId = UUID.fromString(job.assetId)

        val output =
            jdbc.query(
                """
                select
                  track_id,
                  source_asset_id,
                  state,
                  bucket,
                  master_key
                from media.hls_outputs
                where track_id = :trackId
                """.trimIndent(),
                mapOf("trackId" to trackId),
            ) { rs, _ ->
                HlsOutputRow(
                    trackId = UUID.fromString(rs.getString("track_id")),
                    sourceAssetId = UUID.fromString(rs.getString("source_asset_id")),
                    state = rs.getString("state"),
                    bucket = rs.getString("bucket"),
                    masterKey = rs.getString("master_key"),
                )
            }.firstOrNull() ?: throw IllegalStateException("hls_outputs row missing for trackId=$trackId")

        if (output.sourceAssetId != assetId) {
            log.info("Skipping job because sourceAssetId changed: expected={}, current={}", assetId, output.sourceAssetId)
            return
        }

        if (output.state == "READY") {
            log.info("Skipping job because already READY trackId={}", trackId)
            return
        }

        val asset =
            jdbc.query(
                """
                select
                  id,
                  state,
                  bucket,
                  object_key,
                  content_type
                from media.assets
                where id = :assetId
                """.trimIndent(),
                mapOf("assetId" to assetId),
            ) { rs, _ ->
                AssetRow(
                    id = UUID.fromString(rs.getString("id")),
                    state = rs.getString("state"),
                    bucket = rs.getString("bucket"),
                    objectKey = rs.getString("object_key"),
                    contentType = rs.getString("content_type"),
                )
            }.firstOrNull() ?: throw IllegalStateException("asset row missing assetId=$assetId")

        if (asset.state != "UPLOADED") {
            throw IllegalStateException("asset is not UPLOADED (state=${asset.state}) assetId=$assetId")
        }

        markProcessing(trackId)

        val workRoot = Path.of(workerMediaProperties.workDir)
        Files.createDirectories(workRoot)

        val jobDir = Files.createTempDirectory(workRoot, "hls-$trackId-")
        try {
            val inputFile = jobDir.resolve("input")
            s3Client.getObject(
                GetObjectRequest.builder()
                    .bucket(asset.bucket)
                    .key(asset.objectKey)
                    .build(),
                ResponseTransformer.toFile(inputFile),
            )

            val outDir = jobDir.resolve("out")
            Files.createDirectories(outDir)

            val durationSeconds = probeDurationSeconds(inputFile)
            if (durationSeconds <= 0.0) {
                throw IllegalStateException("ffprobe returned invalid duration=$durationSeconds")
            }

            packageHlsAudio(inputFile, outDir)
            writeMasterPlaylist(outDir)

            val prefix = output.masterKey.removeSuffix("/master.m3u8")
            uploadDirectory(outDir, output.bucket, prefix)

            markReady(trackId)
            log.info("HLS packaged trackId={} durationSeconds={}", trackId, durationSeconds)
        } catch (ex: Exception) {
            markFailed(trackId, ex)
            throw ex
        } finally {
            jobDir.toFile().deleteRecursively()
        }
    }

    private fun probeDurationSeconds(inputFile: Path): Double {
        val process =
            ProcessBuilder(
                "ffprobe",
                "-v",
                "error",
                "-show_entries",
                "format=duration",
                "-of",
                "json",
                inputFile.absolutePathString(),
            ).redirectErrorStream(true)
                .start()

        val output = process.inputStream.bufferedReader().readText()
        val exit = process.waitFor()
        if (exit != 0) {
            throw IllegalStateException("ffprobe failed exit=$exit output=${output.take(2000)}")
        }

        val json = objectMapper.readTree(output)
        val duration = json.path("format").path("duration").asText()
        return duration.toDoubleOrNull() ?: 0.0
    }

    private fun packageHlsAudio(
        inputFile: Path,
        outDir: Path,
    ) {
        val bitrate = workerMediaProperties.audioBitrateKbps
        val segmentSeconds = workerMediaProperties.segmentSeconds

        val segmentPattern = outDir.resolve("seg_%05d.m4s").absolutePathString()
        val variantPlaylist = outDir.resolve("audio.m3u8").absolutePathString()

        val process =
            ProcessBuilder(
                "ffmpeg",
                "-y",
                "-i",
                inputFile.absolutePathString(),
                "-vn",
                "-c:a",
                "aac",
                "-b:a",
                "${bitrate}k",
                "-ac",
                "2",
                "-ar",
                "44100",
                "-f",
                "hls",
                "-hls_time",
                segmentSeconds.toString(),
                "-hls_playlist_type",
                "vod",
                "-hls_flags",
                "independent_segments",
                "-hls_segment_type",
                "fmp4",
                "-hls_segment_filename",
                segmentPattern,
                variantPlaylist,
            ).redirectErrorStream(true)
                .start()

        val output = process.inputStream.bufferedReader().readText()
        val exit = process.waitFor()
        if (exit != 0) {
            throw IllegalStateException("ffmpeg failed exit=$exit output=${output.take(4000)}")
        }
    }

    private fun writeMasterPlaylist(outDir: Path) {
        val master = outDir.resolve("master.m3u8")
        master.toFile().writeText(
            """
            #EXTM3U
            #EXT-X-VERSION:7
            #EXT-X-STREAM-INF:BANDWIDTH=160000,CODECS="mp4a.40.2"
            audio.m3u8
            """.trimIndent() + "\n",
        )
    }

    private fun uploadDirectory(
        dir: Path,
        bucket: String,
        prefix: String,
    ) {
        Files.list(dir).use { paths ->
            paths.filter { Files.isRegularFile(it) }.forEach { file ->
                val key = "$prefix/${file.name}"
                val contentType =
                    when {
                        file.name.endsWith(".m3u8") -> "application/vnd.apple.mpegurl"
                        file.name.endsWith(".m4s") -> "video/iso.segment"
                        file.name.endsWith(".mp4") -> "video/mp4"
                        else -> "application/octet-stream"
                    }

                s3Client.putObject(
                    PutObjectRequest.builder()
                        .bucket(bucket)
                        .key(key)
                        .contentType(contentType)
                        .build(),
                    RequestBody.fromFile(file),
                )
            }
        }
    }

    private fun markProcessing(trackId: UUID) {
        val now = OffsetDateTime.ofInstant(Instant.now(), ZoneOffset.UTC)
        jdbc.update(
            """
            update media.hls_outputs
            set state = 'PROCESSING', updated_at = :now, error = null
            where track_id = :trackId
            """.trimIndent(),
            mapOf("trackId" to trackId, "now" to now),
        )
    }

    private fun markReady(trackId: UUID) {
        val now = OffsetDateTime.ofInstant(Instant.now(), ZoneOffset.UTC)
        jdbc.update(
            """
            update media.hls_outputs
            set state = 'READY', updated_at = :now, error = null
            where track_id = :trackId
            """.trimIndent(),
            mapOf("trackId" to trackId, "now" to now),
        )
    }

    private fun markFailed(
        trackId: UUID,
        ex: Exception,
    ) {
        val now = OffsetDateTime.ofInstant(Instant.now(), ZoneOffset.UTC)
        jdbc.update(
            """
            update media.hls_outputs
            set state = 'FAILED', updated_at = :now, error = :error
            where track_id = :trackId
            """.trimIndent(),
            mapOf(
                "trackId" to trackId,
                "now" to now,
                "error" to ex.message?.take(2000),
            ),
        )
    }

    data class HlsOutputRow(
        val trackId: UUID,
        val sourceAssetId: UUID,
        val state: String,
        val bucket: String,
        val masterKey: String,
    )

    data class AssetRow(
        val id: UUID,
        val state: String,
        val bucket: String,
        val objectKey: String,
        val contentType: String,
    )
}
