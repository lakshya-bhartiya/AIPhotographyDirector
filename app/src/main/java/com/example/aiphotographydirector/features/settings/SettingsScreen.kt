package com.example.aiphotographydirector.features.settings

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.example.aiphotographydirector.data.UserPrefs
import com.example.aiphotographydirector.features.planning.Choices
import com.example.aiphotographydirector.features.planning.categoryNames

private val page = Modifier.fillMaxSize().safeDrawingPadding().padding(16.dp)

@Composable
private fun PreferenceChoices(p: UserPrefs, onChange: (UserPrefs) -> Unit) {
    Text("Experience")
    Choices(listOf("Beginner", "Intermediate", "Advanced"), p.experience) { onChange(p.copy(experience = it)) }
    Text("Favourite category")
    Choices(categoryNames, p.category) { onChange(p.copy(category = it)) }
    Text("Who holds the phone?")
    Choices(listOf("Photographer", "Selfie / tripod"), p.mode) { onChange(p.copy(mode = it)) }
    Text("Pose guidance")
    Choices(listOf("Simple", "Detailed"), if (p.detailed) 1 else 0) { onChange(p.copy(detailed = it == 1)) }
}

@Composable
fun OnboardingScreen(onDone: (UserPrefs) -> Unit) {
    var p by remember { mutableStateOf(UserPrefs()) }
    Column(page.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Welcome", style = MaterialTheme.typography.headlineMedium)
        Text("These choices are optional, stay on your phone and can be changed later.")
        PreferenceChoices(p) { p = it }
        Button(onClick = { onDone(p.copy(onboarded = true)) }) { Text("Get started") }
        TextButton(onClick = { onDone(UserPrefs(onboarded = true)) }) { Text("Skip") }
    }
}

@Composable
fun SettingsScreen(p: UserPrefs, onChange: (UserPrefs) -> Unit, onClear: () -> Unit) {
    val context = LocalContext.current
    var confirm by remember { mutableStateOf(false) }
    var permissions by remember { mutableStateOf("") }
    LifecycleResumeEffect(Unit) {
        fun status(name: String) =
            if (context.checkSelfPermission(name) == PackageManager.PERMISSION_GRANTED) "allowed" else "not allowed"
        permissions = "Camera: ${status(Manifest.permission.CAMERA)}\n" +
            "Microphone: ${status(Manifest.permission.RECORD_AUDIO)}"
        onPauseOrDispose { }
    }

    Column(page.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Settings", style = MaterialTheme.typography.headlineSmall)
        PreferenceChoices(p, onChange)
        HorizontalDivider()
        Text(permissions)
        OutlinedButton(onClick = {
            context.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                Uri.fromParts("package", context.packageName, null)))
        }) { Text("Manage permissions") }
        HorizontalDivider()
        Text("Privacy: the app does not upload your photos or videos. Pose detection runs on this phone " +
            "with a bundled model, though ML Kit may send Google usage diagnostics. No account is needed.")
        Button(onClick = { confirm = true }) { Text("Clear local data") }
    }

    if (confirm) {
        AlertDialog(
            onDismissRequest = { confirm = false },
            title = { Text("Clear local data?") },
            text = { Text("Sessions, favourites and preferences are removed. Photos and videos stay.") },
            confirmButton = { TextButton(onClick = { confirm = false; onClear() }) { Text("Clear") } },
            dismissButton = { TextButton(onClick = { confirm = false }) { Text("Cancel") } }
        )
    }
}
