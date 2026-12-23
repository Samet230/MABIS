package com.zooid.app.data.image

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import androidx.compose.runtime.Composable
import androidx.compose.runtime.produceState
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import kotlin.math.roundToInt

/**
 * Yükleme sıkıştırması sonucunu tutar; geçici dosya oluşturulduysa çağıran işlem sonrasında silebilir.
 */
data class CompressedUploadFile(
    val file: File,
    val isTemporaryCopy: Boolean,
)

/**
 * Android görsel örnekleme, EXIF yön düzeltmesi ve asenkron UI yükleme yardımcıları.
 */
object ImageProcessingHelpers {
    const val DEFAULT_UPLOAD_MAX_DIMENSION_PX: Int = 1024
    const val DEFAULT_UPLOAD_JPEG_QUALITY: Int = 85
    const val DEFAULT_UI_MAX_DIMENSION_PX: Int = 720
    const val SKIP_REENCODE_MAX_BYTES: Long = 512L * 1024L

    private const val MIN_SAMPLE_SIZE: Int = 1
    private const val SAMPLE_SCALE_STEP: Int = 2

    /**
     * Hedef azami kenar boyutuna göre BitmapFactory.Options.inSampleSize için 2'nin kuvveti ölçek faktörü hesaplar.
     */
    fun CalculateInSampleSize(
        rawWidth: Int,
        rawHeight: Int,
        maxDimensionPx: Int,
    ): Int {
        if (rawWidth <= 0 || rawHeight <= 0 || maxDimensionPx <= 0) {
            return MIN_SAMPLE_SIZE
        }

        var inSampleSize = MIN_SAMPLE_SIZE
        if (rawWidth > maxDimensionPx || rawHeight > maxDimensionPx) {
            val halfWidth = rawWidth / SAMPLE_SCALE_STEP
            val halfHeight = rawHeight / SAMPLE_SCALE_STEP
            while ((halfWidth / inSampleSize) >= maxDimensionPx || (halfHeight / inSampleSize) >= maxDimensionPx) {
                inSampleSize *= SAMPLE_SCALE_STEP
            }
        }
        return inSampleSize
    }

    /**
     * Yükleme öncesi kaynak görseli azami [maxDimensionPx] boyutuna küçültüp JPEG olarak yeniden sıkıştırır.
     * Hata veya sınanmış JVM ortamı durumunda özgün dosyayı bozmadan döndürür.
     */
    fun CompressImageForUpload(
        sourceFile: File,
        cacheDirectory: File? = null,
        maxDimensionPx: Int = DEFAULT_UPLOAD_MAX_DIMENSION_PX,
        jpegQuality: Int = DEFAULT_UPLOAD_JPEG_QUALITY,
    ): CompressedUploadFile {
        if (!sourceFile.exists() || !sourceFile.isFile) {
            return CompressedUploadFile(sourceFile, isTemporaryCopy = false)
        }

        return try {
            val boundsOptions = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(sourceFile.absolutePath, boundsOptions)
            val rawWidth = boundsOptions.outWidth
            val rawHeight = boundsOptions.outHeight
            if (rawWidth <= 0 || rawHeight <= 0) {
                return CompressedUploadFile(sourceFile, isTemporaryCopy = false)
            }

            val rotationDegrees = ReadExifRotationDegrees(sourceFile.absolutePath)
            val extensionLower = sourceFile.extension.lowercase()
            val isJpegFile = extensionLower == "jpg" || extensionLower == "jpeg"
            if (
                maxOf(rawWidth, rawHeight) <= maxDimensionPx &&
                rotationDegrees == 0f &&
                isJpegFile &&
                sourceFile.length() <= SKIP_REENCODE_MAX_BYTES
            ) {
                return CompressedUploadFile(sourceFile, isTemporaryCopy = false)
            }

            val finalBitmap = DecodeScaledAndOrientedBitmap(
                filePath = sourceFile.absolutePath,
                rawWidth = rawWidth,
                rawHeight = rawHeight,
                maxDimensionPx = maxDimensionPx,
                rotationDegrees = rotationDegrees,
            ) ?: return CompressedUploadFile(sourceFile, isTemporaryCopy = false)

            val outputDirectory = (cacheDirectory ?: sourceFile.parentFile)?.apply { mkdirs() }
            val tempFile = File.createTempFile("mabis_upload_", ".jpg", outputDirectory)
            try {
                FileOutputStream(tempFile).use { outputStream ->
                    finalBitmap.compress(Bitmap.CompressFormat.JPEG, jpegQuality, outputStream)
                }
            } finally {
                finalBitmap.recycle()
            }
            CompressedUploadFile(tempFile, isTemporaryCopy = true)
        } catch (_: Throwable) {
            CompressedUploadFile(sourceFile, isTemporaryCopy = false)
        }
    }

    /**
     * Bir dosya yolundan belleği yormayacak şekilde örneklenmiş ve EXIF yönü düzeltilmiş Bitmap yükler.
     */
    fun LoadSampledBitmap(
        filePath: String,
        maxDimensionPx: Int = DEFAULT_UI_MAX_DIMENSION_PX,
    ): Bitmap? {
        if (filePath.isBlank()) {
            return null
        }
        val targetFile = File(filePath)
        if (!targetFile.exists() || !targetFile.isFile) {
            return null
        }

        return try {
            val boundsOptions = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(filePath, boundsOptions)
            val rawWidth = boundsOptions.outWidth
            val rawHeight = boundsOptions.outHeight
            if (rawWidth <= 0 || rawHeight <= 0) {
                return null
            }
            val rotationDegrees = ReadExifRotationDegrees(filePath)
            DecodeScaledAndOrientedBitmap(
                filePath = filePath,
                rawWidth = rawWidth,
                rawHeight = rawHeight,
                maxDimensionPx = maxDimensionPx,
                rotationDegrees = rotationDegrees,
            )
        } catch (_: Throwable) {
            null
        }
    }

    /**
     * Bir içerik URI'sinden belleği yormadan örneklenmiş ve EXIF yönü düzeltilmiş Bitmap yükler.
     */
    fun LoadSampledBitmapFromUri(
        context: Context,
        sourceUri: Uri,
        maxDimensionPx: Int = DEFAULT_UI_MAX_DIMENSION_PX,
    ): Bitmap? {
        return try {
            val tempCopy = File.createTempFile("mabis_uri_decode_", ".jpg", context.cacheDir)
            try {
                val copied = context.contentResolver.openInputStream(sourceUri)?.use { inputStream ->
                    FileOutputStream(tempCopy).use { outputStream ->
                        inputStream.copyTo(outputStream)
                    }
                    true
                } ?: false
                if (!copied) {
                    return null
                }
                LoadSampledBitmap(tempCopy.absolutePath, maxDimensionPx)
            } finally {
                tempCopy.delete()
            }
        } catch (_: Throwable) {
            null
        }
    }

    /**
     * Galeriden seçilen veya kameradan alınan görseli örnekleyip hedef profile JPEG olarak kaydeder.
     */
    fun SaveCompressedUriToFile(
        context: Context,
        sourceUri: Uri,
        destinationFile: File,
        maxDimensionPx: Int = DEFAULT_UPLOAD_MAX_DIMENSION_PX,
        jpegQuality: Int = DEFAULT_UPLOAD_JPEG_QUALITY,
    ): Boolean {
        val loadedBitmap = LoadSampledBitmapFromUri(
            context = context,
            sourceUri = sourceUri,
            maxDimensionPx = maxDimensionPx,
        ) ?: return false
        return try {
            SaveScaledBitmapToFile(
                sourceBitmap = loadedBitmap,
                destinationFile = destinationFile,
                maxDimensionPx = maxDimensionPx,
                jpegQuality = jpegQuality,
            )
        } finally {
            loadedBitmap.recycle()
        }
    }

    /**
     * Bellek içi Bitmap'i [maxDimensionPx] sınırında küçülterek hedef JPEG dosyasına yazar.
     */
    fun SaveScaledBitmapToFile(
        sourceBitmap: Bitmap,
        destinationFile: File,
        maxDimensionPx: Int = DEFAULT_UI_MAX_DIMENSION_PX,
        jpegQuality: Int = DEFAULT_UPLOAD_JPEG_QUALITY,
    ): Boolean {
        var scaledBitmap: Bitmap? = null
        return try {
            val longestSide = maxOf(sourceBitmap.width, sourceBitmap.height)
            val bitmapToWrite = if (longestSide > maxDimensionPx && longestSide > 0) {
                val scaleRatio = maxDimensionPx.toFloat() / longestSide.toFloat()
                val targetWidth = (sourceBitmap.width * scaleRatio).roundToInt().coerceAtLeast(1)
                val targetHeight = (sourceBitmap.height * scaleRatio).roundToInt().coerceAtLeast(1)
                scaledBitmap = Bitmap.createScaledBitmap(sourceBitmap, targetWidth, targetHeight, true)
                scaledBitmap
            } else {
                sourceBitmap
            }
            destinationFile.parentFile?.mkdirs()
            FileOutputStream(destinationFile).use { outputStream ->
                bitmapToWrite.compress(Bitmap.CompressFormat.JPEG, jpegQuality, outputStream)
            }
            true
        } catch (_: Throwable) {
            false
        } finally {
            scaledBitmap?.recycle()
        }
    }

    private fun ReadExifRotationDegrees(filePath: String): Float {
        return try {
            val exif = ExifInterface(filePath)
            when (exif.getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)) {
                ExifInterface.ORIENTATION_ROTATE_90 -> 90f
                ExifInterface.ORIENTATION_ROTATE_180 -> 180f
                ExifInterface.ORIENTATION_ROTATE_270 -> 270f
                else -> 0f
            }
        } catch (_: Throwable) {
            0f
        }
    }

    private fun DecodeScaledAndOrientedBitmap(
        filePath: String,
        rawWidth: Int,
        rawHeight: Int,
        maxDimensionPx: Int,
        rotationDegrees: Float,
    ): Bitmap? {
        val decodeOptions = BitmapFactory.Options().apply {
            inSampleSize = CalculateInSampleSize(rawWidth, rawHeight, maxDimensionPx)
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        val decodedBitmap = BitmapFactory.decodeFile(filePath, decodeOptions) ?: return null
        var currentBitmap: Bitmap = decodedBitmap

        try {
            if (rotationDegrees != 0f) {
                val rotationMatrix = Matrix().apply { postRotate(rotationDegrees) }
                val rotatedBitmap = Bitmap.createBitmap(
                    currentBitmap,
                    0,
                    0,
                    currentBitmap.width,
                    currentBitmap.height,
                    rotationMatrix,
                    true,
                )
                if (rotatedBitmap !== currentBitmap) {
                    currentBitmap.recycle()
                    currentBitmap = rotatedBitmap
                }
            }

            val longestSide = maxOf(currentBitmap.width, currentBitmap.height)
            if (longestSide > maxDimensionPx && longestSide > 0) {
                val scaleRatio = maxDimensionPx.toFloat() / longestSide.toFloat()
                val targetWidth = (currentBitmap.width * scaleRatio).roundToInt().coerceAtLeast(1)
                val targetHeight = (currentBitmap.height * scaleRatio).roundToInt().coerceAtLeast(1)
                val scaledBitmap = Bitmap.createScaledBitmap(currentBitmap, targetWidth, targetHeight, true)
                if (scaledBitmap !== currentBitmap) {
                    currentBitmap.recycle()
                    currentBitmap = scaledBitmap
                }
            }
            return currentBitmap
        } catch (transformError: Throwable) {
            currentBitmap.recycle()
            throw transformError
        }
    }
}

/**
 * Dosya yolundaki görseli arka planda (Dispatchers.IO) örnekleyip Compose ImageBitmap olarak döndürür.
 */
@Composable
fun RememberScaledImageBitmap(
    filePath: String?,
    maxDimensionPx: Int = ImageProcessingHelpers.DEFAULT_UI_MAX_DIMENSION_PX,
    reloadKey: Any = Unit,
): ImageBitmap? {
    val loadedState = produceState<ImageBitmap?>(
        initialValue = null,
        key1 = filePath,
        key2 = maxDimensionPx,
        key3 = reloadKey,
    ) {
        value = if (filePath.isNullOrBlank()) {
            null
        } else {
            withContext(Dispatchers.IO) {
                ImageProcessingHelpers.LoadSampledBitmap(filePath, maxDimensionPx)?.asImageBitmap()
            }
        }
    }
    return loadedState.value
}
