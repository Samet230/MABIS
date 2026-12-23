package com.zooid.app

import android.app.Application
import com.zooid.app.data.preferences.UserPreferencesRepository
import com.zooid.app.data.preferences.userPreferencesDataStore

/**
 * ZooID (MABIS) Android Uygulama Sınıfı.
 */
class ZooIdApplication : Application() {
    companion object {
        @Volatile
        var hasCheckedColdStartSession: Boolean = false
    }

    lateinit var userPreferencesRepository: UserPreferencesRepository
        private set

    override fun onCreate() {
        super.onCreate()
        userPreferencesRepository = UserPreferencesRepository(userPreferencesDataStore)
    }
}
