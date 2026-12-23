package com.example.aiphotographydirector.features.home

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

@Composable
fun HomeScreen(onOpenCamera: () -> Unit, onPlan: () -> Unit, onGallery: () -> Unit, onSessions: () -> Unit, onSettings: () -> Unit) {
    Column(
        Modifier.fillMaxSize().safeDrawingPadding().padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text("AI Photography Director", style = MaterialTheme.typography.headlineMedium)
        Spacer(Modifier.height(12.dp))
        Text("Photos stay on your phone.")
        Spacer(Modifier.height(32.dp))
        Button(onClick = onOpenCamera) { Text("Open camera") }
        OutlinedButton(onClick = onPlan) { Text("Plan a shoot") }
        OutlinedButton(onClick = onGallery) { Text("My gallery") }
        OutlinedButton(onClick = onSessions) { Text("My sessions") }
        TextButton(onClick = onSettings) { Text("Settings") }
    }
}
