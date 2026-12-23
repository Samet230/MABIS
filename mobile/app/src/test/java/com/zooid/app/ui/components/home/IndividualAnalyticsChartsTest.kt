package com.zooid.app.ui.components.home

import com.zooid.app.data.api.ApiFollowedAnimalItem
import com.zooid.app.data.api.ApiMapFocusPoint
import com.zooid.app.data.api.ApiMapPointReplyItem
import com.zooid.app.data.api.ApiMyMapPointItem
import com.zooid.app.data.api.ApiNearbyAnimalItem
import com.zooid.app.data.model.AnimalRecord
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Bireysel rapor grafikleri için saf veri toplama testleri.
 */
class IndividualAnalyticsChartsTest {

    @Test
    fun testEmptyListsProduceZeroedChartData() {
        val chartData = ComputeIndividualChartData(
            userAnimals = emptyList(),
            followedAnimals = emptyList(),
            myMapPoints = emptyList(),
            nearbyAnimals = emptyList(),
            nearbyPublicPoints = emptyList()
        )

        assertEquals(5, chartData.summaryBars.size)
        assertTrue(chartData.summaryBars.all { barItem -> barItem.count == 0 && barItem.heightRatio == 0f })
        assertEquals(0, chartData.totalUniqueAnimals)
        assertTrue(chartData.healthSlices.isEmpty())
        assertEquals(0, chartData.totalReports)
        assertEquals(0, chartData.replyRatePercent)
        assertTrue(chartData.reportStatusBars.isEmpty())
        assertEquals(0, chartData.totalNearbyAnimals)
        assertTrue(chartData.nearbySpeciesBars.isEmpty())
    }

    @Test
    fun testPopulatedDataDeduplicatesAnimalsAndComputesRates() {
        val userAnimals = listOf(
            AnimalRecord(
                animalId = "TR_101",
                name = "Karabaş",
                species = AnimalRecord.SPECIES_DOG,
                breed = "Melez",
                healthStatus = AnimalRecord.HEALTHY,
                qualityScore = 0.92,
                registrationDate = "01.12.2026",
                barnName = "Kadıköy",
                templateCount = 3,
                notes = ""
            ),
            AnimalRecord(
                animalId = "TR_102",
                name = "Pamuk",
                species = AnimalRecord.SPECIES_CAT,
                breed = "Tekir",
                healthStatus = AnimalRecord.SICK,
                qualityScore = 0.88,
                registrationDate = "02.12.2026",
                barnName = "Moda",
                templateCount = 3,
                notes = ""
            )
        )
        val followedAnimals = listOf(
            // TR_101 kayıtlı listede de var; sağlık halkasında tekil sayılmalı
            ApiFollowedAnimalItem(
                followId = "FOL_1",
                animalId = "TR_101",
                species = "dog",
                animalName = "Karabaş",
                healthStatus = "healthy",
                vaccinationStatus = "",
                notes = "",
                province = "İstanbul",
                district = "Kadıköy",
                hasRecentChange = false,
                followedAt = "2026-12-01"
            ),
            ApiFollowedAnimalItem(
                followId = "FOL_2",
                animalId = "TR_203",
                species = "cattle",
                animalName = "Benekli",
                healthStatus = "quarantine",
                vaccinationStatus = "",
                notes = "",
                province = "İstanbul",
                district = "Kadıköy",
                hasRecentChange = true,
                followedAt = "2026-12-02"
            )
        )
        val basePoint = ApiMapFocusPoint(
            id = "PNT_1",
            title = "Bildirim 1",
            pointType = "report",
            latitude = 40.991,
            longitude = 29.027,
            animalCount = 1,
            species = "dog",
            province = "İstanbul",
            district = "Kadıköy",
            neighborhood = "Moda",
            status = "active",
            details = "Detay"
        )
        val myMapPoints = listOf(
            ApiMyMapPointItem(
                point = basePoint,
                replies = listOf(
                    ApiMapPointReplyItem(
                        replyId = "RPL_1",
                        pointId = "PNT_1",
                        responderUserId = "9001",
                        responderFacilityId = "FAC-9001",
                        responderName = "Kadıköy Belediyesi",
                        responderRole = "municipality",
                        replyMessage = "Ekip yönlendirildi.",
                        statusUpdate = "in_progress",
                        createdAt = "2026-12-03"
                    )
                )
            ),
            ApiMyMapPointItem(
                point = basePoint.copy(id = "PNT_2", title = "Bildirim 2"),
                replies = emptyList()
            )
        )
        val nearbyAnimals = listOf(
            ApiNearbyAnimalItem(
                animalId = "NB_1",
                species = "dog",
                name = "Dost",
                breed = "Melez",
                healthStatus = "healthy",
                vaccinationStatus = "",
                notes = "",
                province = "İstanbul",
                district = "Kadıköy",
                latitude = 40.992,
                longitude = 29.028,
                distanceKm = 0.2,
                shotCount = 3,
                isFollowed = false
            ),
            ApiNearbyAnimalItem(
                animalId = "NB_2",
                species = "dog",
                name = "Pati",
                breed = "Melez",
                healthStatus = "healthy",
                vaccinationStatus = "",
                notes = "",
                province = "İstanbul",
                district = "Kadıköy",
                latitude = 40.993,
                longitude = 29.028,
                distanceKm = 0.4,
                shotCount = 3,
                isFollowed = false
            ),
            ApiNearbyAnimalItem(
                animalId = "NB_3",
                species = "cat",
                name = "Mırmır",
                breed = "Tekir",
                healthStatus = "healthy",
                vaccinationStatus = "",
                notes = "",
                province = "İstanbul",
                district = "Kadıköy",
                latitude = 40.994,
                longitude = 29.029,
                distanceKm = 0.6,
                shotCount = 3,
                isFollowed = false
            ),
            ApiNearbyAnimalItem(
                animalId = "NB_4",
                species = "cattle",
                name = "Sarıkız",
                breed = "Simental",
                healthStatus = "healthy",
                vaccinationStatus = "",
                notes = "",
                province = "İstanbul",
                district = "Kadıköy",
                latitude = 40.995,
                longitude = 29.030,
                distanceKm = 0.8,
                shotCount = 3,
                isFollowed = false
            )
        )
        val nearbyPublicPoints = listOf(basePoint.copy(id = "PUB_1"))

        val chartData = ComputeIndividualChartData(
            userAnimals = userAnimals,
            followedAnimals = followedAnimals,
            myMapPoints = myMapPoints,
            nearbyAnimals = nearbyAnimals,
            nearbyPublicPoints = nearbyPublicPoints
        )

        // TR_101 hem kayıtlı hem takipte olduğu için Takip sütunu yalnızca harici TR_203'ü (1) saymalı
        assertEquals(listOf(2, 1, 2, 4, 1), chartData.summaryBars.map { barItem -> barItem.count })
        assertEquals(1f, chartData.summaryBars[3].heightRatio, 0.001f)
        assertEquals(3, chartData.totalUniqueAnimals)
        assertEquals(1, chartData.healthSlices.first { slice -> slice.label == "Sağlıklı" }.count)
        assertEquals(1, chartData.healthSlices.first { slice -> slice.label == "Tedavide" }.count)
        assertEquals(1, chartData.healthSlices.first { slice -> slice.label == "Karantina" }.count)
        assertEquals(2, chartData.totalReports)
        assertEquals(1, chartData.repliedReports)
        assertEquals(1, chartData.pendingReports)
        assertEquals(50, chartData.replyRatePercent)
        assertEquals(4, chartData.totalNearbyAnimals)
        assertEquals(2, chartData.nearbySpeciesBars.first { barItem -> barItem.label == "Köpek" }.count)
        assertEquals(50, chartData.nearbySpeciesBars.first { barItem -> barItem.label == "Köpek" }.percentage)
        assertEquals(1, chartData.nearbySpeciesBars.first { barItem -> barItem.label == "Kedi" }.count)
        assertEquals(1, chartData.nearbySpeciesBars.first { barItem -> barItem.label == "Sığır" }.count)
    }

    @Test
    fun testFilterExternalFollowedAnimalsIgnoresCaseAndWhitespace() {
        val userAnimals = listOf(
            AnimalRecord(
                animalId = "TR_101",
                name = "Karabaş",
                species = AnimalRecord.SPECIES_DOG,
                breed = "Melez",
                healthStatus = AnimalRecord.HEALTHY,
                qualityScore = 0.9,
                registrationDate = "01.12.2026",
                barnName = "",
                templateCount = 3,
                notes = ""
            )
        )
        val followedAnimals = listOf(
            ApiFollowedAnimalItem("F1", " tr_101 ", "dog", "Karabaş", "healthy", "", "", "", "", false, ""),
            ApiFollowedAnimalItem("F2", "DOG_999", "dog", "Dost", "healthy", "", "", "", "", false, "")
        )
        val externalOnly = FilterExternalFollowedAnimals(userAnimals, followedAnimals)
        assertEquals(listOf("DOG_999"), externalOnly.map { item -> item.animalId })
    }
}
