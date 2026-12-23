package com.zooid.app.data.repository

import com.zooid.app.data.model.AnimalRecord
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Misafir Kullanıcı Geçici Oturum Veritabanı.
 *
 * Yalnızca bellekte (RAM) saklanır; disk, Room veya kalıcı depolamaya ASLA yazılmaz.
 * Uygulama kapatıldığında veya misafir oturumu sonlandırıldığında tüm veriler otomatik olarak silinir.
 */
object GuestSessionRepository {
    private val sessionAnimalsState = MutableStateFlow<List<AnimalRecord>>(emptyList())
    val sessionAnimalsFlow: StateFlow<List<AnimalRecord>> = sessionAnimalsState.asStateFlow()

    /**
     * Aktif oturumda kaydedilmiş tüm geçici hayvan kayıtlarını döndürür.
     */
    fun GetSessionAnimals(): List<AnimalRecord> {
        return sessionAnimalsState.value
    }

    /**
     * Oturuma yeni bir geçici hayvan kaydı ekler veya mevcut olanı günceller.
     */
    fun RegisterSessionAnimal(record: AnimalRecord) {
        val currentList = sessionAnimalsState.value.toMutableList()
        val existingIndex = currentList.indexOfFirst { it.animalId == record.animalId }
        if (existingIndex >= 0) {
            currentList[existingIndex] = record
        } else {
            currentList.add(0, record)
        }
        sessionAnimalsState.value = currentList
    }

    /**
     * Belirtilen kimliğe sahip geçici kaydı oturumdan siler.
     */
    fun RemoveSessionAnimal(animalId: String) {
        sessionAnimalsState.value = sessionAnimalsState.value.filterNot { it.animalId == animalId }
    }

    /**
     * Kimlik numarasına göre geçici oturum kaydını bulur.
     */
    fun GetSessionAnimalById(animalId: String): AnimalRecord? {
        return sessionAnimalsState.value.find { it.animalId == animalId }
    }

    /**
     * Oturumu temizler, tüm geçici kayıtları bellekten siler.
     */
    fun ClearSession() {
        sessionAnimalsState.value = emptyList()
    }
}
