package com.zooid.app.data.quality

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import com.zooid.app.data.image.ImageProcessingHelpers
import java.io.File
import kotlin.math.pow

/**
 * Kalite değerlendirme sonucu veri modeli (FR-01 / FR-16).
 */
data class QualityAssessmentResult(
    val isPassed: Boolean,
    val blurScore: Double,
    val meanBrightness: Double,
    val rejectionReasons: List<String>,
    val recommendedAction: String? = null
)

/**
 * Cihaz üstü (on-device) anlık görüntü kalitesi değerlendiricisi (FR-01, FR-16).
 *
 * configs/quality.yaml ile birebir kalibre edilmiş eşikleri kullanır.
 * Bulanıklık (Laplacian varyansı), parlaklık/pozlama ve çözünürlük kontrollerini
 * sunucuya göndermeden önce telefonda yerel olarak icra eder.
 */
class LocalImageQualityEvaluator(
    val minLaplacianVariance: Double = DEFAULT_MIN_LAPLACIAN_VARIANCE,
    val minBrightness: Double = DEFAULT_MIN_BRIGHTNESS,
    val maxBrightness: Double = DEFAULT_MAX_BRIGHTNESS,
    val minWidth: Int = DEFAULT_MIN_WIDTH,
    val minHeight: Int = DEFAULT_MIN_HEIGHT
) {

    companion object {
        const val DEFAULT_MIN_LAPLACIAN_VARIANCE = 45.0
        const val DEFAULT_MIN_BRIGHTNESS = 40.0
        const val DEFAULT_MAX_BRIGHTNESS = 220.0
        const val DEFAULT_MIN_WIDTH = 160
        const val DEFAULT_MIN_HEIGHT = 160
        const val DEFAULT_MIN_EDGE_DENSITY = 0.0030
        const val QUALITY_ANALYSIS_MAX_WIDTH = 400
        const val FILE_DECODE_TARGET_DIMENSION = 640
        private const val MIN_SAMPLE_SIZE = 1
        private const val SAMPLE_SCALE_STEP = 2

        const val REASON_BLUR = "Görüntü bulanık. Lütfen kamerayı sabit tutun ve odağı bekleyin."
        const val REASON_DARK = "Işık yetersiz. Lütfen daha aydınlık bir ortamda çekim yapın."
        const val REASON_OVEREXPOSED = "Aşırı parlak pozlama. Işık yansımasını önleyin."
        const val REASON_LOW_RESOLUTION = "Çözünürlük yetersiz. Hayvana biraz daha yaklaşın."
        const val REASON_NO_ANIMAL_PATTERN = "Hayvan veya burun deseni tespit edilemedi (Düz zemin veya cansız nesne)."

        const val ACTION_STABILIZE = "Telefonu iki elinizle sıkı tutarak tekrar çekin."
        const val ACTION_LIGHTING = "Fener/flaş ışığını açın veya daha aydınlık bir açıya geçin."
        const val ACTION_REPOSITION = "Aşırı ışık yansımasını engellemek için açıyı değiştirin."
        const val ACTION_GET_CLOSER = "Burun bölgesine biraz daha yaklaşarak odaklayın."
        const val ACTION_FOCUS_ANIMAL = "Kamerayı doğrudan bir hayvanın burnuna veya yüzüne odaklayın."
    }

    /**
     * Dosya çözümlemesinde küçük görselleri çözünürlük eşiğinin altına düşürmeden
     * güvenli inSampleSize ölçek faktörünü hesaplar (JVM testleriyle uyumlu).
     */
    fun CalculateDecodeSampleSize(
        rawWidth: Int,
        rawHeight: Int
    ): Int {
        var sampleSize = ImageProcessingHelpers.CalculateInSampleSize(
            rawWidth = rawWidth,
            rawHeight = rawHeight,
            maxDimensionPx = FILE_DECODE_TARGET_DIMENSION
        )
        while (
            sampleSize > MIN_SAMPLE_SIZE &&
            (rawWidth / sampleSize < minWidth || rawHeight / sampleSize < minHeight)
        ) {
            sampleSize /= SAMPLE_SCALE_STEP
        }
        return sampleSize.coerceAtLeast(MIN_SAMPLE_SIZE)
    }

    /**
     * Ham gri tonlamalı piksel dizisi üzerinde kalite kontrolü yapar (JVM testleriyle uyumlu).
     * Çözünürlük denetimi ölçeklenmiş tampon yerine her zaman orijinal boyutlar üzerinden yürütülür.
     */
    fun AssessGrayscalePixels(
        grayscalePixels: IntArray,
        imageWidth: Int,
        imageHeight: Int,
        originalWidth: Int = imageWidth,
        originalHeight: Int = imageHeight
    ): QualityAssessmentResult {
        val rejectionReasons = mutableListOf<String>()
        var recommendedAction: String? = null

        // 1. Çözünürlük Denetimi (orijinal görüntü boyutuna göre)
        if (originalWidth < minWidth || originalHeight < minHeight || grayscalePixels.isEmpty()) {
            rejectionReasons.add(REASON_LOW_RESOLUTION)
            recommendedAction = ACTION_GET_CLOSER
            return QualityAssessmentResult(
                isPassed = false,
                blurScore = 0.0,
                meanBrightness = 0.0,
                rejectionReasons = rejectionReasons,
                recommendedAction = recommendedAction
            )
        }

        // 2. Parlaklık / Pozlama Denetimi
        val meanBrightness = CalculateMeanBrightness(grayscalePixels)
        if (meanBrightness < minBrightness) {
            rejectionReasons.add(REASON_DARK)
            recommendedAction = ACTION_LIGHTING
        } else if (meanBrightness > maxBrightness) {
            rejectionReasons.add(REASON_OVEREXPOSED)
            recommendedAction = ACTION_REPOSITION
        }

        // 3. Laplacian Bulanıklık Denetimi
        val blurScore = CalculateLaplacianVariance(grayscalePixels, imageWidth, imageHeight)
        if (blurScore < minLaplacianVariance) {
            rejectionReasons.add(REASON_BLUR)
            if (recommendedAction == null) {
                recommendedAction = ACTION_STABILIZE
            }
        }

        // 4. Organik Biyometrik Doku ve Kenar Varlığı Denetimi (Rastgele Cansız Nesne Engelleme)
        val edgeDensity = CalculateEdgeDensity(grayscalePixels, imageWidth, imageHeight)
        if (edgeDensity < DEFAULT_MIN_EDGE_DENSITY) {
            rejectionReasons.add(REASON_NO_ANIMAL_PATTERN)
            if (recommendedAction == null) {
                recommendedAction = ACTION_FOCUS_ANIMAL
            }
        }

        val contrastBalance = CalculateOtsuBalance(grayscalePixels)
        if (contrastBalance < 0.05 || contrastBalance > 0.95) {
            rejectionReasons.add("Geçersiz desen kontrastı: Burun gözenek ve papilla yapısı bulunamadı.")
            if (recommendedAction == null) {
                recommendedAction = ACTION_FOCUS_ANIMAL
            }
        }

        val isPassed = rejectionReasons.isEmpty()
        return QualityAssessmentResult(
            isPassed = isPassed,
            blurScore = blurScore,
            meanBrightness = meanBrightness,
            rejectionReasons = rejectionReasons,
            recommendedAction = if (isPassed) null else recommendedAction
        )
    }

    /**
     * Android Bitmap nesnesi üzerinde kalite değerlendirmesi yapar.
     * Çözünürlük kontrolü küçültülmüş analiz tamponuna değil orijinal boyutlara göre uygulanır.
     */
    fun AssessBitmap(
        bitmap: Bitmap,
        originalWidth: Int = bitmap.width,
        originalHeight: Int = bitmap.height
    ): QualityAssessmentResult {
        if (originalWidth < minWidth || originalHeight < minHeight) {
            return QualityAssessmentResult(
                isPassed = false,
                blurScore = 0.0,
                meanBrightness = 0.0,
                rejectionReasons = listOf(REASON_LOW_RESOLUTION),
                recommendedAction = ACTION_GET_CLOSER
            )
        }

        val width = bitmap.width
        val height = bitmap.height

        // Hızlı değerlendirme için gerekirse örnekleme yap
        val targetWidth = width.coerceAtMost(QUALITY_ANALYSIS_MAX_WIDTH)
        val targetHeight = (height * (targetWidth.toFloat() / width)).toInt().coerceAtLeast(1)

        val workingBitmap = if (width != targetWidth) {
            Bitmap.createScaledBitmap(bitmap, targetWidth, targetHeight, true)
        } else {
            bitmap
        }

        return try {
            val actualWidth = workingBitmap.width
            val actualHeight = workingBitmap.height
            val pixelArray = IntArray(actualWidth * actualHeight)
            workingBitmap.getPixels(pixelArray, 0, actualWidth, 0, 0, actualWidth, actualHeight)

            val grayscalePixels = IntArray(pixelArray.size)
            for (index in pixelArray.indices) {
                val color = pixelArray[index]
                val red = (color shr 16) and 0xFF
                val green = (color shr 8) and 0xFF
                val blue = color and 0xFF
                // Standart Rec. 601 Luma dönüşümü (0.299R + 0.587G + 0.114B)
                val luma = (0.299 * red + 0.587 * green + 0.114 * blue).toInt()
                grayscalePixels[index] = luma
            }

            AssessGrayscalePixels(
                grayscalePixels = grayscalePixels,
                imageWidth = actualWidth,
                imageHeight = actualHeight,
                originalWidth = originalWidth,
                originalHeight = originalHeight
            )
        } finally {
            if (workingBitmap !== bitmap) {
                workingBitmap.recycle()
            }
        }
    }

    /**
     * Kaydedilmiş bir JPEG dosyasını diskten okuyup kalite değerlendirmesi yapar.
     * Önce yalnızca dosya başlığından orijinal piksel boyutlarını denetler.
     */
    fun AssessFile(imageFile: File): QualityAssessmentResult {
        if (!imageFile.exists() || imageFile.length() == 0L) {
            return QualityAssessmentResult(
                isPassed = false,
                blurScore = 0.0,
                meanBrightness = 0.0,
                rejectionReasons = listOf("Görüntü dosyası okunamadı veya boş."),
                recommendedAction = "Fotoğrafı tekrar çekin."
            )
        }

        return try {
            val boundsOptions = BitmapFactory.Options().apply {
                inJustDecodeBounds = true
            }
            BitmapFactory.decodeFile(imageFile.absolutePath, boundsOptions)
            val originalWidth = boundsOptions.outWidth
            val originalHeight = boundsOptions.outHeight

            if (originalWidth <= 0 || originalHeight <= 0) {
                return QualityAssessmentResult(
                    isPassed = false,
                    blurScore = 0.0,
                    meanBrightness = 0.0,
                    rejectionReasons = listOf("Görüntü formatı çözümlenemedi."),
                    recommendedAction = "Lütfen kamerayı sabit tutarak yeniden çekin."
                )
            }

            if (originalWidth < minWidth || originalHeight < minHeight) {
                return QualityAssessmentResult(
                    isPassed = false,
                    blurScore = 0.0,
                    meanBrightness = 0.0,
                    rejectionReasons = listOf(REASON_LOW_RESOLUTION),
                    recommendedAction = ACTION_GET_CLOSER
                )
            }

            val options = BitmapFactory.Options().apply {
                inJustDecodeBounds = false
                inSampleSize = CalculateDecodeSampleSize(originalWidth, originalHeight)
            }
            val decodedBitmap = BitmapFactory.decodeFile(imageFile.absolutePath, options)
            if (decodedBitmap == null) {
                QualityAssessmentResult(
                    isPassed = false,
                    blurScore = 0.0,
                    meanBrightness = 0.0,
                    rejectionReasons = listOf("Görüntü formatı çözümlenemedi."),
                    recommendedAction = "Lütfen kamerayı sabit tutarak yeniden çekin."
                )
            } else {
                try {
                    AssessBitmap(
                        bitmap = decodedBitmap,
                        originalWidth = originalWidth,
                        originalHeight = originalHeight
                    )
                } finally {
                    decodedBitmap.recycle()
                }
            }
        } catch (readException: Exception) {
            QualityAssessmentResult(
                isPassed = false,
                blurScore = 0.0,
                meanBrightness = 0.0,
                rejectionReasons = listOf("Dosya işleme hatası: ${readException.message}"),
                recommendedAction = "Tekrar çekim yapın."
            )
        }
    }

    /**
     * Gri tonlamalı piksellerin ortalama parlaklığını hesaplar.
     */
    fun CalculateMeanBrightness(grayscalePixels: IntArray): Double {
        if (grayscalePixels.isEmpty()) return 0.0
        var totalSum = 0.0
        for (pixel in grayscalePixels) {
            totalSum += pixel
        }
        return totalSum / grayscalePixels.size
    }

    /**
     * Discrete Laplacian çekirdeği ([[0, 1, 0], [1, -4, 1], [0, 1, 0]]) ile konvolüsyon yapıp
     * yanıtların varyansını (Laplacian Variance) hesaplar.
     */
    fun CalculateLaplacianVariance(
        grayscalePixels: IntArray,
        imageWidth: Int,
        imageHeight: Int
    ): Double {
        if (imageWidth < 3 || imageHeight < 3 || grayscalePixels.size != imageWidth * imageHeight) {
            return 0.0
        }

        val laplacianResponses = ArrayList<Double>((imageWidth - 2) * (imageHeight - 2))
        var responseSum = 0.0

        for (row in 1 until imageHeight - 1) {
            val rowOffset = row * imageWidth
            for (col in 1 until imageWidth - 1) {
                val centerIndex = rowOffset + col
                val centerVal = grayscalePixels[centerIndex]
                val topVal = grayscalePixels[centerIndex - imageWidth]
                val bottomVal = grayscalePixels[centerIndex + imageWidth]
                val leftVal = grayscalePixels[centerIndex - 1]
                val rightVal = grayscalePixels[centerIndex + 1]

                // Laplacian response: top + bottom + left + right - 4 * center
                val laplacianVal = (topVal + bottomVal + leftVal + rightVal - 4 * centerVal).toDouble()
                laplacianResponses.add(laplacianVal)
                responseSum += laplacianVal
            }
        }

        if (laplacianResponses.isEmpty()) return 0.0

        val meanResponse = responseSum / laplacianResponses.size
        var varianceSum = 0.0
        for (response in laplacianResponses) {
            varianceSum += (response - meanResponse).pow(2.0)
        }

        return varianceSum / laplacianResponses.size
    }

    /**
     * Görüntüdeki organik kenar yoğunluğunu (Gradient Edge Density) hesaplar.
     * Düz yüzeyler (duvar, masa, kağıt, ekran) çok düşük kenar yoğunluğuna sahiptir.
     */
    fun CalculateEdgeDensity(grayscalePixels: IntArray, imageWidth: Int, imageHeight: Int): Double {
        if (imageWidth < 3 || imageHeight < 3) return 0.0
        var edgePixelCount = 0
        val totalValidPixels = (imageWidth - 2) * (imageHeight - 2)
        val gradientThreshold = 26

        for (row in 1 until imageHeight - 1) {
            val rowOffset = row * imageWidth
            for (col in 1 until imageWidth - 1) {
                val centerIndex = rowOffset + col
                val gx = kotlin.math.abs(grayscalePixels[centerIndex + 1] - grayscalePixels[centerIndex - 1])
                val gy = kotlin.math.abs(grayscalePixels[centerIndex + imageWidth] - grayscalePixels[centerIndex - imageWidth])
                if ((gx + gy) > gradientThreshold) {
                    edgePixelCount++
                }
            }
        }
        return edgePixelCount.toDouble() / totalValidPixels.toDouble()
    }

    /**
     * Otsu eşikleme ile gözenek ve papilla kontrast dengesini hesaplar.
     */
    fun CalculateOtsuBalance(grayscalePixels: IntArray): Double {
        if (grayscalePixels.isEmpty()) return 0.5
        val histogram = IntArray(256)
        for (pixel in grayscalePixels) {
            val clamped = pixel.coerceIn(0, 255)
            histogram[clamped]++
        }
        val totalPixels = grayscalePixels.size

        var sum = 0.0
        for (intensity in 0..255) {
            sum += intensity * histogram[intensity]
        }

        var sumBackground = 0.0
        var weightBackground = 0
        var maxVariance = 0.0
        var optimalThreshold = 128

        for (threshold in 0..255) {
            weightBackground += histogram[threshold]
            if (weightBackground == 0) continue
            val weightForeground = totalPixels - weightBackground
            if (weightForeground == 0) break

            sumBackground += threshold * histogram[threshold]
            val meanBackground = sumBackground / weightBackground
            val meanForeground = (sum - sumBackground) / weightForeground

            val betweenClassVariance = weightBackground.toDouble() * weightForeground.toDouble() * (meanBackground - meanForeground) * (meanBackground - meanForeground)
            if (betweenClassVariance > maxVariance) {
                maxVariance = betweenClassVariance
                optimalThreshold = threshold
            }
        }

        var darkCount = 0
        for (pixel in grayscalePixels) {
            if (pixel <= optimalThreshold) {
                darkCount++
            }
        }
        return darkCount.toDouble() / totalPixels.toDouble()
    }
}
