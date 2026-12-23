package com.zooid.app.data.preferences

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class UserPreferencesRepositoryTest {

    @Test
    fun testPreferencesConstants() {
        assertEquals("zooid_user_preferences", UserPreferencesRepository.PREFERENCES_NAME)
        assertEquals("cattle", UserPreferencesRepository.MODE_CATTLE)
        assertEquals("stray", UserPreferencesRepository.MODE_STRAY)
        assertEquals("both", UserPreferencesRepository.MODE_BOTH)
    }

    @Test
    fun testPreferencesKeys() {
        assertEquals("selected_mode", UserPreferencesRepository.KEY_SELECTED_MODE.name)
        assertEquals("onboarding_completed", UserPreferencesRepository.KEY_ONBOARDING_COMPLETED.name)
    }

    @Test
    fun testModeValidationContract() {
        val validModes = setOf(
            UserPreferencesRepository.MODE_CATTLE,
            UserPreferencesRepository.MODE_STRAY,
            UserPreferencesRepository.MODE_BOTH
        )
        assertTrue(validModes.contains("cattle"))
        assertTrue(validModes.contains("stray"))
        assertTrue(validModes.contains("both"))
    }
}
