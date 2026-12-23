package com.zooid.app.data.model

import com.zooid.app.R
import com.zooid.app.data.api.ZooIdApiClient
import com.zooid.app.screens.IsRegisterStatusSuccessful
import com.zooid.app.ui.components.ResolveSpeciesPlaceholderIconRes
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AnimalRecordAndPassportTest {

    @Test
    fun LegacyJsonDeserializesCleanlyWithEmptyMockFreeDefaults() {
        val legacyJson = """
            {"animalId":"CAT_01","name":"Pamuk","species":"cat","breed":"Tekir","healthStatus":"healthy","qualityScore":0.95,"registrationDate":"20.12.2026","barnName":"","templateCount":3,"notes":""}
        """.trimIndent()

        val record = AnimalRecord.FromJson(legacyJson)
        assertEquals("CAT_01", record.animalId)
        assertEquals("cat", record.species)
        assertEquals("", record.gender)
        assertEquals("", record.contactPhone)
        assertTrue(record.treatments.isEmpty())
        assertTrue(record.vaccines.isEmpty())
        assertTrue(record.documents.isEmpty())
        assertTrue(record.historyEvents.isEmpty())
        assertTrue(record.photoPaths.isEmpty())
    }

    @Test
    fun FullJsonRoundTripPreservesContactAndSubLists() {
        val original = AnimalRecord(
            animalId = "CAT_99",
            name = "Minnoş",
            species = AnimalRecord.SPECIES_CAT,
            breed = "Tekir",
            healthStatus = AnimalRecord.SICK,
            qualityScore = 0.94,
            registrationDate = "20.12.2026 12:30",
            barnName = "Çaydaçıra Mah.",
            templateCount = 3,
            notes = "Göz kontrolü yapıldı.",
            localImagePath = "/files/animal_photos/CAT_99_0.jpg",
            gender = "Dişi",
            age = "1 yaş",
            birthDate = "15.05.2025",
            weight = "3.4 kg",
            coatColor = "Sarman",
            neuteredStatus = "yes",
            ownershipType = "owned",
            microchipOrTag = "900123456",
            lastSeenLocation = "Elazığ Merkez",
            contactName = "Ayşe Demir",
            contactPhone = "0532 411 23 01",
            contactEmail = "ayse.demir@mabis.local",
            assignedVet = "Harput Patiler Veteriner Kliniği",
            treatments = listOf(AnimalTreatmentEntry(id = "t1", title = "Konjonktivit", status = "Tedavi", date = "20.12.2026", note = "Damla")),
            vaccines = listOf(AnimalVaccineEntry(id = "v1", name = "Kuduz", date = "01.10.2026", doseOrStatus = "Tamamlandı", vet = "Dr. Emre Kaya")),
            documents = listOf(AnimalDocumentEntry(id = "d1", title = "Aşı Karnesi", info = "01.10.2026")),
            historyEvents = listOf(AnimalHistoryEntry(id = "h1", date = "20.12.2026 12:30", description = "İlk kayıt oluşturuldu.", category = "Kayıt")),
            photoPaths = listOf("/files/animal_photos/CAT_99_0.jpg", "/files/animal_photos/CAT_99_1.jpg")
        )

        val restored = AnimalRecord.FromJson(original.ToJson())
        assertEquals(original.gender, restored.gender)
        assertEquals(original.contactName, restored.contactName)
        assertEquals(original.contactPhone, restored.contactPhone)
        assertEquals(original.contactEmail, restored.contactEmail)
        assertEquals(original.assignedVet, restored.assignedVet)
        assertEquals(1, restored.treatments.size)
        assertEquals("Konjonktivit", restored.treatments.first().title)
        assertEquals(1, restored.vaccines.size)
        assertEquals("Kuduz", restored.vaccines.first().name)
        assertEquals(1, restored.documents.size)
        assertEquals(1, restored.historyEvents.size)
        assertEquals(2, restored.photoPaths.size)
    }

    @Test
    fun RegisterStatusHelperTreatsOnlineAndOfflineSavedAsSuccess() {
        assertTrue(IsRegisterStatusSuccessful("success", 3))
        assertTrue(IsRegisterStatusSuccessful("registered", 2))
        assertTrue(IsRegisterStatusSuccessful("offline_saved", 1))
        assertFalse(IsRegisterStatusSuccessful("failed", 3))
        assertFalse(IsRegisterStatusSuccessful("success", 0))
    }

    @Test
    fun SpeciesPlaceholderIconMatchesActualSpecies() {
        assertEquals(R.drawable.ic_ui_cat, ResolveSpeciesPlaceholderIconRes("cat"))
        assertEquals(R.drawable.ic_ui_dog, ResolveSpeciesPlaceholderIconRes("dog"))
        assertEquals(R.drawable.ic_ui_cattle, ResolveSpeciesPlaceholderIconRes("cattle"))
    }

    @Test
    fun ApiClientIncludesCurrentLanCandidateAndResolvesRelativeMedia() {
        assertTrue(ZooIdApiClient.CANDIDATE_BASE_URLS.contains("http://10.93.130.188:8000"))
        val client = ZooIdApiClient(baseUrl = "http://10.93.130.188:8000")
        assertEquals(
            "http://10.93.130.188:8000/map/uploads/mp_123456abcdef.jpg",
            client.ResolveMediaUrl("/map/uploads/mp_123456abcdef.jpg")
        )
    }
}
