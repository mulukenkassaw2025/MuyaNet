package com.muyanet.app.ui.components

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import com.muyanet.app.data.model.MAX_PORTFOLIO_IMAGE_SIZE_BYTES
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.net.URL

@Composable
fun PortfolioImagePreview(
    downloadUrl: String,
    contentDescription: String,
    modifier: Modifier = Modifier
) {
    val preview = produceState<Pair<Bitmap?, Boolean>>(
        initialValue = null to false,
        key1 = downloadUrl
    ) {
        value = withContext(Dispatchers.IO) {
            try {
                val connection = URL(downloadUrl).openConnection().apply {
                    connectTimeout = IMAGE_REQUEST_TIMEOUT_MILLIS
                    readTimeout = IMAGE_REQUEST_TIMEOUT_MILLIS
                }
                val bytes = connection.getInputStream().use(::readBoundedImage)
                    ?: return@withContext null to true
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
                if (bounds.outWidth <= 0 || bounds.outHeight <= 0) {
                    return@withContext null to true
                }
                var sampleSize = 1
                while (sampleSize < MAX_SAMPLE_SIZE &&
                    (bounds.outWidth / sampleSize > MAX_PREVIEW_DIMENSION ||
                            bounds.outHeight / sampleSize > MAX_PREVIEW_DIMENSION)
                ) {
                    sampleSize *= 2
                }
                val bitmap = BitmapFactory.decodeByteArray(
                    bytes,
                    0,
                    bytes.size,
                    BitmapFactory.Options().apply { inSampleSize = sampleSize }
                )
                bitmap to (bitmap == null)
            } catch (error: CancellationException) {
                throw error
            } catch (_: IOException) {
                null to true
            } catch (_: SecurityException) {
                null to true
            }
        }
    }

    val (bitmap, failed) = preview.value
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant),
        contentAlignment = Alignment.Center
    ) {
        when {
            bitmap != null -> Image(
                bitmap = bitmap.asImageBitmap(),
                contentDescription = contentDescription,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop
            )
            failed -> Text(
                "Image unavailable",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            else -> CircularProgressIndicator(modifier = Modifier.size(24.dp))
        }
    }
}

private fun readBoundedImage(input: java.io.InputStream): ByteArray? {
    val output = ByteArrayOutputStream()
    val buffer = ByteArray(8 * 1024)
    var totalBytes = 0
    while (true) {
        val bytesRead = input.read(buffer)
        if (bytesRead < 0) break
        totalBytes += bytesRead
        if (totalBytes > MAX_PORTFOLIO_IMAGE_SIZE_BYTES) return null
        output.write(buffer, 0, bytesRead)
    }
    return output.toByteArray()
}

private const val MAX_PREVIEW_DIMENSION = 512
private const val MAX_SAMPLE_SIZE = 1 shl 30
private const val IMAGE_REQUEST_TIMEOUT_MILLIS = 15_000
