package com.zooid.app.ui.navigation

/**
 * ZooID mobil uygulama rota sabitleri.
 */
sealed class NavRoutes(val route: String) {
    object Welcome : NavRoutes("welcome")
    object Login : NavRoutes("login")
    object Register : NavRoutes("register")
    object ModeSelect : NavRoutes("mode_select")
    object Home : NavRoutes("home_screen")
    object StrayHome : NavRoutes("stray_home")
    object CameraCapture : NavRoutes("camera_capture")
    object ResultScreen : NavRoutes("result_screen")
    object ComponentGallery : NavRoutes("component_gallery")
    object AdminDashboard : NavRoutes("admin_dashboard")
}

