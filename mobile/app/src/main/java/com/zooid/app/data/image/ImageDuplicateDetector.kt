package com.zooid.app.data.image

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import java.io.File
import java.security.MessageDigest
import kotlin.math.abs

/**
 * Tekrarlı fotoğraf tespiti için görüntü parmak izi (dosya SHA-256 + 256-bit dHash + 64x64 gri örneklem).
 */
data class ImageFingerprint(
    val fileSha256: String,
    val dhashBits: BooleanArray,
    val grayThumb64: FloatArray,
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is ImageFingerprint) return false
        return fileSha256 == other.fileSha256 &&
            dhashBits.contentEquals(other.dhashBits) &&
            grayThumb64.contentEquals(other.grayThumb64)
    }

    override fun hashCode(): Int {
        var result = fileSha256.hashCode()
        result = 31 * result + dhashBits.contentHashCode()
        result = 31 * result + grayThumb64.contentHashCode()
        return result
    }
}

/**
 * Kayıt sırasında aynı veya yeniden sıkıştırılmış birebir kopya görsellerin iki kez eklenmesini engeller.
 * Eşik değerleri gerçek sığır/köpek çoklu açılı kare çiftleri üzerinde yanlış ret vermeyecek şekilde kalibre edilmiştir.
 */
object ImageDuplicateDetector {
    const val DHASH_SIDE_WIDTH: Int = 17
    const val DHASH_SIDE_HEIGHT: Int = 16
    const val THUMB_SIDE_PX: Int = 64
    const val MAX_HAMMING_DISTANCE: Int = 8
    const val MAX_PIXEL_MAE: Float = 2.5f
    const val DUPLICATE_MESSAGE: String =
        "Aynı fotoğraf iki kez eklenemez. Lütfen hayvanın farklı açıdan bir fotoğrafını seçin."

    /**
     * Bir dosyadan SHA-256 özeti ve mümkünse algısal dHash/MAE parmak izi hesaplar.
     */
    fun ComputeFingerprintFromFile(sourceFile: File): ImageFingerprint? {
        if (!sourceFile.exists() || !sourceFile.isFile || sourceFile.length() <= 0L) {
            return null
        }
        return try {
            val fileDigest = ComputeFileSha256(sourceFile)
            val sampledBitmap = DecodeSmallBitmapForFingerprint(sourceFile)
            if (sampledBitmap != null) {
                try {
                    ComputeFingerprintFromBitmap(sampledBitmap, fileDigest)
                } finally {
                    sampledBitmap.recycle()
                }
            } else {
                ImageFingerprint(
                    fileSha256 = fileDigest,
                    dhashBits = BooleanArray(0),
                    grayThumb64 = FloatArray(0),
                )
            }
        } catch (_: Throwable) {
            null
        }
    }

    /**
     * Bir gri veya renkli piksel matrisinden doğrudan parmak izi hesaplar (JVM testlerine uygundur).
     */
    fun ComputeFingerprintFromGrayMatrix(
        grayPixels: IntArray,
        imageWidth: Int,
        imageHeight: Int,
        digestHex: String,
    ): ImageFingerprint {
        val hashGray = ResizeGrayNearestOrArea(
            grayPixels = grayPixels,
            srcWidth = imageWidth,
            srcHeight = imageHeight,
            dstWidth = DHASH_SIDE_WIDTH,
            dstHeight = DHASH_SIDE_HEIGHT,
        )
        val bitCount = DHASH_SIDE_HEIGHT * (DHASH_SIDE_WIDTH - 1)
        val dhashBits = BooleanArray(bitCount)
        var bitIndex = 0
        for (rowIndex in 0 until DHASH_SIDE_HEIGHT) {
            val rowOffset = rowIndex * DHASH_SIDE_WIDTH
            for (colIndex in 0 until DHASH_SIDE_WIDTH - 1) {
                dhashBits[bitIndex] = hashGray[rowOffset + colIndex + 1] > hashGray[rowOffset + colIndex]
                bitIndex++
            }
        }

        val thumbGray = ResizeGrayNearestOrArea(
            grayPixels = grayPixels,
            srcWidth = imageWidth,
            srcHeight = imageHeight,
            dstWidth = THUMB_SIDE_PX,
            dstHeight = THUMB_SIDE_PX,
        )
        return ImageFingerprint(
            fileSha256 = digestHex,
            dhashBits = dhashBits,
            grayThumb64 = thumbGray,
        )
    }

    /**
     * Aday parmak izinin mevcut kayıt karelerinden herhangi biriyle aynı/kopya olup olmadığını kontrol eder.
     */
    fun IsDuplicateOfAny(
        candidateFingerprint: ImageFingerprint,
        existingFingerprints: List<ImageFingerprint>,
        maxHammingDistance: Int = MAX_HAMMING_DISTANCE,
        maxPixelMae: Float = MAX_PIXEL_MAE,
    ): Boolean {
        for (existingItem in existingFingerprints) {
            if (IsDuplicatePair(candidateFingerprint, existingItem, maxHammingDistance, maxPixelMae)) {
                return true
            }
        }
        return false
    }

    /**
     * İki parmak izi arasındaki birebir ve algısal yakınlığı kıyaslar.
     */
    fun IsDuplicatePair(
        firstFingerprint: ImageFingerprint,
        secondFingerprint: ImageFingerprint,
        maxHammingDistance: Int = MAX_HAMMING_DISTANCE,
        maxPixelMae: Float = MAX_PIXEL_MAE,
    ): Boolean {
        if (firstFingerprint.fileSha256.isNotBlank() &&
            firstFingerprint.fileSha256 == secondFingerprint.fileSha256
        ) {
            return true
        }
        if (firstFingerprint.dhashBits.isEmpty() ||
            firstFingerprint.dhashBits.size != secondFingerprint.dhashBits.size ||
            firstFingerprint.grayThumb64.isEmpty() ||
            firstFingerprint.grayThumb64.size != secondFingerprint.grayThumb64.size
        ) {
            return false
        }

        var hammingDistance = 0
        for (bitIndex in firstFingerprint.dhashBits.indices) {
            if (firstFingerprint.dhashBits[bitIndex] != secondFingerprint.dhashBits[bitIndex]) {
                hammingDistance++
                if (hammingDistance > maxHammingDistance) {
                    return false
                }
            }
        }

        var totalAbsDiff = 0f
        for (pixelIndex in firstFingerprint.grayThumb64.indices) {
            totalAbsDiff += abs(firstFingerprint.grayThumb64[pixelIndex] - secondFingerprint.grayThumb64[pixelIndex])
        }
        val pixelMae = totalAbsDiff / firstFingerprint.grayThumb64.size.toFloat()
        return pixelMae <= maxPixelMae
    }

    /**
     * Dosya baytlarından SHA-256 hex özeti üretir.
     */
    fun ComputeFileSha256(sourceFile: File): String {
        val messageDigest = MessageDigest.getInstance("SHA-256")
        sourceFile.inputStream().use { inputStream ->
            val chunkBuffer = ByteArray(8192)
            while (true) {
                val readBytes = inputStream.read(chunkBuffer)
                if (readBytes <= 0) break
                messageDigest.update(chunkBuffer, 0, readBytes)
            }
        }
        return messageDigest.digest().joinToString("") { byteItem -> "%02x".format(byteItem) }
    }

    private fun DecodeSmallBitmapForFingerprint(sourceFile: File): Bitmap? {
        val boundsOptions = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(sourceFile.absolutePath, boundsOptions)
        val rawWidth = boundsOptions.outWidth
        val rawHeight = boundsOptions.outHeight
        if (rawWidth <= 0 || rawHeight <= 0) {
            return null
        }
        val decodeOptions = BitmapFactory.Options().apply {
            inSampleSize = ImageProcessingHelpers.CalculateInSampleSize(
                rawWidth = rawWidth,
                rawHeight = rawHeight,
                maxDimensionPx = 256,
            )
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        return BitmapFactory.decodeFile(sourceFile.absolutePath, decodeOptions)
    }

    private fun ComputeFingerprintFromBitmap(sourceBitmap: Bitmap, digestHex: String): ImageFingerprint {
        val scaledBitmap = if (sourceBitmap.width != THUMB_SIDE_PX || sourceBitmap.height != THUMB_SIDE_PX) {
            Bitmap.createScaledBitmap(sourceBitmap, THUMB_SIDE_PX, THUMB_SIDE_PX, true)
        } else {
            sourceBitmap
        }
        val argbPixels = IntArray(THUMB_SIDE_PX * THUMB_SIDE_PX)
        try {
            scaledBitmap.getPixels(argbPixels, 0, THUMB_SIDE_PX, 0, 0, THUMB_SIDE_PX, THUMB_SIDE_PX)
        } finally {
            if (scaledBitmap !== sourceBitmap) {
                scaledBitmap.recycle()
            }
        }
        val grayPixels = IntArray(argbPixels.size)
        for (pixelIndex in argbPixels.indices) {
            val argbColor = argbPixels[pixelIndex]
            val redChannel = (argbColor shr 16) and 0xFF
            val greenChannel = (argbColor shr 8) and 0xFF
            val blueChannel = argbColor and 0xFF
            grayPixels[pixelIndex] = ((redChannel * 299) + (greenChannel * 587) + (blueChannel * 114)) / 1000
        }
        return ComputeFingerprintFromGrayMatrix(
            grayPixels = grayPixels,
            imageWidth = THUMB_SIDE_PX,
            imageHeight = THUMB_SIDE_PX,
            digestHex = digestHex,
        )
    }

    private fun ResizeGrayNearestOrArea(
        grayPixels: IntArray,
        srcWidth: Int,
        srcHeight: Int,
        dstWidth: Int,
        dstHeight: Int,
    ): FloatArray {
        val outputValues = FloatArray(dstWidth * dstHeight)
        if (srcWidth <= 0 || srcHeight <= 0 || dstWidth <= 0 || dstHeight <= 0) {
            return outputValues
        }
        val scaleX = srcWidth.toFloat() / dstWidth.toFloat()
        val scaleY = srcHeight.toFloat() / dstHeight.toFloat()
        for (dstY in 0 until dstHeight) {
            val srcStartY = (dstY * scaleY).toInt().coerceIn(0, srcHeight - 1)
            val srcEndY = (((dstY + 1) * scaleY).toInt()).coerceIn(srcStartY + 1, srcHeight)
            for (dstX in 0 until dstWidth) {
                val srcStartX = (dstX * scaleX).toInt().coerceIn(0, srcWidth - 1)
                val srcEndX = (((dstX + 1) * scaleX).toInt()).coerceIn(srcStartX + 1, srcWidth)
                var pixelSum = 0f
                var pixelCount = 0
                for (srcY in srcStartY until srcEndY) {
                    val rowOffset = srcY * srcWidth
                    for (srcX in srcStartX until srcEndX) {
                        pixelSum += grayPixels[rowOffset + srcX].toFloat()
                        pixelCount++
                    }
                }
                outputValues[(dstY * dstWidth) + dstX] = if (pixelCount > 0) pixelSum / pixelCount else 0f
            }
        }
        return outputValues
    }
}
