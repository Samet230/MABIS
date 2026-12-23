package com.zooid.app.data.image

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Tekrarlı görüntü parmak izi ve karşılaştırma mantığı için JVM birim testleri.
 */
class ImageDuplicateDetectorTest {

    private fun CreateGradientMatrix(width: Int, height: Int, offset: Int, freq: Int): IntArray {
        val pixels = IntArray(width * height)
        for (rowIndex in 0 until height) {
            for (colIndex in 0 until width) {
                val value = ((rowIndex * freq) + (colIndex * 3) + offset) and 0xFF
                pixels[(rowIndex * width) + colIndex] = value
            }
        }
        return pixels
    }

    @Test
    fun testExactShaMatchDetectedAsDuplicate() {
        val firstFp = ImageFingerprint("abc123", BooleanArray(0), FloatArray(0))
        val secondFp = ImageFingerprint("abc123", BooleanArray(0), FloatArray(0))
        assertTrue(ImageDuplicateDetector.IsDuplicatePair(firstFp, secondFp))
    }

    @Test
    fun testNearIdenticalRecompressedCopyDetectedAsDuplicate() {
        val baseMatrix = CreateGradientMatrix(width = 64, height = 64, offset = 10, freq = 5)
        val perturbedMatrix = baseMatrix.mapIndexed { idx, value ->
            val delta = if (idx % 3 == 0) 1 else 0
            (value + delta).coerceIn(0, 255)
        }.toIntArray()

        val firstFp = ImageDuplicateDetector.ComputeFingerprintFromGrayMatrix(baseMatrix, 64, 64, "hash_a")
        val secondFp = ImageDuplicateDetector.ComputeFingerprintFromGrayMatrix(perturbedMatrix, 64, 64, "hash_b")

        assertTrue(ImageDuplicateDetector.IsDuplicateOfAny(secondFp, listOf(firstFp)))
    }

    @Test
    fun testDistinctImagesNotFlaggedAsDuplicate() {
        val firstMatrix = CreateGradientMatrix(width = 64, height = 64, offset = 0, freq = 4)
        val secondMatrix = IntArray(64 * 64) { pixelIndex ->
            val rowIndex = pixelIndex / 64
            val colIndex = pixelIndex % 64
            (((63 - colIndex) * 5) + (rowIndex * 2) + 80) and 0xFF
        }

        val firstFp = ImageDuplicateDetector.ComputeFingerprintFromGrayMatrix(firstMatrix, 64, 64, "hash_1")
        val secondFp = ImageDuplicateDetector.ComputeFingerprintFromGrayMatrix(secondMatrix, 64, 64, "hash_2")

        assertFalse(ImageDuplicateDetector.IsDuplicateOfAny(secondFp, listOf(firstFp)))
    }
}
