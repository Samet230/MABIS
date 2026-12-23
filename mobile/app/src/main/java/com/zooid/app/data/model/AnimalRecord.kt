package com.zooid.app.data.model

import com.zooid.app.data.api.JsonCodec
import com.zooid.app.data.api.SimpleJsonParser
import java.util.UUID

/**
 * Hayvan pasaportu kalıcı tedavi / hastalık kaydı.
 */
data class AnimalTreatmentEntry(
    val id: String = UUID.randomUUID().toString(),
    val title: String,
    val status: String,
    val date: String,
    val note: String = ""
) {
    fun ToMap(): Map<String, Any?> = linkedMapOf(
        "id" to id,
        "title" to title,
        "status" to status,
        "date" to date,
        "note" to note
    )

    companion object {
        fun FromParser(parser: SimpleJsonParser): AnimalTreatmentEntry = AnimalTreatmentEntry(
            id = parser.GetString("id", UUID.randomUUID().toString()),
            title = parser.GetString("title"),
            status = parser.GetString("status", "Tedavi"),
            date = parser.GetString("date"),
            note = parser.GetString("note")
        )
    }
}

/**
 * Hayvan pasaportu kalıcı aşı kaydı.
 */
data class AnimalVaccineEntry(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val date: String,
    val doseOrStatus: String,
    val vet: String = ""
) {
    fun ToMap(): Map<String, Any?> = linkedMapOf(
        "id" to id,
        "name" to name,
        "date" to date,
        "doseOrStatus" to doseOrStatus,
        "vet" to vet
    )

    companion object {
        fun FromParser(parser: SimpleJsonParser): AnimalVaccineEntry = AnimalVaccineEntry(
            id = parser.GetString("id", UUID.randomUUID().toString()),
            name = parser.GetString("name"),
            date = parser.GetString("date"),
            doseOrStatus = parser.GetString("doseOrStatus"),
            vet = parser.GetString("vet")
        )
    }
}

/**
 * Hayvan pasaportu kalıcı belge kaydı.
 */
data class AnimalDocumentEntry(
    val id: String = UUID.randomUUID().toString(),
    val title: String,
    val info: String,
    val action: String = "Paylaş"
) {
    fun ToMap(): Map<String, Any?> = linkedMapOf(
        "id" to id,
        "title" to title,
        "info" to info,
        "action" to action
    )

    companion object {
        fun FromParser(parser: SimpleJsonParser): AnimalDocumentEntry = AnimalDocumentEntry(
            id = parser.GetString("id", UUID.randomUUID().toString()),
            title = parser.GetString("title"),
            info = parser.GetString("info"),
            action = parser.GetString("action", "Paylaş")
        )
    }
}

/**
 * Hayvan pasaportu kalıcı kronolojik olay kaydı.
 */
data class AnimalHistoryEntry(
    val id: String = UUID.randomUUID().toString(),
    val date: String,
    val description: String,
    val category: String
) {
    fun ToMap(): Map<String, Any?> = linkedMapOf(
        "id" to id,
        "date" to date,
        "description" to description,
        "category" to category
    )

    companion object {
        fun FromParser(parser: SimpleJsonParser): AnimalHistoryEntry = AnimalHistoryEntry(
            id = parser.GetString("id", UUID.randomUUID().toString()),
            date = parser.GetString("date"),
            description = parser.GetString("description"),
            category = parser.GetString("category", "Kayıt")
        )
    }
}

/**
 * Biyometrik Hayvan Pasaportu ve Kimlik Kayıt Modeli (FR-07, FR-10, FR-15).
 * Tüm ek alanlar opsiyonel olup önceki sürüm JSON kayıtlarıyla geriye uyumludur.
 */
data class AnimalRecord(
    val animalId: String,
    val name: String,
    val species: String, // "cattle", "dog", "cat"
    val breed: String,
    val healthStatus: String = HEALTHY, // "healthy", "sick", "lost", "quarantine"
    val qualityScore: Double = DEFAULT_QUALITY_SCORE,
    val registrationDate: String,
    val barnName: String = DEFAULT_BARN_NAME,
    val templateCount: Int = DEFAULT_TEMPLATE_COUNT,
    val notes: String = "",
    val localImagePath: String? = null,
    // Yapısal kimlik ve fiziksel bilgiler
    val gender: String = "",
    val age: String = "",
    val birthDate: String = "",
    val weight: String = "",
    val coatColor: String = "",
    val neuteredStatus: String = "", // "yes", "no", ""
    val ownershipType: String = "", // "owned", "stray", ""
    val microchipOrTag: String = "",
    val lastSeenLocation: String = "",
    // Gerçek iletişim ve sorumlu bilgileri
    val contactName: String = "",
    val contactPhone: String = "",
    val contactEmail: String = "",
    val assignedVet: String = "",
    // Kalıcı alt listeler (sıfır mock başlangıç)
    val treatments: List<AnimalTreatmentEntry> = emptyList(),
    val vaccines: List<AnimalVaccineEntry> = emptyList(),
    val documents: List<AnimalDocumentEntry> = emptyList(),
    val historyEvents: List<AnimalHistoryEntry> = emptyList(),
    val photoPaths: List<String> = emptyList()
) {
    /**
     * Sunucuda PUT /animals/{animal_id} çağrısında gönderilecek yapısal metadata sözlüğünü üretir.
     */
    fun ToBackendMetadataUpdates(): Map<String, Any?> = linkedMapOf(
        "name" to name,
        "breed" to breed,
        "healthStatus" to healthStatus,
        "barnName" to barnName,
        "registrationDate" to registrationDate,
        "notes" to notes,
        "gender" to gender,
        "age" to age,
        "birthDate" to birthDate,
        "weight" to weight,
        "coatColor" to coatColor,
        "neuteredStatus" to neuteredStatus,
        "ownershipType" to ownershipType,
        "microchipOrTag" to microchipOrTag,
        "lastSeenLocation" to lastSeenLocation,
        "contactName" to contactName,
        "contactPhone" to contactPhone,
        "contactEmail" to contactEmail,
        "assignedVet" to assignedVet,
        "vaccinations" to vaccines.joinToString(", ") { entry -> entry.name }
    )

    companion object {
        const val HEALTHY: String = "healthy"
        const val SICK: String = "sick"
        const val LOST: String = "lost"
        const val QUARANTINE: String = "quarantine"

        const val SPECIES_CATTLE: String = "cattle"
        const val SPECIES_DOG: String = "dog"
        const val SPECIES_CAT: String = "cat"

        const val DEFAULT_QUALITY_SCORE: Double = 0.95
        const val DEFAULT_BARN_NAME: String = ""
        const val DEFAULT_TEMPLATE_COUNT: Int = 3

        /**
         * JSON metninden geriye uyumlu AnimalRecord nesnesi oluşturur.
         */
        fun FromJson(jsonString: String): AnimalRecord {
            val parser = SimpleJsonParser(jsonString)
            val parsedPhotoPaths = parser.GetStringList("photoPaths")
            val parsedLocalPath = parser.GetStringOrNull("localImagePath")
            val combinedPhotos = if (parsedPhotoPaths.isNotEmpty()) {
                parsedPhotoPaths
            } else if (!parsedLocalPath.isNullOrBlank()) {
                listOf(parsedLocalPath)
            } else {
                emptyList()
            }

            return AnimalRecord(
                animalId = parser.GetString("animalId"),
                name = parser.GetString("name"),
                species = parser.GetString("species", SPECIES_CATTLE),
                breed = parser.GetString("breed"),
                healthStatus = parser.GetString("healthStatus", HEALTHY),
                qualityScore = parser.GetDouble("qualityScore", DEFAULT_QUALITY_SCORE),
                registrationDate = parser.GetString("registrationDate"),
                barnName = parser.GetString("barnName", DEFAULT_BARN_NAME),
                templateCount = parser.GetInt("templateCount", DEFAULT_TEMPLATE_COUNT),
                notes = parser.GetString("notes"),
                localImagePath = parsedLocalPath ?: combinedPhotos.firstOrNull(),
                gender = parser.GetString("gender"),
                age = parser.GetString("age"),
                birthDate = parser.GetString("birthDate"),
                weight = parser.GetString("weight"),
                coatColor = parser.GetString("coatColor"),
                neuteredStatus = parser.GetString("neuteredStatus"),
                ownershipType = parser.GetString("ownershipType"),
                microchipOrTag = parser.GetString("microchipOrTag"),
                lastSeenLocation = parser.GetString("lastSeenLocation"),
                contactName = parser.GetString("contactName"),
                contactPhone = parser.GetString("contactPhone"),
                contactEmail = parser.GetString("contactEmail"),
                assignedVet = parser.GetString("assignedVet"),
                treatments = parser.GetChildParserList("treatments").map(AnimalTreatmentEntry::FromParser),
                vaccines = parser.GetChildParserList("vaccines").map(AnimalVaccineEntry::FromParser),
                documents = parser.GetChildParserList("documents").map(AnimalDocumentEntry::FromParser),
                historyEvents = parser.GetChildParserList("historyEvents").map(AnimalHistoryEntry::FromParser),
                photoPaths = combinedPhotos
            )
        }
    }

    /**
     * Nesneyi güvenli kaçış karakterleriyle JSON metnine dönüştürür.
     */
    fun ToJson(): String {
        return JsonCodec.BuildObject(
            "animalId" to animalId,
            "name" to name,
            "species" to species,
            "breed" to breed,
            "healthStatus" to healthStatus,
            "qualityScore" to qualityScore,
            "registrationDate" to registrationDate,
            "barnName" to barnName,
            "templateCount" to templateCount,
            "notes" to notes,
            "localImagePath" to (localImagePath ?: photoPaths.firstOrNull()),
            "gender" to gender,
            "age" to age,
            "birthDate" to birthDate,
            "weight" to weight,
            "coatColor" to coatColor,
            "neuteredStatus" to neuteredStatus,
            "ownershipType" to ownershipType,
            "microchipOrTag" to microchipOrTag,
            "lastSeenLocation" to lastSeenLocation,
            "contactName" to contactName,
            "contactPhone" to contactPhone,
            "contactEmail" to contactEmail,
            "assignedVet" to assignedVet,
            "treatments" to treatments.map(AnimalTreatmentEntry::ToMap),
            "vaccines" to vaccines.map(AnimalVaccineEntry::ToMap),
            "documents" to documents.map(AnimalDocumentEntry::ToMap),
            "historyEvents" to historyEvents.map(AnimalHistoryEntry::ToMap),
            "photoPaths" to photoPaths
        )
    }
}
