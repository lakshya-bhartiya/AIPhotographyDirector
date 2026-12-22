package com.example.aiphotographydirector.navigation

import androidx.compose.runtime.Composable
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
    val nav = rememberNavController()
    fun open(route: String) = nav.navigate(route) { launchSingleTop = true }
    NavHost(nav, startDestination = "home") {
        composable("home") { HomeScreen(onOpenCamera = { open("camera") }, onPlan = { open("plan") }, onGallery = { open("gallery") }, onSessions = { open("sessions") }) }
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
                }
            )
        }
    }
}
