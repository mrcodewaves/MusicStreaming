package com.musicstreaming.media.web

import com.musicstreaming.api.web.exception.ApiException
import com.musicstreaming.auth.security.UserPrincipal
import com.musicstreaming.catalog.TrackId
import com.musicstreaming.catalog.ports.TrackRepository
import com.musicstreaming.media.Asset
import com.musicstreaming.media.AssetId
import com.musicstreaming.media.AssetState
import com.musicstreaming.media.AssetType
import com.musicstreaming.media.jobs.MediaJobQueue
import com.musicstreaming.media.persistence.JdbcHlsOutputRepository
import com.musicstreaming.media.ports.AssetRepository
import com.musicstreaming.storage.S3StorageProperties
import jakarta.validation.Valid
import jakarta.validation.constraints.Min
import jakarta.validation.constraints.Size
import org.springframework.http.HttpStatus
import org.springframework.security.core.annotation.AuthenticationPrincipal
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController
import software.amazon.awssdk.services.s3.S3Client
import software.amazon.awssdk.services.s3.model.GetObjectRequest
import software.amazon.awssdk.services.s3.model.HeadObjectRequest
import software.amazon.awssdk.services.s3.model.ListObjectsV2Request
import software.amazon.awssdk.services.s3.model.NoSuchKeyException
import software.amazon.awssdk.services.s3.model.PutObjectRequest
import software.amazon.awssdk.services.s3.model.S3Exception
import software.amazon.awssdk.services.s3.presigner.S3Presigner
import software.amazon.awssdk.services.s3.presigner.model.GetObjectPresignRequest
import software.amazon.awssdk.services.s3.presigner.model.PresignedPutObjectRequest
import software.amazon.awssdk.services.s3.presigner.model.PutObjectPresignRequest
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.util.UUID

data class CreateUploadRequest(
    val trackId: String,
    @field:Size(min = 1, max = 300)
    val fileName: String,
    @field:Size(min = 3, max = 100)
    val contentType: String,
    @field:Min(1)
    val sizeBytes: Long,
)

data class UploadResponse(
    val uploadId: String,
    val putUrl: String,
    val expiresAt: String,
    val requiredHeaders: Map<String, String>,
)

data class UploadStatusResponse(
    val uploadId: String,
    val state: String,
    val bucket: String,
    val objectKey: String,
    val contentType: String,
    val sizeBytes: Long,
    val eTag: String?,
)

data class CompleteUploadResponse(
    val uploadId: String,
    val state: String,
    val eTag: String?,
    val uploadedAt: String,
)

data class DownloadUrlResponse(
    val uploadId: String,
    val url: String,
    val expiresAt: String,
)

@RestController
@RequestMapping("/api/v1/media/uploads")
class UploadController(
    private val trackRepository: TrackRepository,
    private val assetRepository: AssetRepository,
    private val hlsOutputRepository: JdbcHlsOutputRepository,
    private val mediaJobQueue: MediaJobQueue,
    private val s3Client: S3Client,
    private val s3Presigner: S3Presigner,
    private val s3Properties: S3StorageProperties,
    private val clock: Clock,
) {
    @PostMapping
    fun createUpload(
        @AuthenticationPrincipal principal: UserPrincipal,
        @Valid @RequestBody body: CreateUploadRequest,
    ): UploadResponse {
        val trackId = parseUuid(body.trackId, "trackId")
        val track =
            trackRepository.findByIdAndOwner(TrackId(trackId), principal.userId)
                ?: throw ApiException(
                    httpStatus = HttpStatus.NOT_FOUND,
                    code = "TRACK_NOT_FOUND",
                    message = "Track not found.",
                    retryable = false,
                )

        val contentType = body.contentType.trim()
        if (!contentType.startsWith("audio/")) {
            throw ApiException(
                httpStatus = HttpStatus.BAD_REQUEST,
                code = "UNSUPPORTED_CONTENT_TYPE",
                message = "Only audio uploads are supported.",
                details = mapOf("contentType" to contentType),
                retryable = false,
            )
        }

        val now = Instant.now(clock)
        val assetId = AssetId(UUID.randomUUID())
        val objectKey = buildObjectKey(track.id.value, assetId.value, body.fileName)

        val asset =
            Asset(
                id = assetId,
                ownerUserId = principal.userId,
                trackId = track.id.value,
                type = AssetType.ORIGINAL_AUDIO,
                state = AssetState.PENDING_UPLOAD,
                bucket = s3Properties.bucket,
                objectKey = objectKey,
                contentType = contentType,
                sizeBytes = body.sizeBytes,
                eTag = null,
                createdAt = now,
                uploadedAt = null,
            )
        assetRepository.insert(asset)

        val presigned = presignPut(asset)
        return UploadResponse(
            uploadId = asset.id.value.toString(),
            putUrl = presigned.url().toString(),
            expiresAt = now.plusSeconds(s3Properties.presignTtlSeconds).toString(),
            requiredHeaders = mapOf("Content-Type" to asset.contentType),
        )
    }

    @GetMapping("/{uploadId}")
    fun uploadStatus(
        @AuthenticationPrincipal principal: UserPrincipal,
        @PathVariable uploadId: String,
    ): UploadStatusResponse {
        val assetId = AssetId(parseUuid(uploadId, "uploadId"))
        val asset =
            assetRepository.findByIdAndOwner(assetId, principal.userId)
                ?: throw ApiException(
                    httpStatus = HttpStatus.NOT_FOUND,
                    code = "UPLOAD_NOT_FOUND",
                    message = "Upload not found.",
                    retryable = false,
                )

        return UploadStatusResponse(
            uploadId = asset.id.value.toString(),
            state = asset.state.name,
            bucket = asset.bucket,
            objectKey = asset.objectKey,
            contentType = asset.contentType,
            sizeBytes = asset.sizeBytes,
            eTag = asset.eTag,
        )
    }

    @PostMapping("/{uploadId}/complete")
    fun completeUpload(
        @AuthenticationPrincipal principal: UserPrincipal,
        @PathVariable uploadId: String,
    ): CompleteUploadResponse {
        val assetId = AssetId(parseUuid(uploadId, "uploadId"))
        val asset =
            assetRepository.findByIdAndOwner(assetId, principal.userId)
                ?: throw ApiException(
                    httpStatus = HttpStatus.NOT_FOUND,
                    code = "UPLOAD_NOT_FOUND",
                    message = "Upload not found.",
                    retryable = false,
                )

        if (asset.state != AssetState.PENDING_UPLOAD) {
            throw ApiException(
                httpStatus = HttpStatus.CONFLICT,
                code = "UPLOAD_NOT_PENDING",
                message = "Upload is not pending.",
                details = mapOf("state" to asset.state.name),
                retryable = false,
            )
        }

        val head =
            try {
                s3Client.headObject(
                    HeadObjectRequest.builder()
                        .bucket(asset.bucket)
                        .key(asset.objectKey)
                        .build(),
                )
            } catch (ex: NoSuchKeyException) {
                throw ApiException(
                    httpStatus = HttpStatus.BAD_REQUEST,
                    code = "UPLOAD_NOT_FOUND_IN_STORAGE",
                    message = "Uploaded object not found in storage.",
                    retryable = true,
                    cause = ex,
                )
            } catch (ex: S3Exception) {
                throw ApiException(
                    httpStatus = HttpStatus.BAD_GATEWAY,
                    code = "STORAGE_ERROR",
                    message = "Storage error when checking uploaded object.",
                    retryable = true,
                    cause = ex,
                )
            }

        val size = head.contentLength()
        if (size != asset.sizeBytes) {
            throw ApiException(
                httpStatus = HttpStatus.BAD_REQUEST,
                code = "UPLOAD_SIZE_MISMATCH",
                message = "Uploaded object size does not match expected size.",
                details = mapOf("expectedSizeBytes" to asset.sizeBytes, "actualSizeBytes" to size),
                retryable = false,
            )
        }

        val uploadedAt = Instant.now(clock)
        val etag = resolveEtag(asset, head)
        val updated = assetRepository.markUploaded(asset.id, etag, uploadedAt)
        if (!updated) {
            throw ApiException(
                httpStatus = HttpStatus.CONFLICT,
                code = "UPLOAD_STATE_CHANGED",
                message = "Upload state changed; retry.",
                retryable = true,
            )
        }

        val masterKey = "hls/v1/${asset.trackId}/${asset.id.value}/master.m3u8"
        hlsOutputRepository.upsertPending(
            trackId = asset.trackId,
            sourceAssetId = asset.id.value,
            bucket = s3Properties.bucket,
            masterKey = masterKey,
            now = uploadedAt,
        )
        mediaJobQueue.enqueueHlsPackageV1(trackId = asset.trackId, assetId = asset.id.value)

        return CompleteUploadResponse(
            uploadId = asset.id.value.toString(),
            state = AssetState.UPLOADED.name,
            eTag = etag,
            uploadedAt = uploadedAt.toString(),
        )
    }

    private fun resolveEtag(
        asset: Asset,
        head: software.amazon.awssdk.services.s3.model.HeadObjectResponse,
    ): String? {
        val fromHead = normalizeEtag(extractEtag(head))
        if (fromHead != null) return fromHead

        return try {
            val list =
                s3Client.listObjectsV2(
                    ListObjectsV2Request.builder()
                        .bucket(asset.bucket)
                        .prefix(asset.objectKey)
                        .maxKeys(1)
                        .build(),
                )
            val match = list.contents().firstOrNull { it.key() == asset.objectKey }
            normalizeEtag(match?.eTag())
        } catch (_: Exception) {
            null
        }
    }

    @GetMapping("/{uploadId}/download")
    fun downloadUrl(
        @AuthenticationPrincipal principal: UserPrincipal,
        @PathVariable uploadId: String,
    ): DownloadUrlResponse {
        val assetId = AssetId(parseUuid(uploadId, "uploadId"))
        val asset =
            assetRepository.findByIdAndOwner(assetId, principal.userId)
                ?: throw ApiException(
                    httpStatus = HttpStatus.NOT_FOUND,
                    code = "UPLOAD_NOT_FOUND",
                    message = "Upload not found.",
                    retryable = false,
                )

        if (asset.state != AssetState.UPLOADED) {
            throw ApiException(
                httpStatus = HttpStatus.CONFLICT,
                code = "UPLOAD_NOT_UPLOADED",
                message = "Upload is not ready for download.",
                details = mapOf("state" to asset.state.name),
                retryable = false,
            )
        }

        val now = Instant.now(clock)
        val getRequest =
            GetObjectRequest.builder()
                .bucket(asset.bucket)
                .key(asset.objectKey)
                .responseContentType(asset.contentType)
                .build()

        val presigned =
            s3Presigner.presignGetObject(
                GetObjectPresignRequest.builder()
                    .signatureDuration(Duration.ofSeconds(s3Properties.presignTtlSeconds))
                    .getObjectRequest(getRequest)
                    .build(),
            )

        return DownloadUrlResponse(
            uploadId = asset.id.value.toString(),
            url = presigned.url().toString(),
            expiresAt = now.plusSeconds(s3Properties.presignTtlSeconds).toString(),
        )
    }

    private fun presignPut(asset: Asset): PresignedPutObjectRequest {
        val putRequest =
            PutObjectRequest.builder()
                .bucket(asset.bucket)
                .key(asset.objectKey)
                .contentType(asset.contentType)
                .build()

        return s3Presigner.presignPutObject(
            PutObjectPresignRequest.builder()
                .signatureDuration(Duration.ofSeconds(s3Properties.presignTtlSeconds))
                .putObjectRequest(putRequest)
                .build(),
        )
    }

    private fun extractEtag(head: software.amazon.awssdk.services.s3.model.HeadObjectResponse): String? {
        val model = head.eTag()
        if (!model.isNullOrBlank()) return model

        val headers = head.sdkHttpResponse().headers()
        val raw =
            headers.entries
                .firstOrNull { (k, _) -> k.equals("etag", ignoreCase = true) }
                ?.value
                ?.firstOrNull()
        return raw
    }

    private fun normalizeEtag(etag: String?): String? {
        val trimmed = etag?.trim()?.trim('"')
        return trimmed?.ifBlank { null }
    }

    private fun buildObjectKey(
        trackId: UUID,
        assetId: UUID,
        fileName: String,
    ): String {
        val safeName =
            fileName.trim()
                .replace(Regex("[^A-Za-z0-9._-]"), "_")
                .take(120)
                .ifBlank { "upload" }
        return "uploads/original/$trackId/$assetId/$safeName"
    }

    private fun parseUuid(
        value: String,
        field: String,
    ): UUID {
        return try {
            UUID.fromString(value)
        } catch (ex: IllegalArgumentException) {
            throw ApiException(
                httpStatus = HttpStatus.BAD_REQUEST,
                code = "INVALID_UUID",
                message = "Invalid UUID.",
                details = mapOf("field" to field),
                retryable = false,
                cause = ex,
            )
        }
    }
}
