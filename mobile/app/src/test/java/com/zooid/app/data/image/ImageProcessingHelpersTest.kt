package com.zooid.app.data.image

import com.zooid.app.data.model.AnimalRecord
import com.zooid.app.data.model.GeoLocation
import com.zooid.app.screens.GetNearestInstitution
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test
import java.io.File

/**
 * Görsel örnekleme, upload güvenliği ve sahte varsayılan veri temizliği için P1 birim testleri.
 */
class ImageProcessingHelpersTest {

    @Test
    fun testCalculateInSampleSizePowersOfTwo() {
        assertEquals(1, ImageProcessingHelpers.CalculateInSampleSize(800, 600, 1024))
        assertEquals(2, ImageProcessingHelpers.CalculateInSampleSize(4000, 3000, 1024))
        assertEquals(4, ImageProcessingHelpers.CalculateInSampleSize(4096, 3072, 1024))
        assertEquals(8, ImageProcessingHelpers.CalculateInSampleSize(2560, 1440, 256))
    }

    @Test
    fun testCalculateInSampleSizeHandlesInvalidDimensions() {
        assertEquals(1, ImageProcessingHelpers.CalculateInSampleSize(0, 600, 1024))
        assertEquals(1, ImageProcessingHelpers.CalculateInSampleSize(-100, 200, 1024))
        assertEquals(1, ImageProcessingHelpers.CalculateInSampleSize(2000, 1000, 0))
    }

    @Test
    fun testCompressImageForUploadHandlesMissingFileSafely() {
        val missingFile = File("non_existent_mabis_test_image.jpg")
        val result = ImageProcessingHelpers.CompressImageForUpload(missingFile)

        assertFalse(result.isTemporaryCopy)
        assertEquals(missingFile.path, result.file.path)
    }

    @Test
    fun testDefaultBarnNameAndInstitutionHaveNoMockValues() {
        assertEquals("", AnimalRecord.DEFAULT_BARN_NAME)

        val minimalJson = """
            {"animalId":"TR-9901","name":"Zeytin","species":"cattle","breed":"Holstein","healthStatus":"healthy","registrationDate":"14.12.2026"}
        """.trimIndent()
        val parsed = AnimalRecord.FromJson(minimalJson)
        assertEquals("", parsed.barnName)

        val emptyLocation = GeoLocation(province = "", district = "", neighborhood = "")
        val livestockInfo = GetNearestInstitution(emptyLocation, "cattle")
        assertFalse(livestockInfo.name.contains("Kadıköy"))
        assertFalse(livestockInfo.phone.contains("0216"))
        assertFalse(livestockInfo.distance.contains("1.2 km"))

        val strayInfo = GetNearestInstitution(emptyLocation, "dog")
        assertFalse(strayInfo.name.contains("Kadıköy"))
        assertFalse(strayInfo.phone.contains("0216"))
        assertFalse(strayInfo.distance.contains("0.8 km"))
    }
}
