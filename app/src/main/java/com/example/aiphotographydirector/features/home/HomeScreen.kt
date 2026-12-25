package com.example.aiphotographydirector.features.home

import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.example.aiphotographydirector.R

@Composable
private fun MenuCard(title: String, detail: String, onClick: () -> Unit) {
    Card(Modifier.fillMaxWidth().clickable(onClick = onClick)) {
        Column(Modifier.padding(16.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(detail, style = MaterialTheme.typography.bodyMedium)
        }
    }
}

@Composable
fun HomeScreen(onOpenCamera: () -> Unit, onPlan: () -> Unit, onGallery: () -> Unit, onSessions: () -> Unit, onSettings: () -> Unit) {
    Column(
        Modifier.fillMaxSize().safeDrawingPadding().verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Image(painterResource(R.drawable.ic_logo), null, Modifier.size(120.dp))
        Text("AI Photography Director", style = MaterialTheme.typography.headlineSmall)
        MenuCard("Camera", "Photo and video with live guidance", onOpenCamera)
        MenuCard("Plan a shoot", "Shot ideas, distance and lighting", onPlan)
        MenuCard("My gallery", "Your photos and videos", onGallery)
        MenuCard("My sessions", "Review and pick the best shot", onSessions)
        TextButton(onClick = onSettings) { Text("Settings") }
    }
}
