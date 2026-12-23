package com.zooid.app.data.api

import com.zooid.app.data.model.AnimalRecord
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * ZooIdApiClient, JsonCodec ve API yanıt modelleri sözleşme testleri (FR-07, FR-08, FR-15).
 */
class ZooIdApiClientTest {

    @Test
    fun testClientDefaultConfiguration() {
        val client = ZooIdApiClient()
        assertEquals("http://127.0.0.1:8000", client.baseUrl)
        assertTrue(client.timeoutMilliseconds >= 10_000)
    }

    @Test
    fun testCustomBaseUrlSanitization() {
        val client = ZooIdApiClient(baseUrl = "http://192.168.1.100:8000/")
        assertEquals("http://192.168.1.100:8000/", client.baseUrl)
    }

    @Test
    fun testAuthTokenAndAdminKeyLifecycle() {
        ZooIdApiClient.ClearSessionTokens()
        assertFalse(ZooIdApiClient.HasAdminCredentials())
        assertNull(ZooIdApiClient.GetAuthToken())

        ZooIdApiClient.SetAuthToken("local_offline_token")
        assertNull(ZooIdApiClient.GetAuthToken())

        ZooIdApiClient.SetAuthToken("signed.jwt.token")
        assertEquals("signed.jwt.token", ZooIdApiClient.GetAuthToken())
        assertTrue(ZooIdApiClient.HasAdminCredentials())

        ZooIdApiClient.ClearSessionTokens()
        assertNull(ZooIdApiClient.GetAuthToken())
        assertFalse(ZooIdApiClient.HasAdminCredentials())
    }

    @Test
    fun testJsonEscapingAndAnimalRecordRoundTrip() {
        val originalRecord = AnimalRecord(
            animalId = "TR-16-ESC",
            name = "Sarıkız \"Özel\"",
            species = AnimalRecord.SPECIES_CAT,
            breed = "Tekir",
            healthStatus = AnimalRecord.HEALTHY,
            qualityScore = 0.94,
            registrationDate = "14.12.2026",
            barnName = "C:\\Veri\\Klasör",
            templateCount = 3,
            notes = "Birinci satır\nİkinci satır [tırnaklı: \"tamam\"]",
            localImagePath = "/storage/emulated/0/cat_01.jpg"
        )

        val serializedJson = originalRecord.ToJson()
        val restoredRecord = AnimalRecord.FromJson(serializedJson)

        assertEquals(originalRecord.animalId, restoredRecord.animalId)
        assertEquals(originalRecord.name, restoredRecord.name)
        assertEquals(originalRecord.species, restoredRecord.species)
        assertEquals(originalRecord.barnName, restoredRecord.barnName)
        assertEquals(originalRecord.notes, restoredRecord.notes)
        assertEquals(originalRecord.localImagePath, restoredRecord.localImagePath)
    }

    @Test
    fun testNestedReportsWithAdminRepliesAreNotTruncated() {
        val reportsJson = """
            {
                "success": true,
                "total": 2,
                "reports": [
                    {
                        "reportId": "rep_001",
                        "trackingNumber": "MUNI-2026-1001",
                        "species": "dog",
                        "province": "Bursa",
                        "district": "Nilüfer",
                        "neighborhood": "Görükle",
                        "latitude": 40.228,
                        "longitude": 28.836,
                        "healthStatus": "injured",
                        "notes": "İlk ihbar \"dikkat\"\nyeni satır",
                        "reporterName": "Ali Veli",
                        "reporterPhone": "0500 111 22 33",
                        "status": "dispatched",
                        "submittedAt": "14.12.2026 10:00",
                        "adminReplies": [
                            {
                                "replyId": "r_1",
                                "adminId": "admin_1",
                                "message": "Ekip yönlendirildi.",
                                "dispatchedUnit": "Birim-A",
                                "timestamp": "14.12.2026 10:05"
                            }
                        ]
                    },
                    {
                        "reportId": "rep_002",
                        "trackingNumber": "MUNI-2026-1002",
                        "species": "cat",
                        "province": "İstanbul",
                        "district": "Kadıköy",
                        "neighborhood": "Moda",
                        "latitude": 40.985,
                        "longitude": 29.025,
                        "healthStatus": "healthy",
                        "notes": "İkinci ihbar korunmalı",
                        "reporterName": "Ayşe",
                        "reporterPhone": "0500 444 55 66",
                        "status": "in_review",
                        "submittedAt": "14.12.2026 11:00",
                        "adminReplies": []
                    }
                ]
            }
        """.trimIndent()

        val parsed = ApiAdminCitizenReportsListResponse.FromJsonString(reportsJson)
        assertEquals(2, parsed.reports.size)
        assertEquals("rep_001", parsed.reports[0].reportId)
        assertEquals(1, parsed.reports[0].adminReplies.size)
        assertEquals("Birim-A", parsed.reports[0].adminReplies[0].dispatchedUnit)
        assertEquals("İlk ihbar \"dikkat\"\nyeni satır", parsed.reports[0].notes)
        assertEquals("rep_002", parsed.reports[1].reportId)
        assertEquals("cat", parsed.reports[1].species)
    }

    @Test
    fun testHierarchicalSearchAndAuditLogsParsing() {
        val searchJson = """
            {
                "matched": true,
                "matchedLevel": "district",
                "matchedLevelLabel": "2. İlçe Veritabanı",
                "matchScore": 0.785,
                "animalRecord": {
                    "animalId": "SK-16-009",
                    "name": "Pamuk",
                    "species": "cat",
                    "breed": "Van Kedisi",
                    "province": "Bursa",
                    "district": "Osmangazi",
                    "neighborhood": "Çekirge",
                    "isNeutered": true,
                    "vaccinationDate": "10.11.2026",
                    "territoryRadiusMeters": 120.0,
                    "municipalityTag": "OSM-99",
                    "notes": "Gerçek sunucu kaydı"
                },
                "steps": [
                    {
                        "level": "neighborhood",
                        "levelLabel": "1. Mahalle",
                        "checkedScope": "Bursa / Osmangazi / Çekirge",
                        "matched": false,
                        "candidatesChecked": 0,
                        "bestScore": 0.0
                    },
                    {
                        "level": "district",
                        "levelLabel": "2. İlçe",
                        "checkedScope": "Bursa / Osmangazi Geneli",
                        "matched": true,
                        "candidatesChecked": 4,
                        "bestScore": 0.785
                    }
                ],
                "promptMunicipalReport": false
            }
        """.trimIndent()

        val searchResp = ApiHierarchicalSearchResponse.FromJsonString(searchJson)
        assertTrue(searchResp.isMatched)
        assertEquals("SK-16-009", searchResp.animalId)
        assertEquals("Pamuk", searchResp.animalName)
        assertEquals("cat", searchResp.species)
        assertEquals(2, searchResp.steps.size)
        assertEquals(4, searchResp.steps[1].candidatesChecked)
        assertEquals(0.785, searchResp.steps[1].bestScore, 1e-4)

        val auditJson = """
            {
                "total": 1,
                "logs": [
                    {
                        "logId": 42,
                        "timestamp": "2026-12-14 15:00:00",
                        "actionType": "UPDATE",
                        "animalId": "TR-16-001",
                        "species": "cattle",
                        "operatorId": "vet_01",
                        "details": {"oldAnimalId": "TR-16-000", "newAnimalId": "TR-16-001"}
                    }
                ]
            }
        """.trimIndent()
        val auditResp = ApiAuditLogsResponse.FromJsonString(auditJson)
        assertEquals(1, auditResp.logs.size)
        assertEquals(42, auditResp.logs[0].id)
        assertTrue(auditResp.logs[0].detailsJson.contains("TR-16-000"))
    }

    @Test
    fun testApiIdentifyResponseParsingKnownMatch() {
        val jsonString = """
            {
                "match": "cattle_0042",
                "score": 0.885,
                "known": true,
                "species": "cattle",
                "threshold": 0.0106
            }
        """.trimIndent()

        val response = ApiIdentifyResponse.FromJsonString(jsonString)

        assertEquals("cattle_0042", response.match)
        assertEquals(0.885, response.score, 1e-4)
        assertTrue(response.isKnown)
        assertEquals("cattle", response.species)
        assertEquals(0.0106, response.threshold, 1e-4)
    }

    @Test
    fun testApiIdentifyResponseParsingUnknownRejection() {
        val jsonString = """
            {
                "match": null,
                "score": 0.0045,
                "known": false,
                "species": "cattle",
                "threshold": 0.0106
            }
        """.trimIndent()

        val response = ApiIdentifyResponse.FromJsonString(jsonString)

        assertNull(response.match)
        assertEquals(0.0045, response.score, 1e-4)
        assertFalse(response.isKnown)
        assertEquals("cattle", response.species)
    }

    @Test
    fun testApiVerifyResponseParsingGenuineAndImpostor() {
        val genuineJsonString = """
            {
                "same": true,
                "score": 0.92,
                "animalId": "TR_16_001",
                "species": "cattle",
                "threshold": 0.0106
            }
        """.trimIndent()

        val genuineResponse = ApiVerifyResponse.FromJsonString(genuineJsonString)
        assertTrue(genuineResponse.isSame)
        assertEquals(0.92, genuineResponse.score, 1e-4)
        assertEquals("TR_16_001", genuineResponse.animalId)

        val impostorJsonString = """
            {
                "same": false,
                "score": 0.003,
                "animalId": "TR_16_002",
                "species": "cattle",
                "threshold": 0.0106
            }
        """.trimIndent()

        val impostorResponse = ApiVerifyResponse.FromJsonString(impostorJsonString)
        assertFalse(impostorResponse.isSame)
        assertEquals(0.003, impostorResponse.score, 1e-4)
        assertEquals("TR_16_002", impostorResponse.animalId)
    }

    @Test
    fun testApiRegisterResponseParsing() {
        val jsonString = """
            {
                "registered": 3,
                "animalId": "TR_16_0042",
                "species": "cattle",
                "status": "success",
                "rejectionReasons": [],
                "statusMessage": "Kayıt başarılı."
            }
        """.trimIndent()

        val response = ApiRegisterResponse.FromJsonString(jsonString)
        assertEquals(3, response.registeredCount)
        assertEquals("TR_16_0042", response.animalId)
        assertEquals("cattle", response.species)
        assertEquals("success", response.status)
        assertTrue(response.rejectionReasons.isEmpty())
        assertEquals("Kayıt başarılı.", response.statusMessage)
    }

    @Test
    fun testApiQualityResponseParsing() {
        val passJson = """{"ok": true, "reasons": []}"""
        val passResponse = ApiQualityResponse.FromJsonString(passJson)
        assertTrue(passResponse.isOk)
        assertTrue(passResponse.reasons.isEmpty())

        val failJson = """{"ok": false, "reasons": ["Görüntü bulanık."]}"""
        val failResponse = ApiQualityResponse.FromJsonString(failJson)
        assertFalse(failResponse.isOk)
        assertEquals(1, failResponse.reasons.size)
        assertEquals("Görüntü bulanık.", failResponse.reasons[0])
    }

    @Test
    fun testNearbyInstitutionsAndPrivateFocusPointParsing() {
        val nearbyJson = """
            {
                "success": true,
                "totalCount": 2,
                "institutions": [
                    {
                        "institutionId": "FAC-MUNI-01",
                        "name": "Kadıköy Belediyesi Veteriner İşleri",
                        "institutionType": "municipality",
                        "priorityRank": 1,
                        "priorityBadge": "Belediye Öncelikli",
                        "province": "İstanbul",
                        "district": "Kadıköy",
                        "latitude": 40.991,
                        "longitude": 29.027,
                        "distanceKm": 1.25,
                        "phone": "02165550000"
                    },
                    {
                        "institutionId": "FAC-VET-02",
                        "name": "Moda Veteriner Kliniği",
                        "institutionType": "vet_clinic",
                        "priorityRank": 2,
                        "priorityBadge": "Veteriner Kliniği",
                        "province": "İstanbul",
                        "district": "Kadıköy",
                        "latitude": 40.985,
                        "longitude": 29.035,
                        "distanceKm": 0.85,
                        "phone": null
                    }
                ]
            }
        """.trimIndent()

        val nearbyResp = ApiNearbyInstitutionsResponse.FromJsonString(nearbyJson)
        assertTrue(nearbyResp.success)
        assertEquals(2, nearbyResp.totalCount)
        assertEquals("FAC-MUNI-01", nearbyResp.institutions[0].institutionId)
        assertEquals(1, nearbyResp.institutions[0].priorityRank)
        assertEquals("Belediye Öncelikli", nearbyResp.institutions[0].priorityBadge)
        assertEquals(1.25, nearbyResp.institutions[0].distanceKm, 1e-4)
        assertNull(nearbyResp.institutions[1].phone)

        val privatePointJson = """
            {
                "success": true,
                "totalCount": 1,
                "points": [
                    {
                        "id": "pnt_dyn_private1",
                        "title": "Yaralı Kedi Acil İhbarı",
                        "pointType": "report",
                        "latitude": 40.992,
                        "longitude": 29.028,
                        "animalCount": 1,
                        "species": "cat",
                        "province": "İstanbul",
                        "district": "Kadıköy",
                        "neighborhood": "Moda",
                        "status": "active",
                        "details": "Sadece belediyeye iletildi.",
                        "distanceKm": 0.42,
                        "visibility": "private_institution",
                        "targetFacilityId": "FAC-MUNI-01",
                        "targetInstitutionName": "Kadıköy Belediyesi Veteriner İşleri",
                        "createdByUserId": "usr_citizen_99"
                    }
                ]
            }
        """.trimIndent()

        val pointsResp = ApiMapFocusPointsResponse.FromJsonString(privatePointJson)
        assertEquals(1, pointsResp.points.size)
        val parsedPoint = pointsResp.points[0]
        assertEquals("private_institution", parsedPoint.visibility)
        assertEquals("FAC-MUNI-01", parsedPoint.targetFacilityId)
        assertEquals("Kadıköy Belediyesi Veteriner İşleri", parsedPoint.targetInstitutionName)
        assertEquals("usr_citizen_99", parsedPoint.createdByUserId)
    }

    @Test
    fun testNumericUserIdAndIndividualReportsContracts() {
        val numericId = ZooIdApiClient.GenerateNumericFallbackUserId("citizen@zooid.local")
        assertEquals(8, numericId.length)
        assertTrue(numericId.all { character -> character.isDigit() })

        val followedJson = """
            {
                "success": true,
                "totalCount": 1,
                "animals": [
                    {
                        "followId": "flw_123",
                        "animalId": "TR-34-100",
                        "species": "cattle",
                        "animalName": "Alaca",
                        "healthStatus": "sick",
                        "vaccinationStatus": "Şap tamam",
                        "notes": "Tedavi sürüyor",
                        "province": "İstanbul",
                        "district": "Kadıköy",
                        "hasRecentChange": true,
                        "followedAt": "2026-12-16 12:00:00"
                    }
                ]
            }
        """.trimIndent()
        val followedResp = ApiFollowedAnimalsResponse.FromJsonString(followedJson)
        assertEquals(1, followedResp.totalCount)
        assertEquals("Alaca", followedResp.animals[0].animalName)
        assertTrue(followedResp.animals[0].hasRecentChange)

        val notificationsJson = """
            {
                "success": true,
                "unreadCount": 1,
                "notifications": [
                    {
                        "notificationId": "ntf_001",
                        "userId": "$numericId",
                        "category": "animal_update",
                        "title": "Takip Edilen Hayvan Güncellendi",
                        "message": "Sağlık durumu sick oldu",
                        "relatedAnimalId": "TR-34-100",
                        "relatedPointId": null,
                        "isRead": false,
                        "createdAt": "2026-12-16 12:15:00"
                    }
                ]
            }
        """.trimIndent()
        val notificationsResp = ApiUserNotificationsResponse.FromJsonString(notificationsJson)
        assertEquals(1, notificationsResp.unreadCount)
        assertEquals("TR-34-100", notificationsResp.notifications[0].relatedAnimalId)
        assertFalse(notificationsResp.notifications[0].isRead)

        val myPointsJson = """
            {
                "success": true,
                "totalCount": 1,
                "items": [
                    {
                        "point": {
                            "id": "pnt_dyn_1",
                            "title": "Acil Yardım İhbarı",
                            "pointType": "report",
                            "latitude": 40.991,
                            "longitude": 29.027,
                            "animalCount": 1,
                            "species": "dog",
                            "province": "İstanbul",
                            "district": "Kadıköy",
                            "neighborhood": "Moda",
                            "status": "ekip_yonlendirildi",
                            "details": "Yaralı köpek",
                            "visibility": "public"
                        },
                        "replies": [
                            {
                                "replyId": "rpl_1",
                                "pointId": "pnt_dyn_1",
                                "responderUserId": "90123456",
                                "responderFacilityId": "FAC-MUNI-KDK",
                                "responderName": "Kadıköy Belediyesi",
                                "responderRole": "municipality",
                                "replyMessage": "Ekip yola çıktı.",
                                "statusUpdate": "ekip_yonlendirildi",
                                "createdAt": "2026-12-16 12:30:00"
                            }
                        ]
                    }
                ]
            }
        """.trimIndent()
        val myPointsResp = ApiMyMapPointsResponse.FromJsonString(myPointsJson)
        assertEquals(1, myPointsResp.totalCount)
        assertEquals(1, myPointsResp.items[0].replies.size)
        assertEquals("Kadıköy Belediyesi", myPointsResp.items[0].replies[0].responderName)

        val nearbyAnimalsJson = """
            {
                "success": true,
                "totalCount": 1,
                "radiusKm": 5.0,
                "animals": [
                    {
                        "animalId": "SK-34-09",
                        "species": "cat",
                        "name": "Pamuk",
                        "breed": "Tekir",
                        "healthStatus": "healthy",
                        "vaccinationStatus": "Kuduz",
                        "notes": "Moda sahilde",
                        "province": "İstanbul",
                        "district": "Kadıköy",
                        "latitude": 40.992,
                        "longitude": 29.028,
                        "distanceKm": 0.14,
                        "shotCount": 3,
                        "isFollowed": true
                    }
                ]
            }
        """.trimIndent()
        val nearbyAnimalsResp = ApiNearbyAnimalsResponse.FromJsonString(nearbyAnimalsJson)
        assertEquals(5.0, nearbyAnimalsResp.radiusKm, 1e-4)
        assertEquals("Pamuk", nearbyAnimalsResp.animals[0].name)
        assertTrue(nearbyAnimalsResp.animals[0].isFollowed)
    }

    @Test
    fun testFacilityLocationChangeAndNearbyAddressParsing() {
        val facilityJson = """
            {
                "success": true,
                "facilityId": "FAC-9001",
                "facilityName": "Kadıköy Veteriner Kliniği",
                "facilityType": "vet_clinic",
                "province": "İstanbul",
                "district": "Kadıköy",
                "latitude": 40.9912,
                "longitude": 29.0275,
                "address": "Moda Cad. No: 12",
                "isMapVisible": true,
                "hasPendingLocationChange": true,
                "pendingLocationRequest": {
                    "requestId": "loc_req_ab12cd34",
                    "facilityId": "FAC-9001",
                    "requesterUserId": "9001",
                    "facilityName": "Kadıköy Veteriner Kliniği",
                    "currentProvince": "İstanbul",
                    "currentDistrict": "Kadıköy",
                    "currentAddress": "Moda Cad. No: 12",
                    "currentLatitude": 40.9912,
                    "currentLongitude": 29.0275,
                    "requestedProvince": "İstanbul",
                    "requestedDistrict": "Beşiktaş",
                    "requestedAddress": "Ihlamurdere Cad. No: 45",
                    "requestedLatitude": 41.0442,
                    "requestedLongitude": 29.0056,
                    "changeReason": "Yeni bina",
                    "status": "pending_admin_approval",
                    "adminResponseNote": "",
                    "submittedAt": "20.12.2026 11:00"
                },
                "message": "OK"
            }
        """.trimIndent()
        val facilityResp = ApiFacilityInfoResponse.FromJsonString(facilityJson)
        assertEquals(40.9912, facilityResp.latitude ?: 0.0, 1e-4)
        assertTrue(facilityResp.hasPendingLocationChange)
        assertEquals("Beşiktaş", facilityResp.pendingLocationRequest?.requestedDistrict)

        val statsJson = """
            {
                "managerApplications": {"total": 2, "pending": 1, "approved": 1, "rejected": 0},
                "citizenReports": {"total": 3, "pending": 1, "dispatched": 1, "resolved": 1},
                "locationChangeRequests": {"total": 4, "pending": 2, "approved": 1, "rejected": 1},
                "security": {"rbacStatus": "enforced", "auditLogsActive": true, "xssSanitization": "enabled"}
            }
        """.trimIndent()
        val statsResp = ApiAdminStatsResponse.FromJsonString(statsJson)
        assertEquals(2, statsResp.locationChangeRequestsPending)
        assertEquals(4, statsResp.locationChangeRequestsTotal)

        val nearbyJson = """
            {
                "success": true,
                "totalCount": 1,
                "institutions": [
                    {
                        "institutionId": "FAC-9001",
                        "name": "Kadıköy Veteriner Kliniği",
                        "institutionType": "vet_clinic",
                        "priorityRank": 2,
                        "priorityBadge": "Veteriner Kliniği",
                        "province": "İstanbul",
                        "district": "Kadıköy",
                        "latitude": 40.9912,
                        "longitude": 29.0275,
                        "distanceKm": 0.4,
                        "address": "Moda Cad. No: 12"
                    }
                ]
            }
        """.trimIndent()
        val nearbyResp = ApiNearbyInstitutionsResponse.FromJsonString(nearbyJson)
        assertEquals("Moda Cad. No: 12", nearbyResp.institutions[0].address)
    }
}
