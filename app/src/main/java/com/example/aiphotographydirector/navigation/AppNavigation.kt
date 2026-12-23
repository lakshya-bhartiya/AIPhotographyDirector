package com.example.aiphotographydirector.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.remember
import com.example.aiphotographydirector.features.settings.OnboardingScreen
import com.example.aiphotographydirector.features.settings.SettingsScreen
import com.example.aiphotographydirector.features.settings.SettingsViewModel
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.navigation.navArgument
import com.example.aiphotographydirector.features.sessions.SessionsScreen
import com.example.aiphotographydirector.features.sessions.SessionsViewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.example.aiphotographydirector.features.camera.CameraScreen
import com.example.aiphotographydirector.features.gallery.GalleryScreen
import com.example.aiphotographydirector.features.home.HomeScreen
import com.example.aiphotographydirector.features.planning.PlanScreen

@Composable
fun AppNavigation() {
    // Created outside NavHost, so all screens here share it.
    val settings: SettingsViewModel = viewModel()
    val prefs = settings.prefs.collectAsState(initial = null).value ?: return
    val start = remember { if (prefs.onboarded) "home" else "onboarding" }
    val nav = rememberNavController()
    fun open(route: String) = nav.navigate(route) { launchSingleTop = true }
    NavHost(nav, startDestination = start) {
        composable("onboarding") {
            OnboardingScreen { chosen ->
                settings.save(chosen)
                nav.navigate("home") { popUpTo("onboarding") { inclusive = true } }
            }
        }
        composable("settings") {
            SettingsScreen(prefs, settings::save) {
                settings.clearData { nav.navigate("onboarding") { popUpTo("home") { inclusive = true } } }
            }
        }
        composable("home") { HomeScreen(onOpenCamera = { open("camera") }, onPlan = { open("plan") }, onGallery = { open("gallery") }, onSessions = { open("sessions") }, onSettings = { open("settings") }) }
        composable("gallery") { GalleryScreen() }
        composable(
            "camera?session={session}",
            arguments = listOf(navArgument("session") { type = NavType.LongType; defaultValue = -1L })
        ) { CameraScreen() }
        composable("sessions") { SessionsScreen() }
        composable("plan") {
            val sessions: SessionsViewModel = viewModel()
            PlanScreen(
                onOpenCamera = { open("camera") },
                onStartSession = { category, place, mode ->
                    sessions.start(category, place, mode) { open("camera?session=$it") }
                },
                startCategory = prefs.category,
                startMode = prefs.mode
            )
        }
    }
}
