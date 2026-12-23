package com.zooid.app.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import java.io.IOException

val Context.userPreferencesDataStore: DataStore<Preferences> by preferencesDataStore(
    name = UserPreferencesRepository.PREFERENCES_NAME
)

class UserPreferencesRepository(
    private val dataStore: DataStore<Preferences>
) {
    companion object {
        const val PREFERENCES_NAME: String = "zooid_user_preferences"
        const val MODE_CATTLE: String = "cattle"
        const val MODE_STRAY: String = "stray"
        const val MODE_BOTH: String = "both"

        val KEY_SELECTED_MODE = stringPreferencesKey("selected_mode")
        val KEY_ONBOARDING_COMPLETED = booleanPreferencesKey("onboarding_completed")
        val KEY_USER_TOKEN = stringPreferencesKey("user_token")
        val KEY_USER_ID = stringPreferencesKey("user_id")
        val KEY_USER_EMAIL = stringPreferencesKey("user_email")
        val KEY_USER_ROLE = stringPreferencesKey("user_role")
        val KEY_USER_BARN = stringPreferencesKey("user_barn")
        val KEY_USER_FULL_NAME = stringPreferencesKey("user_full_name")
        val KEY_KEEP_SESSION_ON_EXIT = booleanPreferencesKey("keep_session_on_exit")

        /**
         * Kullanıcı rolünün kurumsal (veteriner/çiftlik/belediye/yönetici) olup olmadığını döndürür.
         */
        fun IsCorporateRole(role: String?): Boolean {
            return when (role?.trim()?.lowercase()) {
                null, "", "user", "individual", "bireysel", "guest" -> false
                else -> true
            }
        }
    }

    val keepSessionOnExitFlow: Flow<Boolean> = dataStore.data
        .catch { exception ->
            if (exception is IOException) emit(emptyPreferences()) else throw exception
        }
        .map { preferences -> preferences[KEY_KEEP_SESSION_ON_EXIT] ?: true }

    val userTokenFlow: Flow<String?> = dataStore.data
        .catch { exception ->
            if (exception is IOException) emit(emptyPreferences()) else throw exception
        }
        .map { preferences -> preferences[KEY_USER_TOKEN] }

    val userIdFlow: Flow<String?> = dataStore.data
        .catch { exception ->
            if (exception is IOException) emit(emptyPreferences()) else throw exception
        }
        .map { preferences -> preferences[KEY_USER_ID] }

    val userEmailFlow: Flow<String?> = dataStore.data
        .catch { exception ->
            if (exception is IOException) emit(emptyPreferences()) else throw exception
        }
        .map { preferences -> preferences[KEY_USER_EMAIL] }

    val userRoleFlow: Flow<String?> = dataStore.data
        .catch { exception ->
            if (exception is IOException) emit(emptyPreferences()) else throw exception
        }
        .map { preferences -> preferences[KEY_USER_ROLE] }

    val userFullNameFlow: Flow<String?> = dataStore.data
        .catch { exception ->
            if (exception is IOException) emit(emptyPreferences()) else throw exception
        }
        .map { preferences -> preferences[KEY_USER_FULL_NAME] }

    val userBarnFlow: Flow<String> = dataStore.data
        .catch { exception ->
            if (exception is IOException) emit(emptyPreferences()) else throw exception
        }
        .map { preferences -> preferences[KEY_USER_BARN] ?: "" }

    suspend fun saveUserSession(
        token: String?,
        email: String,
        role: String,
        barnName: String,
        fullName: String = "",
        userId: String = ""
    ) {
        dataStore.edit { preferences ->
            if (token != null) preferences[KEY_USER_TOKEN] = token
            if (userId.isNotBlank()) {
                preferences[KEY_USER_ID] = userId
            } else {
                preferences.remove(KEY_USER_ID)
            }
            preferences[KEY_USER_EMAIL] = email
            preferences[KEY_USER_ROLE] = role
            preferences[KEY_USER_BARN] = barnName
            if (fullName.isNotBlank()) {
                preferences[KEY_USER_FULL_NAME] = fullName
            } else {
                preferences.remove(KEY_USER_FULL_NAME)
            }
            preferences[KEY_ONBOARDING_COMPLETED] = true
        }
    }

    suspend fun setKeepSessionOnExit(keepSession: Boolean) {
        dataStore.edit { preferences ->
            preferences[KEY_KEEP_SESSION_ON_EXIT] = keepSession
        }
    }

    suspend fun clearUserSession() {
        dataStore.edit { preferences ->
            preferences.remove(KEY_USER_TOKEN)
            preferences.remove(KEY_USER_ID)
            preferences.remove(KEY_USER_EMAIL)
            preferences.remove(KEY_USER_ROLE)
            preferences.remove(KEY_USER_BARN)
            preferences.remove(KEY_USER_FULL_NAME)
        }
    }


    val selectedModeFlow: Flow<String> = dataStore.data
        .catch { exception ->
            if (exception is IOException) {
                emit(emptyPreferences())
            } else {
                throw exception
            }
        }
        .map { preferences ->
            preferences[KEY_SELECTED_MODE] ?: MODE_CATTLE
        }

    val isOnboardingCompletedFlow: Flow<Boolean> = dataStore.data
        .catch { exception ->
            if (exception is IOException) {
                emit(emptyPreferences())
            } else {
                throw exception
            }
        }
        .map { preferences ->
            preferences[KEY_ONBOARDING_COMPLETED] ?: false
        }

    suspend fun saveSelectedMode(modeKey: String) {
        val validatedMode = when (modeKey.lowercase()) {
            MODE_STRAY -> MODE_STRAY
            MODE_BOTH -> MODE_BOTH
            else -> MODE_CATTLE
        }
        dataStore.edit { preferences ->
            preferences[KEY_SELECTED_MODE] = validatedMode
            preferences[KEY_ONBOARDING_COMPLETED] = true
        }
    }

    suspend fun setOnboardingCompleted(isCompleted: Boolean = true) {
        dataStore.edit { preferences ->
            preferences[KEY_ONBOARDING_COMPLETED] = isCompleted
        }
    }

    suspend fun clearPreferences() {
        dataStore.edit { preferences ->
            preferences.clear()
        }
    }
}
