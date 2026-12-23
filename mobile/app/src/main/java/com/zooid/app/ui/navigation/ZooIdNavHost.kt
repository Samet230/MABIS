package com.zooid.app.ui.navigation

import android.widget.Toast
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.zooid.app.ZooIdApplication
import com.zooid.app.data.api.ZooIdApiClient
import com.zooid.app.data.preferences.UserPreferencesRepository
import com.zooid.app.data.preferences.userPreferencesDataStore
import com.zooid.app.screens.HomeScreen
import com.zooid.app.screens.LoginScreen
import com.zooid.app.screens.ModeSelectScreen
import com.zooid.app.screens.RegisterScreen
import com.zooid.app.screens.WelcomeScreen
import kotlinx.coroutines.launch

private const val SESSION_LOADING_SENTINEL = "__SESSION_LOADING__"

@Composable
fun ZooIdNavHost(
    navController: NavHostController = rememberNavController()
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val preferencesRepository = remember {
        (context.applicationContext as? ZooIdApplication)?.userPreferencesRepository
            ?: UserPreferencesRepository(context.userPreferencesDataStore)
    }

    val userTokenState by preferencesRepository.userTokenFlow.collectAsState(initial = SESSION_LOADING_SENTINEL)
    val keepSessionOnExit by preferencesRepository.keepSessionOnExitFlow.collectAsState(initial = true)

    var currentOperationMode by remember { mutableStateOf("identify") }
    var currentSelectedModeKey by remember { mutableStateOf("cattle") }
    var currentSpecies by remember { mutableStateOf("cattle") }
    var currentTargetAnimalId by remember { mutableStateOf<String?>(null) }
    var lastCapturedImagePaths by remember { mutableStateOf<List<String>>(emptyList()) }
    var isGuestMode by remember { mutableStateOf(false) }
    var pendingSelectedModeKey by remember { mutableStateOf<String?>(null) }

    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route

    // Kayıtlı oturum belirtecini API istemcisiyle senkronize et; eski imzasız belirteçleri temizle
    LaunchedEffect(userTokenState) {
        if (userTokenState == SESSION_LOADING_SENTINEL) return@LaunchedEffect
        val tokenValue = userTokenState
        if (!tokenValue.isNullOrBlank() && tokenValue.startsWith("local_jwt_")) {
            ZooIdApiClient.ClearSessionTokens()
            preferencesRepository.clearUserSession()
        } else {
            ZooIdApiClient.SetAuthToken(tokenValue)
        }
    }

    // Çıkışta oturum kapatıldıysa arka plandan dönüşte Home/StrayHome üzerinde kalmamasını sağla
    LaunchedEffect(userTokenState, currentRoute, isGuestMode) {
        if (
            userTokenState == null &&
            !isGuestMode &&
            (currentRoute == NavRoutes.Home.route || currentRoute == NavRoutes.StrayHome.route)
        ) {
            navController.navigate(NavRoutes.Welcome.route) {
                popUpTo(0) { inclusive = true }
            }
        }
    }

    NavHost(
        navController = navController,
        startDestination = NavRoutes.Welcome.route
    ) {
        composable(NavRoutes.Welcome.route) {
            WelcomeScreen(
                onModeSelected = { selectedModeKey ->
                    currentSelectedModeKey = selectedModeKey
                    currentSpecies = if (selectedModeKey == "stray") "dog" else "cattle"
                    val hasActiveSession = !userTokenState.isNullOrBlank() && userTokenState != SESSION_LOADING_SENTINEL
                    if (hasActiveSession && keepSessionOnExit) {
                        isGuestMode = false
                        coroutineScope.launch {
                            preferencesRepository.saveSelectedMode(selectedModeKey)
                        }
                        navController.navigate(NavRoutes.Home.route)
                    } else {
                        pendingSelectedModeKey = selectedModeKey
                        Toast.makeText(
                            context,
                            "Devam etmek için lütfen giriş yapın veya misafir modunu seçin.",
                            Toast.LENGTH_SHORT
                        ).show()
                        navController.navigate(NavRoutes.Login.route)
                    }
                },
                onNavigateToModeSelect = {
                    pendingSelectedModeKey = null
                    val hasActiveSession = !userTokenState.isNullOrBlank() && userTokenState != SESSION_LOADING_SENTINEL
                    if (hasActiveSession && keepSessionOnExit) {
                        navController.navigate(NavRoutes.ModeSelect.route)
                    } else {
                        navController.navigate(NavRoutes.Login.route)
                    }
                },
                onContinueAsGuest = {
                    pendingSelectedModeKey = null
                    isGuestMode = true
                    navController.navigate(NavRoutes.Home.route)
                },
                onNavigateToLogin = {
                    pendingSelectedModeKey = null
                    navController.navigate(NavRoutes.Login.route)
                },
                onNavigateToGallery = {
                    navController.navigate(NavRoutes.ComponentGallery.route)
                },
                onNavigateToAdmin = {
                    navController.navigate(NavRoutes.AdminDashboard.route)
                }
            )
        }

        composable(NavRoutes.Login.route) {
            LoginScreen(
                onLoginSuccess = {
                    isGuestMode = false
                    val pendingMode = pendingSelectedModeKey
                    if (pendingMode != null) {
                        pendingSelectedModeKey = null
                        currentSelectedModeKey = pendingMode
                        currentSpecies = if (pendingMode == "stray") "dog" else "cattle"
                        coroutineScope.launch {
                            preferencesRepository.saveSelectedMode(pendingMode)
                        }
                        navController.navigate(NavRoutes.Home.route) {
                            popUpTo(NavRoutes.Welcome.route) { inclusive = false }
                        }
                    } else {
                        navController.navigate(NavRoutes.ModeSelect.route) {
                            popUpTo(NavRoutes.Welcome.route) { inclusive = false }
                        }
                    }
                },
                onNavigateToRegister = {
                    navController.navigate(NavRoutes.Register.route)
                },
                onContinueAsGuest = {
                    isGuestMode = true
                    val pendingMode = pendingSelectedModeKey
                    pendingSelectedModeKey = null
                    if (pendingMode != null) {
                        currentSelectedModeKey = pendingMode
                        currentSpecies = if (pendingMode == "stray") "dog" else "cattle"
                    }
                    navController.navigate(NavRoutes.Home.route) {
                        popUpTo(NavRoutes.Welcome.route) { inclusive = false }
                    }
                }
            )
        }

        composable(NavRoutes.Register.route) {
            RegisterScreen(
                onRegisterSuccess = {
                    isGuestMode = false
                    val pendingMode = pendingSelectedModeKey
                    if (pendingMode != null) {
                        pendingSelectedModeKey = null
                        currentSelectedModeKey = pendingMode
                        currentSpecies = if (pendingMode == "stray") "dog" else "cattle"
                        coroutineScope.launch {
                            preferencesRepository.saveSelectedMode(pendingMode)
                        }
                        navController.navigate(NavRoutes.Home.route) {
                            popUpTo(NavRoutes.Welcome.route) { inclusive = false }
                        }
                    } else {
                        navController.navigate(NavRoutes.ModeSelect.route) {
                            popUpTo(NavRoutes.Welcome.route) { inclusive = false }
                        }
                    }
                },
                onNavigateToLogin = {
                    navController.popBackStack()
                },
                onContinueAsGuest = {
                    isGuestMode = true
                    pendingSelectedModeKey = null
                    navController.navigate(NavRoutes.Home.route) {
                        popUpTo(NavRoutes.Welcome.route) { inclusive = false }
                    }
                }
            )
        }

        composable(NavRoutes.ModeSelect.route) {
            ModeSelectScreen(
                onModeSelected = { selectedModeKey ->
                    currentSelectedModeKey = selectedModeKey
                    currentSpecies = if (selectedModeKey == "stray") "dog" else "cattle"
                    navController.navigate(NavRoutes.Home.route)
                },
                onNavigateBack = {
                    navController.popBackStack()
                }
            )
        }

        composable(NavRoutes.Home.route) {
            if (isGuestMode) {
                com.zooid.app.screens.GuestHomeScreen(
                    onNavigateToScan = { selectedMode, targetId, species ->
                        currentOperationMode = selectedMode
                        currentTargetAnimalId = targetId
                        currentSpecies = species
                        navController.navigate(NavRoutes.CameraCapture.route)
                    },
                    onExitGuestMode = {
                        isGuestMode = false
                        com.zooid.app.data.repository.GuestSessionRepository.ClearSession()
                        navController.navigate(NavRoutes.Welcome.route) {
                            popUpTo(NavRoutes.Home.route) { inclusive = true }
                        }
                    }
                )
            } else {
                HomeScreen(
                    selectedModeKey = currentSelectedModeKey,
                    species = currentSpecies,
                    isGuestMode = false,
                    onNavigateToScan = { selectedMode, targetId ->
                        currentOperationMode = selectedMode
                        currentTargetAnimalId = targetId
                        navController.navigate(NavRoutes.CameraCapture.route)
                    },
                    onSwitchMode = {
                        navController.navigate(NavRoutes.ModeSelect.route)
                    },
                    onLogout = {
                        isGuestMode = false
                        ZooIdApiClient.ClearSessionTokens()
                        coroutineScope.launch {
                            preferencesRepository.clearUserSession()
                        }
                        navController.navigate(NavRoutes.Welcome.route) {
                            popUpTo(NavRoutes.Home.route) { inclusive = true }
                        }
                    }
                )
            }
        }

        composable(NavRoutes.StrayHome.route) {
            if (isGuestMode) {
                com.zooid.app.screens.GuestHomeScreen(
                    onNavigateToScan = { selectedMode, targetId, species ->
                        currentOperationMode = selectedMode
                        currentTargetAnimalId = targetId
                        currentSpecies = species
                        navController.navigate(NavRoutes.CameraCapture.route)
                    },
                    onExitGuestMode = {
                        isGuestMode = false
                        com.zooid.app.data.repository.GuestSessionRepository.ClearSession()
                        navController.navigate(NavRoutes.Welcome.route) {
                            popUpTo(NavRoutes.StrayHome.route) { inclusive = true }
                        }
                    }
                )
            } else {
                HomeScreen(
                    selectedModeKey = "stray",
                    species = "dog",
                    isGuestMode = false,
                    onNavigateToScan = { selectedMode, targetId ->
                        currentOperationMode = selectedMode
                        currentSpecies = "dog"
                        currentTargetAnimalId = targetId
                        navController.navigate(NavRoutes.CameraCapture.route)
                    },
                    onSwitchMode = {
                        navController.navigate(NavRoutes.ModeSelect.route)
                    },
                    onLogout = {
                        isGuestMode = false
                        ZooIdApiClient.ClearSessionTokens()
                        coroutineScope.launch {
                            preferencesRepository.clearUserSession()
                        }
                        navController.navigate(NavRoutes.Welcome.route) {
                            popUpTo(NavRoutes.StrayHome.route) { inclusive = true }
                        }
                    }
                )
            }
        }


        composable(NavRoutes.CameraCapture.route) {
            com.zooid.app.screens.CameraCaptureScreen(
                initialMode = currentOperationMode,
                species = currentSpecies,
                onSpeciesChanged = { selectedSpecies ->
                    currentSpecies = selectedSpecies
                },
                targetAnimalId = currentTargetAnimalId,
                onNavigateBack = {
                    navController.popBackStack()
                },
                onImageCaptured = { capturedFile ->
                    lastCapturedImagePaths = listOf(capturedFile.absolutePath)
                    navController.navigate(NavRoutes.ResultScreen.route)
                },
                onMultiFramesCaptured = { capturedFiles ->
                    lastCapturedImagePaths = capturedFiles.map { it.absolutePath }
                    navController.navigate(NavRoutes.ResultScreen.route)
                }
            )
        }

        composable(NavRoutes.ResultScreen.route) {
            com.zooid.app.screens.ResultScreen(
                mode = currentOperationMode,
                species = currentSpecies,
                targetAnimalId = currentTargetAnimalId,
                capturedImagePaths = lastCapturedImagePaths,
                isGuestMode = isGuestMode,
                onNavigateBack = {
                    navController.popBackStack()
                },
                onNewScan = {
                    navController.popBackStack()
                },
                onGoToHome = {
                    navController.popBackStack(NavRoutes.Home.route, inclusive = false)
                }
            )
        }

        composable(NavRoutes.ComponentGallery.route) {
            com.zooid.app.screens.ComponentGalleryScreen(
                onNavigateBack = {
                    navController.popBackStack()
                }
            )
        }

        composable(NavRoutes.AdminDashboard.route) {
            com.zooid.app.screens.AdminDashboardScreen(
                onNavigateBack = {
                    navController.popBackStack()
                }
            )
        }
    }
}
