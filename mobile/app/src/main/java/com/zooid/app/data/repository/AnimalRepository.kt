package com.zooid.app.data.repository

import android.content.Context
import android.content.SharedPreferences
import com.zooid.app.data.model.AnimalRecord
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale

/**
 * Biyometrik Hayvan Pasaportları Deposu (Animal Repository).
 *
 * Tür bazlı dinamik filtreleme, gerçek zamanlı arama, durum güncelleme
 * ve kalıcı depolama işlevlerini tek sorumluluk prensibiyle yönetir.
 */
class AnimalRepository(
    private val context: Context? = null
) {
    companion object {
        private const val PREFS_NAME: String = "zooid_animal_records_prefs"
        private const val KEY_LEGACY_RECORDS_JSON: String = "saved_animal_records_json"
        private const val KEY_SCOPED_PREFIX: String = "account_animal_records_v2_"
        private const val DEFAULT_SCOPE_KEY: String = "default_local"
        private const val RECORD_SEPARATOR: String = "###RECORD_SEP###"

        @Volatile
        private var instance: AnimalRepository? = null

        fun GetInstance(context: Context? = null): AnimalRepository {
            return instance ?: synchronized(this) {
                instance ?: AnimalRepository(context?.applicationContext).also { instance = it }
            }
        }
    }

    private val sharedPreferences: SharedPreferences? = context?.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val internalAnimalsState = MutableStateFlow<List<AnimalRecord>>(emptyList())
    val animalsFlow: StateFlow<List<AnimalRecord>> = internalAnimalsState.asStateFlow()
    private var activeScopeKey: String = DEFAULT_SCOPE_KEY

    init {
        ClearLegacyMockRecords()
        LoadRecords()
    }

    /**
     * Önceki sürümden kalan sahte (mock) tohum kayıtlarını tek seferlik temizler.
     */
    private fun ClearLegacyMockRecords() {
        try {
            if (sharedPreferences?.contains(KEY_LEGACY_RECORDS_JSON) == true) {
                sharedPreferences.edit().remove(KEY_LEGACY_RECORDS_JSON).apply()
            }
        } catch (_: Exception) {
            // Temizlik hatası sessizce yutulur
        }
    }

    /**
     * Aktif hesap kimliğine (e-posta veya kullanıcı ID) göre izole depolama alanına geçer.
     * Yeni hesaplar her zaman 0 kayıt ile tertemiz başlar.
     */
    fun SetActiveAccountScope(accountIdentifier: String?) {
        val sanitizedKey = accountIdentifier
            ?.trim()
            ?.lowercase(Locale.ROOT)
            ?.replace(Regex("[^a-z0-9_@.-]"), "_")
            ?.ifBlank { DEFAULT_SCOPE_KEY }
            ?: DEFAULT_SCOPE_KEY

        if (sanitizedKey != activeScopeKey) {
            activeScopeKey = sanitizedKey
            LoadRecords()
        }
    }

    private fun GetActiveStorageKey(): String = "$KEY_SCOPED_PREFIX$activeScopeKey"

    /**
     * Aktif hesaba ait gerçek hayvan kayıtlarını kalıcı hafızadan yükler.
     * Boşsa sahte (mock) kayıt üretmez, temiz boş liste döner.
     */
    private fun LoadRecords() {
        val savedRawString = sharedPreferences?.getString(GetActiveStorageKey(), null)
        if (!savedRawString.isNullOrBlank()) {
            try {
                val parsedList = savedRawString.split(RECORD_SEPARATOR)
                    .filter { it.isNotBlank() }
                    .map { AnimalRecord.FromJson(it) }
                internalAnimalsState.value = parsedList
                return
            } catch (_: Exception) {
                // Bozuk kayıt durumunda temiz boş listeye dön
            }
        }
        internalAnimalsState.value = emptyList()
    }

    /**
     * Listeyi aktif hesaba özel kalıcı SharedPreferences deposuna yazar.
     */
    private fun PersistRecords(records: List<AnimalRecord>) {
        if (sharedPreferences == null) return
        try {
            val serializedString = records.joinToString(RECORD_SEPARATOR) { it.ToJson() }
            sharedPreferences.edit().putString(GetActiveStorageKey(), serializedString).apply()
        } catch (_: Exception) {
            // Yazma hatası sessizce yutulur
        }
    }

    /**
     * Yeni bir hayvan kaydını ekler veya varsa günceller.
     */
    fun RegisterAnimal(record: AnimalRecord): Boolean {
        val currentList = internalAnimalsState.value.toMutableList()
        val existingIndex = currentList.indexOfFirst { it.animalId.equals(record.animalId, ignoreCase = true) }
        if (existingIndex >= 0) {
            currentList[existingIndex] = record
        } else {
            currentList.add(0, record) // En başa ekle
        }
        internalAnimalsState.value = currentList
        PersistRecords(currentList)
        return true
    }

    /**
     * Hayvanın sağlık durumunu günceller.
     */
    fun UpdateHealthStatus(animalId: String, newStatus: String): Boolean {
        val currentList = internalAnimalsState.value.toMutableList()
        val index = currentList.indexOfFirst { it.animalId.equals(animalId, ignoreCase = true) }
        if (index >= 0) {
            val updated = currentList[index].copy(healthStatus = newStatus)
            currentList[index] = updated
            internalAnimalsState.value = currentList
            PersistRecords(currentList)
            return true
        }
        return false
    }

    /**
     * Belirtilen ID'ye sahip hayvanı döndürür.
     */
    fun GetAnimalById(animalId: String): AnimalRecord? {
        return internalAnimalsState.value.firstOrNull { it.animalId.equals(animalId, ignoreCase = true) }
    }

    /**
     * Hayvanı siler.
     */
    fun DeleteAnimal(animalId: String): Boolean {
        val currentList = internalAnimalsState.value.toMutableList()
        val removed = currentList.removeAll { it.animalId.equals(animalId, ignoreCase = true) }
        if (removed) {
            internalAnimalsState.value = currentList
            PersistRecords(currentList)
        }
        return removed
    }

    /**
     * Tür, arama terimi ve sağlık filtresine göre dinamik olarak filtrelenmiş liste döner.
     *
     * @param targetSpecies Aktif tür ("cattle", "dog", "cat", veya "both")
     * @param searchQuery Küpe No, İsim veya Irk arama metni
     * @param healthFilter "healthy", "sick", "lost", "quarantine" veya null (tümü)
     */
    fun GetFilteredAnimals(
        targetSpecies: String,
        searchQuery: String = "",
        healthFilter: String? = null
    ): List<AnimalRecord> {
        val allRecords = internalAnimalsState.value
        val cleanQuery = searchQuery.trim().lowercase(Locale.ROOT)

        return allRecords.filter { record ->
            // 1. Tür İzolasyonu: Sığır modunda asla köpek/kedi görünmez
            val matchesSpecies = when (targetSpecies.lowercase(Locale.ROOT)) {
                AnimalRecord.SPECIES_CATTLE -> record.species.equals(AnimalRecord.SPECIES_CATTLE, ignoreCase = true)
                "stray" -> record.species.equals(AnimalRecord.SPECIES_DOG, ignoreCase = true) ||
                        record.species.equals(AnimalRecord.SPECIES_CAT, ignoreCase = true)
                AnimalRecord.SPECIES_DOG -> record.species.equals(AnimalRecord.SPECIES_DOG, ignoreCase = true)
                AnimalRecord.SPECIES_CAT -> record.species.equals(AnimalRecord.SPECIES_CAT, ignoreCase = true)
                else -> true // "both" veya karma mod
            }

            // 2. Sağlık Durumu Filtresi
            val matchesHealth = if (healthFilter.isNullOrBlank() || healthFilter == "all") {
                true
            } else {
                record.healthStatus.equals(healthFilter, ignoreCase = true)
            }

            // 3. Arama Çubuğu Filtresi (Küpe No, İsim, Irk)
            val matchesQuery = if (cleanQuery.isEmpty()) {
                true
            } else {
                record.animalId.lowercase(Locale.ROOT).contains(cleanQuery) ||
                        record.name.lowercase(Locale.ROOT).contains(cleanQuery) ||
                        record.breed.lowercase(Locale.ROOT).contains(cleanQuery)
            }

            matchesSpecies && matchesHealth && matchesQuery
        }
    }
}
