package com.example.aiphotographydirector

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

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme(colorScheme = darkColorScheme()) {
                Surface(Modifier.fillMaxSize()) {
                    // Two screens only; Navigation Compose can replace this later.
                    var showCamera by rememberSaveable { mutableStateOf(false) }
                    if (showCamera) {
                        BackHandler { showCamera = false }
                        CameraScreen()
                    } else {
                        HomeScreen(onOpenCamera = { showCamera = true })
                    }
                }
            }
        }
    }
}

@Composable
private fun HomeScreen(onOpenCamera: () -> Unit) {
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
    }
}
