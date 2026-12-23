package com.zooid.app.ui.components

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.LruCache
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import com.zooid.app.data.api.ZooIdApiClient
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URL

private const val MAX_CACHED_REMOTE_IMAGES = 24
private const val REMOTE_IMAGE_CONNECT_TIMEOUT_MS = 5000
private const val REMOTE_IMAGE_READ_TIMEOUT_MS = 8000

private object RemoteImageMemoryCache {
    private val bitmapCache = object : LruCache<String, Bitmap>(MAX_CACHED_REMOTE_IMAGES) {}

    fun Get(urlKey: String): Bitmap? = bitmapCache.get(urlKey)

    fun Put(urlKey: String, bitmap: Bitmap) {
        bitmapCache.put(urlKey, bitmap)
    }
}

private fun ComputeSampleSize(
    rawWidth: Int,
    rawHeight: Int,
    maxDimensionPx: Int
): Int {
    var sampleSize = 1
    if (rawWidth > maxDimensionPx || rawHeight > maxDimensionPx) {
        val halfWidth = rawWidth / 2
        val halfHeight = rawHeight / 2
        while (
            (halfWidth / sampleSize) >= maxDimensionPx ||
            (halfHeight / sampleSize) >= maxDimensionPx
        ) {
            sampleSize *= 2
        }
    }
    return sampleSize.coerceAtLeast(1)
}

/**
 * Ek üçüncü taraf kütüphane gerektirmeden sunucu bildirim görsellerini
 * bellek dostu (inSampleSize + LRU) şekilde indirip önbellekler.
 */
@Composable
fun RememberRemoteImageBitmap(
    imageUrl: String?,
    maxDimensionPx: Int = 960
): ImageBitmap? {
    val resolvedUrl = remember(imageUrl) {
        if (imageUrl.isNullOrBlank()) null
        else ZooIdApiClient.GetInstance().ResolveMediaUrl(imageUrl)
    }
    var loadedBitmap by remember(resolvedUrl) {
        mutableStateOf(resolvedUrl?.let(RemoteImageMemoryCache::Get)?.asImageBitmap())
    }

    LaunchedEffect(resolvedUrl, maxDimensionPx) {
        if (resolvedUrl == null || loadedBitmap != null) return@LaunchedEffect
        val fetchedBitmap = withContext(Dispatchers.IO) {
            runCatching {
                val connection = (URL(resolvedUrl).openConnection() as HttpURLConnection).apply {
                    connectTimeout = REMOTE_IMAGE_CONNECT_TIMEOUT_MS
                    readTimeout = REMOTE_IMAGE_READ_TIMEOUT_MS
                    requestMethod = "GET"
                }
                try {
                    if (connection.responseCode !in 200..299) return@runCatching null
                    val rawBytes = connection.inputStream.use { stream -> stream.readBytes() }
                    val boundsOptions = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                    BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size, boundsOptions)
                    val decodeOptions = BitmapFactory.Options().apply {
                        inSampleSize = ComputeSampleSize(
                            boundsOptions.outWidth,
                            boundsOptions.outHeight,
                            maxDimensionPx
                        )
                    }
                    BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size, decodeOptions)
                } finally {
                    connection.disconnect()
                }
            }.getOrNull()
        }
        if (fetchedBitmap != null) {
            RemoteImageMemoryCache.Put(resolvedUrl, fetchedBitmap)
            loadedBitmap = fetchedBitmap.asImageBitmap()
        }
    }

    return loadedBitmap
}
