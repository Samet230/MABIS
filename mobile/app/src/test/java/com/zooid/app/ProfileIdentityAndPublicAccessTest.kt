package com.zooid.app

import com.zooid.app.data.api.ApiAnimalPublicProfile
import com.zooid.app.data.api.ApiMapFocusPoint
import com.zooid.app.data.api.ApiNearbyAnimalItem
import com.zooid.app.data.api.SimpleJsonParser
import com.zooid.app.ui.components.IsRemoteAnimalImagePath
import com.zooid.app.ui.components.home.BuildScopedAvatarFileName
import com.zooid.app.ui.components.home.FormatPureNumericUserId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ProfileIdentityAndPublicAccessTest {

    @Test
    fun FormatPureNumericUserId_stripsPrefixesAndPreservesDigits() {
        assertEquals("97619599", FormatPureNumericUserId("97619599"))
        assertEquals("97619599", FormatPureNumericUserId("#97619599"))
        assertEquals("10492801", FormatPureNumericUserId("usr_10492801"))
        assertEquals("28507729", FormatPureNumericUserId("FAC-28507729"))
    }

    @Test
    fun FormatPureNumericUserId_convertsLegacyAlphaIdToDeterministic8Digits() {
        val firstPass = FormatPureNumericUserId("usr_legacy_abc", "user@test.local")
        val secondPass = FormatPureNumericUserId("usr_legacy_abc", "user@test.local")
        assertEquals(firstPass, secondPass)
        assertEquals(8, firstPass.length)
        assertTrue(firstPass.all { it.isDigit() })
    }

    @Test
    fun BuildScopedAvatarFileName_isolatesAccountsAndBlocksGuest() {
        assertNull(BuildScopedAvatarFileName("user_avatar", "97619599", "samet1@gmail.com", isGuestMode = true))
        val userOne = BuildScopedAvatarFileName("user_avatar", "77764226", "ayse@mabis.local", isGuestMode = false)
        val userTwo = BuildScopedAvatarFileName("user_avatar", "35883762", "mehmet@mabis.local", isGuestMode = false)
        assertEquals("avatars/user_avatar_77764226.jpg", userOne)
        assertEquals("avatars/user_avatar_35883762.jpg", userTwo)
        assertTrue(userOne != userTwo)
    }

    @Test
    fun IsRemoteAnimalImagePath_recognizesAnimalsAndMapPaths() {
        assertTrue(IsRemoteAnimalImagePath("/animals/TR-23-HB-SGR-001/photos/photo_0.jpg"))
        assertTrue(IsRemoteAnimalImagePath("/map/uploads/mp_123456abcdef.jpg"))
        assertTrue(IsRemoteAnimalImagePath("https://example.com/a.jpg"))
        assertFalse(IsRemoteAnimalImagePath("/data/user/0/com.zooid.app/files/photo.jpg"))
    }

    @Test
    fun ParsePublicProfileAndLinkedMapPoint_extractsPhotosAndContact() {
        val publicJson = """
            {
              "success": true,
              "animalId": "TR-23-HB-SGR-001",
              "species": "cattle",
              "name": "Sarikiz",
              "breed": "Simental",
              "photoUrls": [
                "/animals/TR-23-HB-SGR-001/photos/photo_0.jpg",
                "/animals/TR-23-HB-SGR-001/photos/photo_1.jpg",
                "/animals/TR-23-HB-SGR-001/photos/photo_2.jpg"
              ],
              "ownerUserId": "28507729",
              "contactName": "Dr. Deniz Aydin",
              "contactPhone": "0424 249 30 40",
              "contactEmail": "biyometri.merkez.elazig@mabis.local",
              "shotCount": 3
            }
        """.trimIndent()

        val profile = ApiAnimalPublicProfile.FromJsonString(publicJson)
        assertEquals("TR-23-HB-SGR-001", profile.animalId)
        assertEquals(3, profile.photoUrls.size)
        assertEquals("0424 249 30 40", profile.contactPhone)
        assertEquals("28507729", profile.ownerUserId)

        val mapPointJson = """
            {
              "id": "pnt_test_1",
              "title": "Kayip: Sarikiz",
              "pointType": "report",
              "latitude": 38.68,
              "longitude": 39.19,
              "animalCount": 1,
              "species": "cattle",
              "province": "Elazig",
              "district": "Merkez",
              "neighborhood": "Universite",
              "status": "active",
              "details": "Detay",
              "linkedAnimalId": "TR-23-HB-SGR-001",
              "linkedAnimalSnapshot": {
                "animalId": "TR-23-HB-SGR-001",
                "species": "cattle",
                "contactPhone": "0424 249 30 40",
                "photoUrls": ["/animals/TR-23-HB-SGR-001/photos/photo_0.jpg"]
              }
            }
        """.trimIndent()
        val mapPoint = ApiMapFocusPoint.FromJsonString(mapPointJson)
        assertEquals("TR-23-HB-SGR-001", mapPoint.linkedAnimalId)
        assertNotNull(mapPoint.linkedAnimalSnapshot)
        assertEquals("0424 249 30 40", mapPoint.linkedAnimalSnapshot?.contactPhone)

        val nearbyItem = ApiNearbyAnimalItem.FromParser(
            SimpleJsonParser(
                """
                {"animalId":"TR-23-HB-SGR-001","species":"cattle","photoUrls":["/animals/TR-23-HB-SGR-001/photos/photo_0.jpg"],"contactPhone":"0424 249 30 40","contactName":"Dr. Deniz"}
                """.trimIndent()
            )
        )
        assertEquals(1, nearbyItem.photoUrls.size)
        assertEquals("0424 249 30 40", nearbyItem.contactPhone)
    }
}
