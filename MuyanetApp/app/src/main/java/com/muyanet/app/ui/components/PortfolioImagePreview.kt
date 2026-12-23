package com.muyanet.app.ui.components

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.LruCache
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BrokenImage
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.muyanet.app.data.model.MAX_PORTFOLIO_IMAGE_SIZE_BYTES
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

private object PortfolioBitmapCache {
    private val cache = object : LruCache<String, Bitmap>(16 * 1024 * 1024) {
        override fun sizeOf(key: String, value: Bitmap): Int = value.byteCount
    }

    fun get(key: String): Bitmap? = cache.get(key)
    fun put(key: String, bitmap: Bitmap) {
        if (bitmap.byteCount <= cache.maxSize() / 4) {
            cache.put(key, bitmap)
        }
    }
}

@Composable
fun PortfolioImagePreview(
    downloadUrl: String,
    contentDescription: String,
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(14.dp),
    contentScale: ContentScale = ContentScale.Crop,
    maxDimension: Int = MAX_PREVIEW_DIMENSION,
    onClick: (() -> Unit)? = null
) {
    val cacheKey = "$downloadUrl@$maxDimension"
    val preview = produceState<Pair<Bitmap?, Boolean>>(
        initialValue = PortfolioBitmapCache.get(cacheKey) to false,
        key1 = cacheKey
    ) {
        PortfolioBitmapCache.get(cacheKey)?.let { cached ->
            value = cached to false
            return@produceState
        }
        value = null to false
        value = withContext(Dispatchers.IO) {
            var connection: HttpURLConnection? = null
            try {
                connection = (URL(downloadUrl).openConnection() as HttpURLConnection).apply {
                    connectTimeout = IMAGE_REQUEST_TIMEOUT_MILLIS
                    readTimeout = IMAGE_REQUEST_TIMEOUT_MILLIS
                }
                if (connection.responseCode !in 200..299) {
                    return@withContext null to true
                }
                val bytes = connection.inputStream.use(::readBoundedImage)
                    ?: return@withContext null to true
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
                if (bounds.outWidth <= 0 || bounds.outHeight <= 0) {
                    return@withContext null to true
                }
                var sampleSize = 1
                while (sampleSize < MAX_SAMPLE_SIZE &&
                    (bounds.outWidth / sampleSize > maxDimension ||
                        bounds.outHeight / sampleSize > maxDimension)
                ) {
                    sampleSize *= 2
                }
                val bitmap = BitmapFactory.decodeByteArray(
                    bytes,
                    0,
                    bytes.size,
                    BitmapFactory.Options().apply { inSampleSize = sampleSize }
                )
                if (bitmap != null) {
                    PortfolioBitmapCache.put(cacheKey, bitmap)
                }
                bitmap to (bitmap == null)
            } catch (error: CancellationException) {
                throw error
            } catch (_: IOException) {
                null to true
            } catch (_: SecurityException) {
                null to true
            } catch (_: IllegalArgumentException) {
                null to true
            } finally {
                connection?.disconnect()
            }
        }
    }

    val (bitmap, failed) = preview.value
    val imageBitmap = remember(bitmap) { bitmap?.asImageBitmap() }
    Box(
        modifier = modifier
            .clip(shape)
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .then(
                if (onClick != null && imageBitmap != null) {
                    Modifier.clickable(onClick = onClick)
                } else {
                    Modifier
                }
            ),
        contentAlignment = Alignment.Center
    ) {
        when {
            imageBitmap != null -> Image(
                bitmap = imageBitmap,
                contentDescription = contentDescription,
                modifier = Modifier.fillMaxSize(),
                contentScale = contentScale
            )
            failed -> Column(
                modifier = Modifier.padding(12.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.BrokenImage,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(22.dp)
                )
                Text(
                    text = "Unavailable",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
            }
            else -> CircularProgressIndicator(
                modifier = Modifier.size(24.dp),
                strokeWidth = 2.5.dp
            )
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
