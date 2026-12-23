package com.zooid.app.ui.components

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import com.zooid.app.ui.navigation.NavRoutes
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ComponentContractTest {

    @Test
    fun testStatusSeverityValues() {
        val expectedSeverities = listOf(
            StatusSeverity.Success,
            StatusSeverity.Warning,
            StatusSeverity.Error,
            StatusSeverity.Info,
            StatusSeverity.Neutral
        )
        assertEquals(5, StatusSeverity.values().size)
        assertTrue(StatusSeverity.values().toList().containsAll(expectedSeverities))
    }

    @Test
    fun testBottomNavItemProperties() {
        val navItem = BottomNavItem(
            route = "camera_preview",
            label = "Vizör",
            icon = Icons.Default.Home
        )
        assertEquals("camera_preview", navItem.route)
        assertEquals("Vizör", navItem.label)
        assertNotNull(navItem.icon)
    }

    @Test
    fun testNavRoutesDefinitions() {
        assertEquals("welcome", NavRoutes.Welcome.route)
        assertEquals("mode_select", NavRoutes.ModeSelect.route)
        assertEquals("camera_capture", NavRoutes.CameraCapture.route)
        assertEquals("result_screen", NavRoutes.ResultScreen.route)
        assertEquals("component_gallery", NavRoutes.ComponentGallery.route)
    }
}
