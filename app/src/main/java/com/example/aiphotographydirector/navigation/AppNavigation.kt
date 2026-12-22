package com.example.aiphotographydirector.navigation

import androidx.compose.runtime.Composable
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
        composable("home") { HomeScreen(onOpenCamera = { open("camera") }, onPlan = { open("plan") }, onGallery = { open("gallery") }) }
        composable("gallery") { GalleryScreen() }
        composable("camera") { CameraScreen() }
        composable("plan") { PlanScreen(onOpenCamera = { open("camera") }) }
    }
}
