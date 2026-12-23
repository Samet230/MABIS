package com.zooid.app.ui.components.home

import com.zooid.app.data.api.ApiMapFocusPoint
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Harita birleşik filtreleme (kurumsal tür + çoklu tag + yarıçap) ve etiket ayrıştırma testleri.
 */
class MapFilterAndTagComponentsTest {

    private fun BuildSamplePoint(
        id: String,
        pointType: String,
        distanceKm: Double,
        tags: List<String> = emptyList(),
        visibility: String = "public",
        imageUrl: String? = null
    ): ApiMapFocusPoint {
        return ApiMapFocusPoint(
            id = id,
            title = "Point $id",
            pointType = pointType,
            latitude = 38.692,
            longitude = 39.172,
            animalCount = 1,
            species = "dog",
            province = "Elazığ",
            district = "Elazığ Merkez",
            neighborhood = "Çaydaçıra",
            status = "active",
            details = "",
            distanceKm = distanceKm,
            visibility = visibility,
            tags = tags,
            imageUrl = imageUrl
        )
    }

    @Test
    fun testParseTagsAndImageUrlFromJson() {
        val rawJson = """
            {
                "id": "pnt_1",
                "title": "Test Bildirim",
                "pointType": "report",
                "latitude": 38.69,
                "longitude": 39.17,
                "animalCount": 2,
                "species": "dog",
                "province": "Elazığ",
                "district": "Elazığ Merkez",
                "neighborhood": "Çaydaçıra",
                "status": "active",
                "details": "Detay",
                "tags": ["saldirgan", "hasta", "ac"],
                "imageUrl": "/map/uploads/mp_0123456789ab.jpg"
            }
        """.trimIndent()
        val parsed = ApiMapFocusPoint.FromJsonString(rawJson)
        assertEquals(listOf("saldirgan", "hasta", "ac"), parsed.tags)
        assertEquals("/map/uploads/mp_0123456789ab.jpg", parsed.imageUrl)
    }

    @Test
    fun testCombinedCorporateAndMultiTagFiltering() {
        val points = listOf(
            BuildSamplePoint("muni", "municipality", distanceKm = 1.0),
            BuildSamplePoint("vet", "vet_clinic", distanceKm = 2.0),
            BuildSamplePoint("rep_agg", "report", distanceKm = 1.5, tags = listOf("saldirgan", "ac")),
            BuildSamplePoint("rep_lost", "report", distanceKm = 2.5, tags = listOf("kayip")),
            BuildSamplePoint("rep_far", "report", distanceKm = 12.0, tags = listOf("saldirgan"))
        )

        val onlyAggressive = FilterMapPointsCombined(
            points = points,
            selectedCorporateTypes = emptySet(),
            selectedReportTags = setOf("saldirgan"),
            onlyPrivateForMyInstitution = false,
            selectedRadiusKm = 5.0
        )
        assertEquals(listOf("rep_agg"), onlyAggressive.map { item -> item.id })

        val muniAndLost = FilterMapPointsCombined(
            points = points,
            selectedCorporateTypes = setOf("municipality"),
            selectedReportTags = setOf("kayip"),
            onlyPrivateForMyInstitution = false,
            selectedRadiusKm = 5.0
        )
        assertEquals(listOf("muni", "rep_lost"), muniAndLost.map { item -> item.id })

        val allRadiusCount = CountActiveMapFilters(
            selectedCorporateTypes = setOf("municipality"),
            selectedReportTags = setOf("saldirgan", "hasta"),
            onlyPrivateForMyInstitution = false,
            selectedRadiusKm = 10.0
        )
        assertEquals(4, allRadiusCount)

        assertEquals(0xFFEF4444.toInt(), ResolvePinColorForPoint("report", listOf("basibos", "saldirgan")))
        assertTrue(MAP_REPORT_TAG_OPTIONS.map { option -> option.key }.containsAll(listOf("saldirgan", "hasta", "ac", "basibos", "kayip")))
    }
}
