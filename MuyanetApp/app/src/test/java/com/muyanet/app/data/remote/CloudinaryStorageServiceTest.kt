package com.muyanet.app.data.remote

import com.muyanet.app.data.model.MAX_PORTFOLIO_IMAGE_SIZE_BYTES
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import java.io.BufferedInputStream
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.net.InetAddress
import java.net.ServerSocket
import java.net.SocketException
import java.nio.charset.StandardCharsets
import kotlin.concurrent.thread

class CloudinaryStorageServiceTest {
    private val sampleJpegBytes = byteArrayOf(
        0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte(), 0xE0.toByte(),
        0x00, 0x10, 'J'.code.toByte(), 'F'.code.toByte(), 'I'.code.toByte(), 'F'.code.toByte()
    )

    private val samplePngBytes = byteArrayOf(
        0x89.toByte(), 'P'.code.toByte(), 'N'.code.toByte(), 'G'.code.toByte(),
        0x0D, 0x0A, 0x1A, 0x0A, 0x00, 0x00, 0x00, 0x0D
    )

    private val samplePdfBytes =
        "%PDF-1.4\n1 0 obj\n<<>>\nendobj\n".toByteArray(StandardCharsets.UTF_8)

    private fun testConfig() = CloudinaryUploadConfig(
        cloudName = "muyanet-test-cloud",
        profileUploadPreset = "muyanet_profile_unsigned",
        portfolioUploadPreset = "muyanet_portfolio_unsigned",
        verificationUploadPreset = "muyanet_verification_unsigned"
    )

    private data class RecordedRequest(
        val method: String,
        val path: String,
        val body: String
    )

    private fun withMockCloudinaryServer(
        handler: (RecordedRequest) -> Pair<Int, String>,
        block: suspend (baseUrlProvider: (String) -> String, requests: MutableList<RecordedRequest>) -> Unit
    ) = runBlocking {
        val requests = mutableListOf<RecordedRequest>()
        val server = ServerSocket(0, 16, InetAddress.getByName("127.0.0.1"))
        val acceptThread = thread(isDaemon = true) {
            while (!server.isClosed) {
                val socket = try {
                    server.accept()
                } catch (_: SocketException) {
                    break
                }
                socket.use { client ->
                    val input = BufferedInputStream(client.getInputStream())
                    val requestLine = readAsciiLine(input) ?: return@use
                    val parts = requestLine.split(" ")
                    val method = parts.getOrElse(0) { "" }
                    val path = parts.getOrElse(1) { "" }

                    val headers = mutableMapOf<String, String>()
                    while (true) {
                        val line = readAsciiLine(input) ?: break
                        if (line.isEmpty()) break
                        val colon = line.indexOf(':')
                        if (colon > 0) {
                            headers[line.substring(0, colon).trim().lowercase()] =
                                line.substring(colon + 1).trim()
                        }
                    }

                    val bodyBytes = readHttpBody(input, headers)
                    val recorded = RecordedRequest(
                        method = method,
                        path = path,
                        body = String(bodyBytes, StandardCharsets.UTF_8)
                    )
                    requests += recorded

                    val (status, responseBody) = handler(recorded)
                    val responseBytes = responseBody.toByteArray(StandardCharsets.UTF_8)
                    val statusText = if (status in 200..299) "OK" else "Bad Request"
                    val out = client.getOutputStream()
                    out.write(
                        ("HTTP/1.1 $status $statusText\r\n" +
                            "Content-Type: application/json\r\n" +
                            "Content-Length: ${responseBytes.size}\r\n" +
                            "Connection: close\r\n\r\n").toByteArray(StandardCharsets.US_ASCII)
                    )
                    out.write(responseBytes)
                    out.flush()
                }
            }
        }

        try {
            val port = server.localPort
            block({ cloudName -> "http://127.0.0.1:$port/v1_1/$cloudName" }, requests)
        } finally {
            server.close()
            acceptThread.join(1_000)
        }
    }

    private fun readAsciiLine(input: BufferedInputStream): String? {
        val bytes = ByteArrayOutputStream()
        var prev = -1
        while (true) {
            val b = input.read()
            if (b == -1) return if (bytes.size() == 0) null else bytes.toString(StandardCharsets.US_ASCII.name())
            if (b == '\n'.code) {
                val raw = bytes.toByteArray()
                val len = if (prev == '\r'.code && raw.isNotEmpty()) raw.size - 1 else raw.size
                return String(raw, 0, len, StandardCharsets.US_ASCII)
            }
            bytes.write(b)
            prev = b
        }
    }

    private fun readHttpBody(input: BufferedInputStream, headers: Map<String, String>): ByteArray {
        val transferEncoding = headers["transfer-encoding"]?.lowercase().orEmpty()
        if (transferEncoding.contains("chunked")) {
            val out = ByteArrayOutputStream()
            while (true) {
                val sizeLine = readAsciiLine(input) ?: break
                val chunkSize = sizeLine.substringBefore(';').trim().toIntOrNull(16) ?: break
                if (chunkSize == 0) {
                    readAsciiLine(input)
                    break
                }
                val chunk = ByteArray(chunkSize)
                var offset = 0
                while (offset < chunkSize) {
                    val read = input.read(chunk, offset, chunkSize - offset)
                    if (read < 0) break
                    offset += read
                }
                out.write(chunk, 0, offset)
                readAsciiLine(input)
            }
            return out.toByteArray()
        }

        val contentLength = headers["content-length"]?.toIntOrNull() ?: 0
        if (contentLength <= 0) return ByteArray(0)
        val body = ByteArray(contentLength)
        var offset = 0
        while (offset < contentLength) {
            val read = input.read(body, offset, contentLength - offset)
            if (read < 0) break
            offset += read
        }
        return body.copyOf(offset)
    }

    @Test
    fun profilePhotoUploadAndReplacementUseUnsignedPresetAndUniquePublicIds() {
        withMockCloudinaryServer(handler = { request ->
            val publicId = extractMultipartField(request.body, "public_id")
            200 to JSONObject()
                .put("public_id", publicId)
                .put(
                    "secure_url",
                    "https://res.cloudinary.com/muyanet-test-cloud/image/upload/v1/$publicId.jpg"
                )
                .put("bytes", sampleJpegBytes.size)
                .put("delete_token", "del-profile-1")
                .toString()
        }) { baseUrlProvider, requests ->
            val service = CloudinaryStorageService(
                configProvider = ::testConfig,
                apiBaseUrlProvider = baseUrlProvider,
                uidProvider = { "tech-uid-1" }
            )
            val progressEvents = mutableListOf<Int>()
            val first = service.uploadProfilePhotoFromStream(
                declaredContentType = "image/jpeg",
                openStream = { ByteArrayInputStream(sampleJpegBytes) },
                ownerUid = "tech-uid-1",
                onProgress = { progressEvents += it }
            )
            val second = service.uploadProfilePhotoFromStream(
                declaredContentType = "image/jpeg",
                openStream = { ByteArrayInputStream(sampleJpegBytes) },
                ownerUid = "tech-uid-1"
            )

            assertEquals(2, requests.size)
            assertEquals("/v1_1/muyanet-test-cloud/image/upload", requests[0].path)
            assertEquals(
                "muyanet_profile_unsigned",
                extractMultipartField(requests[0].body, "upload_preset")
            )
            assertTrue(first.publicId.startsWith("profilePhotos/tech-uid-1/profile-"))
            assertTrue(second.publicId.startsWith("profilePhotos/tech-uid-1/profile-"))
            assertNotEquals(first.publicId, second.publicId)
            assertEquals("del-profile-1", first.deleteToken)
            assertEquals(100, progressEvents.last())
        }
    }

    @Test
    fun portfolioImageUploadSendsExpectedPresetPathAndSupportsDeleteByToken() {
        withMockCloudinaryServer(handler = { request ->
            if (request.path.endsWith("/delete_by_token")) {
                200 to JSONObject().put("result", "ok").toString()
            } else {
                val publicId = extractMultipartField(request.body, "public_id")
                200 to JSONObject()
                    .put("public_id", publicId)
                    .put(
                        "secure_url",
                        "https://res.cloudinary.com/muyanet-test-cloud/image/upload/v1/$publicId.png"
                    )
                    .put("bytes", samplePngBytes.size)
                    .put("delete_token", "del-portfolio-123")
                    .toString()
            }
        }) { baseUrlProvider, requests ->
            val service = CloudinaryStorageService(
                configProvider = ::testConfig,
                apiBaseUrlProvider = baseUrlProvider,
                uidProvider = { "tech-uid-2" }
            )

            val uploaded = service.uploadPortfolioImageFromStream(
                openStream = { ByteArrayInputStream(samplePngBytes) },
                imageId = "img-abc",
                contentType = "image/png",
                sizeBytes = samplePngBytes.size.toLong(),
                ownerUid = "tech-uid-2"
            )

            assertEquals("technicianPortfolios/tech-uid-2/img-abc", uploaded.publicId)
            assertEquals(CloudinaryResourceType.IMAGE, uploaded.resourceType)
            assertEquals(
                "muyanet_portfolio_unsigned",
                extractMultipartField(requests[0].body, "upload_preset")
            )

            service.deleteByToken(uploaded.deleteToken!!)
            assertEquals("/v1_1/muyanet-test-cloud/delete_by_token", requests[1].path)
            assertEquals("token=del-portfolio-123", requests[1].body)
        }
    }

    @Test
    fun verificationDocumentUploadsSupportPdfRawAndImageUnsignedPresets() {
        withMockCloudinaryServer(handler = { request ->
            val publicId = extractMultipartField(request.body, "public_id")
            val resource = if (request.path.contains("/raw/")) "raw" else "image"
            200 to JSONObject()
                .put("public_id", publicId)
                .put(
                    "secure_url",
                    "https://res.cloudinary.com/muyanet-test-cloud/$resource/upload/v1/$publicId"
                )
                .put("bytes", if (resource == "raw") samplePdfBytes.size else sampleJpegBytes.size)
                .put("delete_token", "del-verify-1")
                .toString()
        }) { baseUrlProvider, requests ->
            val service = CloudinaryStorageService(
                configProvider = ::testConfig,
                apiBaseUrlProvider = baseUrlProvider,
                uidProvider = { "tech-uid-3" }
            )

            val pdfResult = service.uploadVerificationDocumentFromStream(
                openStream = { ByteArrayInputStream(samplePdfBytes) },
                requestId = "req-1",
                fileId = "license.pdf",
                fileName = "license.pdf",
                contentType = "application/pdf",
                sizeBytes = samplePdfBytes.size.toLong(),
                ownerUid = "tech-uid-3"
            )
            val imageResult = service.uploadVerificationDocumentFromStream(
                openStream = { ByteArrayInputStream(sampleJpegBytes) },
                requestId = "req-1",
                fileId = "id-card.jpg",
                fileName = "id-card.jpg",
                contentType = "image/jpeg",
                sizeBytes = sampleJpegBytes.size.toLong(),
                ownerUid = "tech-uid-3"
            )

            assertEquals("/v1_1/muyanet-test-cloud/raw/upload", requests[0].path)
            assertEquals("verificationDocuments/tech-uid-3/req-1/license.pdf", pdfResult.publicId)
            assertEquals(CloudinaryResourceType.RAW, pdfResult.resourceType)
            assertEquals("/v1_1/muyanet-test-cloud/image/upload", requests[1].path)
            assertEquals("verificationDocuments/tech-uid-3/req-1/id-card", imageResult.publicId)
            assertEquals(CloudinaryResourceType.IMAGE, imageResult.resourceType)
            assertEquals(
                "muyanet_verification_unsigned",
                extractMultipartField(requests[0].body, "upload_preset")
            )
        }
    }

    @Test
    fun rejectsMissingConfigOversizedFilesAndMismatchedMagicBytes() = runBlocking {
        val unconfiguredService = CloudinaryStorageService(
            configProvider = { CloudinaryUploadConfig(cloudName = "", profileUploadPreset = "") },
            uidProvider = { "tech-uid-4" }
        )
        try {
            unconfiguredService.uploadProfilePhotoFromStream(
                declaredContentType = "image/jpeg",
                openStream = { ByteArrayInputStream(sampleJpegBytes) }
            )
            fail("Expected missing cloud name error")
        } catch (expected: CloudinaryStorageException) {
            assertTrue(expected.message!!.contains("CLOUDINARY_CLOUD_NAME"))
        }

        val configuredService = CloudinaryStorageService(
            configProvider = ::testConfig,
            uidProvider = { "tech-uid-4" }
        )
        try {
            configuredService.uploadPortfolioImageFromStream(
                openStream = { ByteArrayInputStream(sampleJpegBytes) },
                imageId = "img-1",
                contentType = "image/png",
                sizeBytes = sampleJpegBytes.size.toLong()
            )
            fail("Expected mismatched magic-byte error")
        } catch (expected: CloudinaryStorageException) {
            assertTrue(expected.message!!.contains("does not match"))
        }

        try {
            configuredService.uploadPortfolioImageFromStream(
                openStream = { ByteArrayInputStream(samplePngBytes) },
                imageId = "img-2",
                contentType = "image/png",
                sizeBytes = MAX_PORTFOLIO_IMAGE_SIZE_BYTES + 1L
            )
            fail("Expected size limit error")
        } catch (expected: CloudinaryStorageException) {
            assertTrue(expected.message!!.contains("5 MB"))
        }
    }

    private fun extractMultipartField(body: String, fieldName: String): String {
        val marker = "name=\"$fieldName\"\r\n\r\n"
        val start = body.indexOf(marker)
        if (start < 0) return ""
        val valueStart = start + marker.length
        val end = body.indexOf("\r\n", valueStart)
        return if (end < 0) body.substring(valueStart) else body.substring(valueStart, end)
    }
}
