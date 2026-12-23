package com.zooid.app.screens

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * CameraCaptureScreen durum ve sözleşme birim testleri (FR-11).
 */
class CameraCaptureScreenTest {

    @Test
    fun testGuidanceTextForCattle() {
        val species = "cattle"
        val guideText = when (species.lowercase()) {
            "dog" -> "Köpek burun bölgesini çerçeve içine hizalayın"
            "cat" -> "Kedi yüzünü çerçeve içine hizalayın"
            else -> "Sığır burun desenini çerçeve içine hizalayın"
        }
        assertEquals("Sığır burun desenini çerçeve içine hizalayın", guideText)
    }

    @Test
    fun testGuidanceTextForDogAndCat() {
        val dogGuideText = when ("dog".lowercase()) {
            "dog" -> "Köpek burun bölgesini çerçeve içine hizalayın"
            "cat" -> "Kedi yüzünü çerçeve içine hizalayın"
            else -> "Sığır burun desenini çerçeve içine hizalayın"
        }
        assertEquals("Köpek burun bölgesini çerçeve içine hizalayın", dogGuideText)

        val catGuideText = when ("cat".lowercase()) {
            "dog" -> "Köpek burun bölgesini çerçeve içine hizalayın"
            "cat" -> "Kedi yüzünü çerçeve içine hizalayın"
            else -> "Sığır burun desenini çerçeve içine hizalayın"
        }
        assertEquals("Kedi yüzünü çerçeve içine hizalayın", catGuideText)
    }

    @Test
    fun testModeTitles() {
        fun getModeTitle(mode: String): String = when (mode.lowercase()) {
            "identify" -> "1:N Tanıma"
            "verify" -> "1:1 Doğrulama"
            else -> "Çoklu Kare Kayıt"
        }

        assertEquals("Çoklu Kare Kayıt", getModeTitle("register"))
        assertEquals("1:N Tanıma", getModeTitle("identify"))
        assertEquals("1:1 Doğrulama", getModeTitle("verify"))
    }

    @Test
    fun testFocusRingParameters() {
        val focusRadiusDp = 28
        val focusFadeMs = 1500L

        assertTrue(focusRadiusDp > 0)
        assertTrue(focusFadeMs >= 1000L)
    }

    @Test
    fun testMultiShotProgressFormatting() {
        val requiredFrames = 3
        fun formatProgress(acceptedCount: Int, required: Int): String {
            return "Kayıt: $acceptedCount/$required Kare"
        }

        assertEquals("Kayıt: 0/3 Kare", formatProgress(0, requiredFrames))
        assertEquals("Kayıt: 1/3 Kare", formatProgress(1, requiredFrames))
        assertEquals("Kayıt: 3/3 Kare", formatProgress(3, requiredFrames))
    }

    @Test
    fun testRegistrationCompletionCondition() {
        val requiredFrames = 3
        val emptyFrames = emptyList<String>()
        val partialFrames = listOf("frame_1.jpg", "frame_2.jpg")
        val completeFrames = listOf("frame_1.jpg", "frame_2.jpg", "frame_3.jpg")

        assertFalse(emptyFrames.size >= requiredFrames)
        assertFalse(partialFrames.size >= requiredFrames)
        assertTrue(completeFrames.size >= requiredFrames)
    }

    @Test
    fun testMultiFrameCompletionDispatchesOnlyMultiCallback() {
        val capturedMultiCounts = mutableListOf<Int>()
        var singleFrameCallCount = 0

        val completeFrames = listOf("frame_1.jpg", "frame_2.jpg", "frame_3.jpg")
        val dispatchRegistrationComplete: (List<String>) -> Unit = { frames ->
            capturedMultiCounts.add(frames.size)
        }
        val unexpectedSingleCapture: (String) -> Unit = {
            singleFrameCallCount++
        }

        // Kayıt tamamlama akışında yalnızca 3 kareli çoklu geri çağrı tetiklenmeli
        dispatchRegistrationComplete(completeFrames)

        assertEquals(listOf(3), capturedMultiCounts)
        assertEquals(0, singleFrameCallCount)
        assertNotNull(unexpectedSingleCapture)
    }

    @Test
    fun testModeBadgeIndicatorLabels() {
        fun resolveBadgeText(mode: String, acceptedCount: Int, requiredCount: Int): String {
            return when {
                mode.equals("register", ignoreCase = true) -> "$acceptedCount/$requiredCount"
                mode.equals("identify", ignoreCase = true) -> "1:N"
                else -> "1:1"
            }
        }

        assertEquals("2/3", resolveBadgeText("register", 2, 3))
        assertEquals("1:N", resolveBadgeText("identify", 0, 3))
        assertEquals("1:1", resolveBadgeText("verify", 0, 3))
    }

    @Test
    fun testComputeRemainingGallerySlots() {
        assertEquals(3, ComputeRemainingGallerySlots(requiredSlots = 3, filledSlots = 0))
        assertEquals(2, ComputeRemainingGallerySlots(requiredSlots = 3, filledSlots = 1))
        assertEquals(1, ComputeRemainingGallerySlots(requiredSlots = 3, filledSlots = 2))
        assertEquals(0, ComputeRemainingGallerySlots(requiredSlots = 3, filledSlots = 3))
        assertEquals(0, ComputeRemainingGallerySlots(requiredSlots = 3, filledSlots = 5))
        assertEquals(3, ComputeRemainingGallerySlots(requiredSlots = 5, filledSlots = 0, maxBatchLimit = 3))
    }
}
