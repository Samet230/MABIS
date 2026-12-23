package com.zooid.app.data.quality

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * LocalImageQualityEvaluator cihaz üstü kalite kapısı birim testleri (FR-01, FR-16).
 */
class LocalImageQualityEvaluatorTest {

    private val evaluator = LocalImageQualityEvaluator(
        minLaplacianVariance = 45.0,
        minBrightness = 40.0,
        maxBrightness = 220.0,
        minWidth = 160,
        minHeight = 160
    )

    @Test
    fun testSharpHighContrastPatternPasses() {
        val width = 200
        val height = 200
        val pixels = IntArray(width * height)

        // Yüksek kontrastlı satranç deseni (net kenarlar -> yüksek Laplacian varyansı)
        for (y in 0 until height) {
            for (x in 0 until width) {
                val isBlack = ((x / 10) + (y / 10)) % 2 == 0
                pixels[y * width + x] = if (isBlack) 60 else 180
            }
        }

        val result = evaluator.AssessGrayscalePixels(pixels, width, height)

        assertTrue("Net yüksek kontrastlı desen kalite kapısından geçmelidir", result.isPassed)
        assertTrue("Bulanıklık skoru taban eşikten yüksek olmalıdır", result.blurScore > 45.0)
        assertTrue("Parlaklık kabul edilebilir aralıkta olmalıdır", result.meanBrightness in 40.0..220.0)
        assertTrue("Elenme nedeni olmamalıdır", result.rejectionReasons.isEmpty())
    }

    @Test
    fun testBlurryUniformImageRejection() {
        val width = 200
        val height = 200
        val pixels = IntArray(width * height) { 120 } // Tamamen homojen düz gri (varyans = 0)

        val result = evaluator.AssessGrayscalePixels(pixels, width, height)

        assertFalse("Düz bulanık görüntü reddedilmelidir", result.isPassed)
        assertEquals(0.0, result.blurScore, 1e-5)
        assertTrue(
            "Elenme nedeni bulanıklık içermelidir",
            result.rejectionReasons.any { it.contains("bulanık", ignoreCase = true) }
        )
        assertNotNull("Önerilen aksiyon sağlanmalıdır", result.recommendedAction)
    }

    @Test
    fun testDarkImageRejection() {
        val width = 200
        val height = 200
        val pixels = IntArray(width * height) { 15 } // Aşırı karanlık

        val result = evaluator.AssessGrayscalePixels(pixels, width, height)

        assertFalse("Aşırı karanlık görüntü reddedilmelidir", result.isPassed)
        assertTrue("Ortalama parlaklık 40'ın altında olmalıdır", result.meanBrightness < 40.0)
        assertTrue(
            "Elenme nedeni yetersiz ışık/karanlık içermelidir",
            result.rejectionReasons.any { it.contains("ışık yetersiz", ignoreCase = true) }
        )
    }

    @Test
    fun testOverexposedImageRejection() {
        val width = 200
        val height = 200
        val pixels = IntArray(width * height) { 245 } // Aşırı patlamış parlak

        val result = evaluator.AssessGrayscalePixels(pixels, width, height)

        assertFalse("Aşırı parlak pozlama reddedilmelidir", result.isPassed)
        assertTrue("Ortalama parlaklık 220'nin üstünde olmalıdır", result.meanBrightness > 220.0)
        assertTrue(
            "Elenme nedeni aşırı parlaklık içermelidir",
            result.rejectionReasons.any { it.contains("parlak", ignoreCase = true) }
        )
    }

    @Test
    fun testLowResolutionRejection() {
        val width = 120
        val height = 120 // Taban eşik 160x160'ın altında
        val pixels = IntArray(width * height) { 100 }

        val result = evaluator.AssessGrayscalePixels(pixels, width, height)

        assertFalse("Düşük çözünürlük reddedilmelidir", result.isPassed)
        assertTrue(
            "Elenme nedeni çözünürlük içermelidir",
            result.rejectionReasons.any { it.contains("çözünürlük yetersiz", ignoreCase = true) }
        )
    }

    @Test
    fun testMeanBrightnessCalculation() {
        val pixels = intArrayOf(50, 100, 150, 200)
        val mean = evaluator.CalculateMeanBrightness(pixels)
        assertEquals(125.0, mean, 1e-5)
    }

    @Test
    fun testLaplacianVarianceCalculation() {
        // 4x4 matris: merkezde zıt değer
        val width = 4
        val height = 4
        val pixels = intArrayOf(
            100, 100, 100, 100,
            100, 200, 100, 100,
            100, 100, 100, 100,
            100, 100, 100, 100
        )
        val variance = evaluator.CalculateLaplacianVariance(pixels, width, height)
        assertTrue("Merkezdeki zıt piksel varyans üretmelidir", variance > 0.0)
    }

    @Test
    fun testDecodeSampleSizePreservesSmallCattleAndDogImages() {
        assertEquals(1, evaluator.CalculateDecodeSampleSize(rawWidth = 312, rawHeight = 247))
        assertEquals(1, evaluator.CalculateDecodeSampleSize(rawWidth = 224, rawHeight = 224))
        assertEquals(1, evaluator.CalculateDecodeSampleSize(rawWidth = 491, rawHeight = 379))
        assertEquals(1, evaluator.CalculateDecodeSampleSize(rawWidth = 1280, rawHeight = 200))

        val cameraSampleSize = evaluator.CalculateDecodeSampleSize(rawWidth = 4000, rawHeight = 3000)
        assertTrue("Büyük kamera karesi bellek tasarrufu için örneklenmelidir", cameraSampleSize >= 2)
        assertTrue("Örneklenmiş genişlik eşiğin üstünde kalmalıdır", (4000 / cameraSampleSize) >= 160)
        assertTrue("Örneklenmiş yükseklik eşiğin üstünde kalmalıdır", (3000 / cameraSampleSize) >= 160)
    }

    @Test
    fun testWideScaledImageUsesOriginalDimensionsForResolutionCheck() {
        val workingWidth = 400
        val workingHeight = 150 // Ölçeklenmiş 21:9 karede yükseklik 160 altına düşebilir
        val pixels = IntArray(workingWidth * workingHeight)
        for (row in 0 until workingHeight) {
            for (col in 0 until workingWidth) {
                val isDark = ((col / 10) + (row / 10)) % 2 == 0
                pixels[row * workingWidth + col] = if (isDark) 60 else 180
            }
        }

        val result = evaluator.AssessGrayscalePixels(
            grayscalePixels = pixels,
            imageWidth = workingWidth,
            imageHeight = workingHeight,
            originalWidth = 2100,
            originalHeight = 900
        )
        assertTrue("Orijinal boyutu yeterli olan geniş kare reddedilmemelidir", result.isPassed)
    }

    @Test
    fun testSmallOriginalDimensionsRejectedEvenWhenWorkingBufferLarger() {
        val workingWidth = 200
        val workingHeight = 200
        val pixels = IntArray(workingWidth * workingHeight) { 120 }

        val result = evaluator.AssessGrayscalePixels(
            grayscalePixels = pixels,
            imageWidth = workingWidth,
            imageHeight = workingHeight,
            originalWidth = 120,
            originalHeight = 120
        )
        assertFalse("Orijinal boyutu 160x160 altındaki görsel reddedilmelidir", result.isPassed)
        assertTrue(
            result.rejectionReasons.any { it.contains("çözünürlük yetersiz", ignoreCase = true) }
        )
    }
}
