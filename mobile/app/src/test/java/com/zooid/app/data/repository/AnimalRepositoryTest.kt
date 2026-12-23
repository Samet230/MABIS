package com.zooid.app.data.repository

import com.zooid.app.data.model.AnimalRecord
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/**
 * AnimalRepository Birim Testleri.
 *
 * Temiz başlangıç (sahte kayıt yok), tür izolasyonu (büyükbaşta köpek/kedi listelenmemesi),
 * canlı arama, kayıt ekleme ve durum güncellemelerini test eder.
 */
class AnimalRepositoryTest {

    private lateinit var repository: AnimalRepository

    @Before
    fun SetUp() {
        repository = AnimalRepository(context = null)
    }

    private fun SeedSampleRecords() {
        repository.RegisterAnimal(
            AnimalRecord(
                animalId = "TR-06-104928",
                name = "Kınalı",
                species = AnimalRecord.SPECIES_CATTLE,
                breed = "Süt Sığırı",
                healthStatus = AnimalRecord.HEALTHY,
                registrationDate = "14.12.2026 09:00"
            )
        )
        repository.RegisterAnimal(
            AnimalRecord(
                animalId = "TR-35-658221",
                name = "Karakız",
                species = AnimalRecord.SPECIES_CATTLE,
                breed = "Holstein",
                healthStatus = AnimalRecord.HEALTHY,
                registrationDate = "14.12.2026 09:05"
            )
        )
        repository.RegisterAnimal(
            AnimalRecord(
                animalId = "SK-DOG-881",
                name = "Karabaş",
                species = AnimalRecord.SPECIES_DOG,
                breed = "Sokak Melezi",
                healthStatus = AnimalRecord.HEALTHY,
                registrationDate = "14.12.2026 09:10"
            )
        )
        repository.RegisterAnimal(
            AnimalRecord(
                animalId = "SK-CAT-102",
                name = "Pamuk",
                species = AnimalRecord.SPECIES_CAT,
                breed = "Tekir",
                healthStatus = AnimalRecord.HEALTHY,
                registrationDate = "14.12.2026 09:15"
            )
        )
    }

    @Test
    fun TestInitialRepositoryStartsCleanWithoutMockData() {
        val initialRecords = repository.GetFilteredAnimals(targetSpecies = "both")
        assertTrue("Yeni hesap deposu sahte kayıtlar olmadan boş başlamalıdır", initialRecords.isEmpty())
    }

    @Test
    fun TestInitialSeedDataContainsBothCattleAndStray() {
        SeedSampleRecords()
        val allRecords = repository.GetFilteredAnimals(targetSpecies = "both")
        assertEquals(4, allRecords.size)
        assertTrue("En az bir sığır kaydı bulunmalıdır", allRecords.any { it.species == AnimalRecord.SPECIES_CATTLE })
        assertTrue("En az bir sokak hayvanı kaydı bulunmalıdır", allRecords.any { it.species == AnimalRecord.SPECIES_DOG })
        assertTrue("Kedi kaydı bulunmalıdır", allRecords.any { it.species == AnimalRecord.SPECIES_CAT })
    }

    @Test
    fun TestSpeciesIsolationForCattleNeverReturnsDogsOrCats() {
        SeedSampleRecords()
        val cattleRecords = repository.GetFilteredAnimals(targetSpecies = AnimalRecord.SPECIES_CATTLE)
        assertTrue("Sığır listesi boş olmamalıdır", cattleRecords.isNotEmpty())

        for (animal in cattleRecords) {
            assertEquals("Büyükbaş modunda yalnızca sığır olmalıdır", AnimalRecord.SPECIES_CATTLE, animal.species)
            assertFalse("Köpek listelenmemelidir", animal.animalId.contains("DOG"))
            assertFalse("Kedi listelenmemelidir", animal.animalId.contains("CAT"))
        }
    }

    @Test
    fun TestSpeciesIsolationForStrayNeverReturnsCattle() {
        SeedSampleRecords()
        val strayRecords = repository.GetFilteredAnimals(targetSpecies = "stray")
        assertTrue("Sokak hayvanları listesi boş olmamalıdır", strayRecords.isNotEmpty())

        for (animal in strayRecords) {
            assertTrue(
                "Sokak modunda yalnızca köpek veya kedi bulunmalıdır",
                animal.species == AnimalRecord.SPECIES_DOG || animal.species == AnimalRecord.SPECIES_CAT
            )
            assertFalse("Sığır listelenmemelidir", animal.species == AnimalRecord.SPECIES_CATTLE)
        }
    }

    @Test
    fun TestSearchQueryFiltersByEarTagOrName() {
        SeedSampleRecords()
        val results = repository.GetFilteredAnimals(targetSpecies = AnimalRecord.SPECIES_CATTLE, searchQuery = "104928")
        assertEquals(1, results.size)
        assertEquals("TR-06-104928", results.first().animalId)

        val breedResults = repository.GetFilteredAnimals(targetSpecies = AnimalRecord.SPECIES_CATTLE, searchQuery = "Süt Sığırı")
        assertTrue(breedResults.isNotEmpty())
        assertTrue(breedResults.any { it.animalId == "TR-06-104928" })

        val nonExistent = repository.GetFilteredAnimals(targetSpecies = AnimalRecord.SPECIES_CATTLE, searchQuery = "BilinmeyenHayvan999")
        assertTrue(nonExistent.isEmpty())
    }

    @Test
    fun TestRegisterNewAnimalSuccessfully() {
        val newCattle = AnimalRecord(
            animalId = "TR-99-99999",
            name = "Boğaç",
            species = AnimalRecord.SPECIES_CATTLE,
            breed = "Angus",
            healthStatus = AnimalRecord.HEALTHY,
            qualityScore = 0.98,
            registrationDate = "07.10.2026 17:00",
            barnName = "Özel Damızlık Çiftliği",
            templateCount = 3,
            notes = "Test amaçlı yeni kayıt"
        )

        val isRegistered = repository.RegisterAnimal(newCattle)
        assertTrue(isRegistered)

        val retrieved = repository.GetAnimalById("TR-99-99999")
        assertNotNull(retrieved)
        assertEquals("Boğaç", retrieved?.name)
        assertEquals("Angus", retrieved?.breed)

        val cattleList = repository.GetFilteredAnimals(targetSpecies = AnimalRecord.SPECIES_CATTLE)
        assertTrue(cattleList.any { it.animalId == "TR-99-99999" })
    }

    @Test
    fun TestUpdateHealthStatus() {
        SeedSampleRecords()
        val updated = repository.UpdateHealthStatus("TR-06-104928", AnimalRecord.QUARANTINE)
        assertTrue(updated)

        val animal = repository.GetAnimalById("TR-06-104928")
        assertEquals(AnimalRecord.QUARANTINE, animal?.healthStatus)
    }

    @Test
    fun TestDeleteAnimal() {
        SeedSampleRecords()
        val deleted = repository.DeleteAnimal("TR-35-658221")
        assertTrue(deleted)

        val animal = repository.GetAnimalById("TR-35-658221")
        assertNull(animal)
    }
}
