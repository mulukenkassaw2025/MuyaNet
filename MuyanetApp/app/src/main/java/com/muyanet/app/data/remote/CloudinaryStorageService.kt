package com.muyanet.app.data.remote

import android.content.Context
import android.net.Uri
import com.google.firebase.auth.FirebaseAuth
import com.muyanet.app.BuildConfig
import com.muyanet.app.data.model.MAX_PORTFOLIO_IMAGE_SIZE_BYTES
import com.muyanet.app.data.model.MAX_VERIFICATION_DOCUMENT_SIZE_BYTES
import com.muyanet.app.data.model.SUPPORTED_PORTFOLIO_IMAGE_TYPES
import com.muyanet.app.data.model.SUPPORTED_VERIFICATION_DOCUMENT_TYPES
import com.muyanet.app.data.model.detectPortfolioImageContentType
import com.muyanet.app.data.model.detectVerificationDocumentContentType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.BufferedInputStream
import java.io.DataOutputStream
import java.io.IOException
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.UUID

enum class CloudinaryUploadPurpose {
    PROFILE_PHOTO,
    PORTFOLIO_IMAGE,
    VERIFICATION_DOCUMENT
}

enum class CloudinaryResourceType(val apiValue: String) {
    IMAGE("image"),
    RAW("raw")
}

enum class CloudinaryDeliveryType {
    UPLOAD
}

data class CloudinaryUploadConfig(
    val cloudName: String = BuildConfig.CLOUDINARY_CLOUD_NAME,
    val profileUploadPreset: String = BuildConfig.CLOUDINARY_PROFILE_UPLOAD_PRESET,
    val portfolioUploadPreset: String = BuildConfig.CLOUDINARY_PORTFOLIO_UPLOAD_PRESET,
    val verificationUploadPreset: String = BuildConfig.CLOUDINARY_VERIFICATION_UPLOAD_PRESET
)

data class CloudinaryUploadResult(
    val publicId: String,
    val secureUrl: String,
    val resourceType: CloudinaryResourceType,
    val deliveryType: CloudinaryDeliveryType = CloudinaryDeliveryType.UPLOAD,
    val sizeBytes: Long,
    val deleteToken: String? = null
)

class CloudinaryStorageException(message: String, cause: Throwable? = null) :
    Exception(message, cause)

private data class InspectedAsset(
    val contentType: String,
    val sizeBytes: Long
)

class CloudinaryStorageService(
    private val authProvider: () -> FirebaseAuth = { FirebaseService.auth },
    private val configProvider: () -> CloudinaryUploadConfig = { CloudinaryUploadConfig() },
    private val apiBaseUrlProvider: (String) -> String = { cloudName ->
        "https://api.cloudinary.com/v1_1/$cloudName"
    },
    private val uidProvider: (() -> String?)? = null,
    private val contextProvider: (() -> Context)? = null
) {
    constructor(auth: FirebaseAuth) : this(authProvider = { auth })

    private fun resolveContentResolver() =
        (contextProvider?.invoke() ?: authProvider().app.applicationContext).contentResolver

    private fun resolveUid(): String? =
        if (uidProvider != null) uidProvider.invoke() else authProvider().currentUser?.uid
    suspend fun uploadProfilePhoto(
        uri: Uri,
        ownerUid: String? = null,
        onProgress: (Int) -> Unit = {}
    ): CloudinaryUploadResult {
        val resolver = resolveContentResolver()
        return uploadProfilePhotoFromStream(
            declaredContentType = resolver.getType(uri)?.lowercase(),
            openStream = { resolver.openInputStream(uri) },
            ownerUid = ownerUid,
            onProgress = onProgress
        )
    }

    internal suspend fun uploadProfilePhotoFromStream(
        declaredContentType: String?,
        openStream: () -> InputStream?,
        ownerUid: String? = null,
        onProgress: (Int) -> Unit = {}
    ): CloudinaryUploadResult {
        val uid = resolveAuthorizedUid(ownerUid)
        val inspected = inspectImageStream(
            declaredContentType = declaredContentType,
            openStream = openStream,
            expectedContentType = null
        )
        val publicId = "profilePhotos/$uid/profile-${UUID.randomUUID()}"
        return executeUnsignedUpload(
            purpose = CloudinaryUploadPurpose.PROFILE_PHOTO,
            resourceType = CloudinaryResourceType.IMAGE,
            publicId = publicId,
            fileName = "profile.${extensionForMime(inspected.contentType)}",
            contentType = inspected.contentType,
            totalBytes = inspected.sizeBytes,
            openStream = openStream,
            onProgress = onProgress
        )
    }

    suspend fun uploadPortfolioImage(
        uri: Uri,
        imageId: String,
        contentType: String,
        sizeBytes: Long,
        ownerUid: String? = null,
        onProgress: (Int) -> Unit = {}
    ): CloudinaryUploadResult {
        val resolver = resolveContentResolver()
        return uploadPortfolioImageFromStream(
            openStream = { resolver.openInputStream(uri) },
            imageId = imageId,
            contentType = contentType,
            sizeBytes = sizeBytes,
            ownerUid = ownerUid,
            onProgress = onProgress
        )
    }

    internal suspend fun uploadPortfolioImageFromStream(
        openStream: () -> InputStream?,
        imageId: String,
        contentType: String,
        sizeBytes: Long,
        ownerUid: String? = null,
        onProgress: (Int) -> Unit = {}
    ): CloudinaryUploadResult {
        val uid = resolveAuthorizedUid(ownerUid)
        if (!SAFE_ID_REGEX.matches(imageId)) {
            throw CloudinaryStorageException("Invalid portfolio image identifier.")
        }
        if (contentType !in SUPPORTED_PORTFOLIO_IMAGE_TYPES ||
            sizeBytes !in 1L..MAX_PORTFOLIO_IMAGE_SIZE_BYTES.toLong()
        ) {
            throw CloudinaryStorageException(
                "Choose a JPEG, PNG, or WebP image no larger than 5 MB."
            )
        }
        val inspected = inspectImageStream(
            declaredContentType = contentType,
            openStream = openStream,
            expectedContentType = contentType
        )
        val expectedPublicId = "technicianPortfolios/$uid/$imageId"
        val result = executeUnsignedUpload(
            purpose = CloudinaryUploadPurpose.PORTFOLIO_IMAGE,
            resourceType = CloudinaryResourceType.IMAGE,
            publicId = expectedPublicId,
            fileName = "$imageId.${extensionForMime(contentType)}",
            contentType = contentType,
            totalBytes = inspected.sizeBytes,
            openStream = openStream,
            onProgress = onProgress
        )
        if (result.publicId != expectedPublicId) {
            throw CloudinaryStorageException(
                "Cloudinary returned unexpected portfolio path '${result.publicId}'. " +
                    "Enable 'Use filename or externally defined Public ID' on the portfolio unsigned upload preset."
            )
        }
        return result
    }

    suspend fun uploadVerificationDocument(
        uri: Uri,
        requestId: String,
        fileId: String,
        fileName: String,
        contentType: String,
        sizeBytes: Long,
        ownerUid: String? = null,
        onProgress: (Int) -> Unit = {}
    ): CloudinaryUploadResult {
        val resolver = resolveContentResolver()
        return uploadVerificationDocumentFromStream(
            openStream = { resolver.openInputStream(uri) },
            requestId = requestId,
            fileId = fileId,
            fileName = fileName,
            contentType = contentType,
            sizeBytes = sizeBytes,
            ownerUid = ownerUid,
            onProgress = onProgress
        )
    }

    internal suspend fun uploadVerificationDocumentFromStream(
        openStream: () -> InputStream?,
        requestId: String,
        fileId: String,
        fileName: String,
        contentType: String,
        sizeBytes: Long,
        ownerUid: String? = null,
        onProgress: (Int) -> Unit = {}
    ): CloudinaryUploadResult {
        val uid = resolveAuthorizedUid(ownerUid)
        if (!SAFE_ID_REGEX.matches(requestId) ||
            !SAFE_FILE_ID_REGEX.matches(fileId) ||
            fileId.contains("..")
        ) {
            throw CloudinaryStorageException("Invalid verification upload identifiers.")
        }
        if (contentType !in SUPPORTED_VERIFICATION_DOCUMENT_TYPES ||
            sizeBytes !in 1L..MAX_VERIFICATION_DOCUMENT_SIZE_BYTES.toLong()
        ) {
            throw CloudinaryStorageException(
                "Choose a PDF, JPEG, PNG, or WebP document no larger than 10 MB."
            )
        }
        val verifiedSize = inspectVerificationStream(
            openStream = openStream,
            expectedContentType = contentType
        )
        val baseId = fileId.replace(EXTENSION_SUFFIX_REGEX, "")
        if (baseId.isBlank()) {
            throw CloudinaryStorageException("Invalid verification upload identifiers.")
        }
        val resourceType = if (contentType == "application/pdf") {
            CloudinaryResourceType.RAW
        } else {
            CloudinaryResourceType.IMAGE
        }
        val expectedPublicId = if (resourceType == CloudinaryResourceType.RAW) {
            "verificationDocuments/$uid/$requestId/$baseId.pdf"
        } else {
            "verificationDocuments/$uid/$requestId/$baseId"
        }
        val result = executeUnsignedUpload(
            purpose = CloudinaryUploadPurpose.VERIFICATION_DOCUMENT,
            resourceType = resourceType,
            publicId = expectedPublicId,
            fileName = fileName,
            contentType = contentType,
            totalBytes = verifiedSize,
            openStream = openStream,
            onProgress = onProgress
        )
        val expectedPrefix = "verificationDocuments/$uid/$requestId/"
        if (!result.publicId.startsWith(expectedPrefix) ||
            !SAFE_FILE_ID_REGEX.matches(result.publicId.removePrefix(expectedPrefix))
        ) {
            throw CloudinaryStorageException(
                "Cloudinary returned unexpected verification path '${result.publicId}'. " +
                    "Enable 'Use filename or externally defined Public ID' on the verification unsigned upload preset."
            )
        }
        return result
    }

    suspend fun deleteByToken(deleteToken: String) = withContext(Dispatchers.IO) {
        if (deleteToken.isBlank()) {
            throw CloudinaryStorageException("Missing Cloudinary delete token.")
        }
        val cloudName = requireConfiguredCloudName()
        val endpointUrl = "${apiBaseUrlProvider(cloudName).trimEnd('/')}/delete_by_token"
        val connection = (URL(endpointUrl).openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = CONNECT_TIMEOUT_MILLIS
            readTimeout = READ_TIMEOUT_MILLIS
            doInput = true
            doOutput = true
            setRequestProperty("Content-Type", "application/x-www-form-urlencoded; charset=UTF-8")
            setRequestProperty("Accept", "application/json")
        }
        try {
            val payload = "token=${URLEncoder.encode(deleteToken, Charsets.UTF_8.name())}"
            connection.outputStream.use { output ->
                output.write(payload.toByteArray(Charsets.UTF_8))
            }
            val code = connection.responseCode
            val responseText = readResponseBody(connection, code in 200..299)
            if (code !in 200..299) {
                val cloudinaryMessage = extractCloudinaryError(responseText)
                throw CloudinaryStorageException(
                    cloudinaryMessage ?: "Cloudinary asset cleanup failed (HTTP $code)."
                )
            }
        } catch (error: CloudinaryStorageException) {
            throw error
        } catch (error: IOException) {
            throw CloudinaryStorageException(
                "Network error while cleaning up an uploaded Cloudinary file.",
                error
            )
        } finally {
            connection.disconnect()
        }
    }

    private suspend fun executeUnsignedUpload(
        purpose: CloudinaryUploadPurpose,
        resourceType: CloudinaryResourceType,
        publicId: String,
        fileName: String,
        contentType: String,
        totalBytes: Long,
        openStream: () -> InputStream?,
        onProgress: (Int) -> Unit
    ): CloudinaryUploadResult = withContext(Dispatchers.IO) {
        val config = configProvider()
        val cloudName = requireConfiguredCloudName(config)
        val uploadPreset = requireConfiguredUploadPreset(purpose, config)
        val uploadUrl = "${apiBaseUrlProvider(cloudName).trimEnd('/')}/${resourceType.apiValue}/upload"
        val boundary = "MuyaNetBoundary-${UUID.randomUUID()}"
        val lineEnd = "\r\n"
        val twoHyphens = "--"

        val connection = (URL(uploadUrl).openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = CONNECT_TIMEOUT_MILLIS
            readTimeout = UPLOAD_READ_TIMEOUT_MILLIS
            doInput = true
            doOutput = true
            useCaches = false
            setChunkedStreamingMode(32 * 1024)
            setRequestProperty("Connection", "Keep-Alive")
            setRequestProperty("Content-Type", "multipart/form-data; boundary=$boundary")
            setRequestProperty("Accept", "application/json")
        }

        try {
            val inputStream = openStream()
                ?: throw CloudinaryStorageException("The selected file could not be opened.")

            DataOutputStream(connection.outputStream).use { out ->
                fun writeFormField(name: String, value: String) {
                    out.writeBytes("$twoHyphens$boundary$lineEnd")
                    out.writeBytes("Content-Disposition: form-data; name=\"$name\"$lineEnd$lineEnd")
                    out.write(value.toByteArray(Charsets.UTF_8))
                    out.writeBytes(lineEnd)
                }

                writeFormField("upload_preset", uploadPreset)
                writeFormField("public_id", publicId)

                val safeFileName = sanitizeFileName(fileName)
                out.writeBytes("$twoHyphens$boundary$lineEnd")
                out.writeBytes(
                    "Content-Disposition: form-data; name=\"file\"; filename=\"$safeFileName\"$lineEnd"
                )
                out.writeBytes("Content-Type: $contentType$lineEnd$lineEnd")

                BufferedInputStream(inputStream).use { fileInput ->
                    val buffer = ByteArray(8 * 1024)
                    var uploadedBytes = 0L
                    var lastReportedPercent = -1
                    while (true) {
                        coroutineContext.ensureActive()
                        val read = fileInput.read(buffer)
                        if (read < 0) break
                        if (read == 0) continue
                        out.write(buffer, 0, read)
                        uploadedBytes += read
                        if (totalBytes > 0L) {
                            val percent = ((uploadedBytes * 100) / totalBytes)
                                .toInt()
                                .coerceIn(0, 100)
                            if (percent != lastReportedPercent) {
                                lastReportedPercent = percent
                                onProgress(percent)
                            }
                        }
                    }
                }

                out.writeBytes(lineEnd)
                out.writeBytes("$twoHyphens$boundary$twoHyphens$lineEnd")
                out.flush()
            }

            val code = connection.responseCode
            val responseText = readResponseBody(connection, code in 200..299)
            if (code !in 200..299) {
                val cloudinaryMessage = extractCloudinaryError(responseText)
                throw CloudinaryStorageException(
                    cloudinaryMessage ?: "Cloudinary upload failed (HTTP $code). Please try again."
                )
            }

            val json = JSONObject(responseText)
            val secureUrl = json.optString("secure_url")
            val returnedPublicId = json.optString("public_id")
            val uploadedBytes = json.optLong("bytes", totalBytes)
            val deleteToken = json.optString("delete_token").takeIf(String::isNotBlank)
            if (!secureUrl.startsWith("https://") || returnedPublicId.isBlank()) {
                throw CloudinaryStorageException("Cloudinary returned an incomplete upload response.")
            }

            onProgress(100)
            CloudinaryUploadResult(
                publicId = returnedPublicId,
                secureUrl = secureUrl,
                resourceType = resourceType,
                deliveryType = CloudinaryDeliveryType.UPLOAD,
                sizeBytes = uploadedBytes,
                deleteToken = deleteToken
            )
        } catch (error: CloudinaryStorageException) {
            throw error
        } catch (error: IOException) {
            throw CloudinaryStorageException(
                "Network error while uploading to Cloudinary. Check your connection and try again.",
                error
            )
        } finally {
            connection.disconnect()
        }
    }

    private suspend fun inspectImageStream(
        declaredContentType: String?,
        openStream: () -> InputStream?,
        expectedContentType: String?
    ): InspectedAsset = withContext(Dispatchers.IO) {
        val header = ByteArray(12)
        var headerBytes = 0
        var sizeBytes = 0L
        val input = openStream()
            ?: throw CloudinaryStorageException("The selected image could not be opened.")
        input.use { stream ->
            val buffer = ByteArray(8 * 1024)
            while (true) {
                val read = stream.read(buffer)
                if (read < 0) break
                if (read == 0) continue
                sizeBytes += read
                if (sizeBytes > MAX_PORTFOLIO_IMAGE_SIZE_BYTES) {
                    throw CloudinaryStorageException("Images must be 5 MB or smaller.")
                }
                val copyLen = minOf(read, header.size - headerBytes)
                if (copyLen > 0) {
                    System.arraycopy(buffer, 0, header, headerBytes, copyLen)
                    headerBytes += copyLen
                }
            }
        }
        if (sizeBytes == 0L) {
            throw CloudinaryStorageException("The selected image is empty.")
        }
        val detectedType = detectPortfolioImageContentType(header)
            ?: throw CloudinaryStorageException("Choose a JPEG, PNG, or WebP image.")
        val normalizedDeclared = if (declaredContentType == "image/jpg") {
            "image/jpeg"
        } else {
            declaredContentType?.lowercase()
        }
        if (normalizedDeclared != null &&
            normalizedDeclared != "application/octet-stream" &&
            normalizedDeclared != detectedType
        ) {
            throw CloudinaryStorageException("The selected file type does not match its image data.")
        }
        if (expectedContentType != null && detectedType != expectedContentType) {
            throw CloudinaryStorageException("The selected file type does not match its image data.")
        }
        InspectedAsset(detectedType, sizeBytes)
    }

    private suspend fun inspectVerificationStream(
        openStream: () -> InputStream?,
        expectedContentType: String
    ): Long = withContext(Dispatchers.IO) {
        val header = ByteArray(12)
        var headerBytes = 0
        var sizeBytes = 0L
        val input = openStream()
            ?: throw CloudinaryStorageException("The selected document could not be opened.")
        input.use { stream ->
            val buffer = ByteArray(8 * 1024)
            while (true) {
                val read = stream.read(buffer)
                if (read < 0) break
                if (read == 0) continue
                sizeBytes += read
                if (sizeBytes > MAX_VERIFICATION_DOCUMENT_SIZE_BYTES) {
                    throw CloudinaryStorageException("Each document must be no larger than 10 MB.")
                }
                val copyLen = minOf(read, header.size - headerBytes)
                if (copyLen > 0) {
                    System.arraycopy(buffer, 0, header, headerBytes, copyLen)
                    headerBytes += copyLen
                }
            }
        }
        val detected = detectVerificationDocumentContentType(header)
        if (sizeBytes <= 0L || detected != expectedContentType) {
            throw CloudinaryStorageException(
                "The selected verification document does not match its expected file format."
            )
        }
        sizeBytes
    }

    private fun resolveAuthorizedUid(ownerUid: String?): String {
        val uid = resolveUid()?.takeIf(String::isNotBlank)
            ?: throw CloudinaryStorageException("Sign in to upload or manage files.")
        if (ownerUid != null && ownerUid != uid) {
            throw CloudinaryStorageException("You are not authorized to upload files for another user.")
        }
        if (!SAFE_ID_REGEX.matches(uid)) {
            throw CloudinaryStorageException("Invalid user identifier.")
        }
        return uid
    }

    private fun requireConfiguredCloudName(config: CloudinaryUploadConfig = configProvider()): String {
        val cloudName = config.cloudName.trim()
        if (cloudName.isBlank()) {
            throw CloudinaryStorageException(
                "Cloudinary cloud name is not configured. Set CLOUDINARY_CLOUD_NAME in local.properties."
            )
        }
        return cloudName
    }

    private fun requireConfiguredUploadPreset(
        purpose: CloudinaryUploadPurpose,
        config: CloudinaryUploadConfig
    ): String {
        val (preset, propertyName, label) = when (purpose) {
            CloudinaryUploadPurpose.PROFILE_PHOTO -> Triple(
                config.profileUploadPreset.trim(),
                "CLOUDINARY_PROFILE_UPLOAD_PRESET",
                "profile photos"
            )
            CloudinaryUploadPurpose.PORTFOLIO_IMAGE -> Triple(
                config.portfolioUploadPreset.trim(),
                "CLOUDINARY_PORTFOLIO_UPLOAD_PRESET",
                "portfolio images"
            )
            CloudinaryUploadPurpose.VERIFICATION_DOCUMENT -> Triple(
                config.verificationUploadPreset.trim(),
                "CLOUDINARY_VERIFICATION_UPLOAD_PRESET",
                "verification documents"
            )
        }
        if (preset.isBlank()) {
            throw CloudinaryStorageException(
                "Cloudinary upload preset for $label is not configured. Set $propertyName in local.properties."
            )
        }
        return preset
    }

    private fun readResponseBody(connection: HttpURLConnection, isSuccess: Boolean): String {
        val stream = if (isSuccess) connection.inputStream else connection.errorStream
        return stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
    }

    private fun extractCloudinaryError(responseText: String): String? = runCatching {
        JSONObject(responseText).optJSONObject("error")?.optString("message")
    }.getOrNull()?.takeIf(String::isNotBlank)

    private fun extensionForMime(contentType: String): String = when (contentType) {
        "application/pdf" -> "pdf"
        "image/jpeg" -> "jpg"
        "image/png" -> "png"
        "image/webp" -> "webp"
        else -> "bin"
    }

    private fun sanitizeFileName(name: String): String =
        name.replace(Regex("""[^A-Za-z0-9._-]"""), "_").take(120).ifBlank { "upload" }

    private companion object {
        const val CONNECT_TIMEOUT_MILLIS = 15_000
        const val READ_TIMEOUT_MILLIS = 20_000
        const val UPLOAD_READ_TIMEOUT_MILLIS = 60_000
        val SAFE_ID_REGEX = Regex("""^[A-Za-z0-9_-]{1,128}$""")
        val SAFE_FILE_ID_REGEX = Regex("""^[A-Za-z0-9._-]{1,128}$""")
        val EXTENSION_SUFFIX_REGEX = Regex("""\.(pdf|jpe?g|png|webp)$""", RegexOption.IGNORE_CASE)
    }
}
