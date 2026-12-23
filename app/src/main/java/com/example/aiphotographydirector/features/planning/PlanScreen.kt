package com.example.aiphotographydirector.features.planning


import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

private class Category(
    val name: String,
    val shots: List<String>,
    val distance: String,
    val framing: String,
    val background: String
)

private val categories = listOf(
    Category("Portrait",
        listOf("Body turned slightly, face to camera", "Looking away towards the light", "Close-up with relaxed shoulders"),
        "1.5 to 2 m", "Chest up, eyes near the top third line", "Plain or far behind, so it looks soft"),
    Category("Travel",
        listOf("Walking towards the landmark", "Looking at the view, back to camera", "Full body on one side of the frame"),
        "3 to 5 m", "Full body, landmark clearly visible", "The landmark, without crowds or poles"),
    Category("Street",
        listOf("Natural walk across the frame", "Leaning on a wall", "Sitting on steps"),
        "2 to 4 m", "Three-quarter or full body, space to walk into", "Walls, doors or leading lines"),
    Category("Couple",
        listOf("Walking hand in hand", "Foreheads close, eyes closed", "Looking at each other and smiling"),
        "2 to 3 m", "Keep both faces at a similar distance", "Simple, with warm colours"),
    Category("Group",
        listOf("Two rows, shoulders angled inwards", "Walking together", "Candid laugh"),
        "3 m or more", "Leave space at the edges so nobody is cut off", "Wide and uncluttered"),
    Category("Profile photo",
        listOf("Slight angle with a gentle smile", "Arms crossed, confident", "Head and shoulders, straight on"),
        "1.5 m", "Head and shoulders, centred", "Plain light wall")
)

internal val categoryNames = categories.map { it.name }
private val places = listOf("Outdoor", "Indoor")
private val modes = listOf("Photographer", "Selfie / tripod")

@Composable
internal fun Choices(options: List<String>, selected: Int, onSelect: (Int) -> Unit) {
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        options.forEachIndexed { i, name ->
            if (i == selected) Button(onClick = {}) { Text(name) }
            else OutlinedButton(onClick = { onSelect(i) }) { Text(name) }
        }
    }
}

@Composable
private fun Section(title: String, body: String) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(12.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(body)
        }
    }
}

@Composable
fun PlanScreen(onOpenCamera: () -> Unit, onStartSession: (String, String, String) -> Unit, startCategory: Int = 0, startMode: Int = 0) {
    var category by rememberSaveable { mutableStateOf(startCategory) }
    var place by rememberSaveable { mutableStateOf(0) }
    var mode by rememberSaveable { mutableStateOf(startMode) }
    val c = categories[category]
    val selfie = mode == 1

    Column(
        Modifier.fillMaxSize().safeDrawingPadding().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("Plan your shoot", style = MaterialTheme.typography.headlineSmall)
        Choices(categories.map { it.name }, category) { category = it }
        Choices(places, place) { place = it }
        Choices(modes, mode) { mode = it }

        Section("Shot ideas", c.shots.mapIndexed { i, s -> "${i + 1}. $s" }.joinToString("\n"))
        Section("Camera", "Distance: ${c.distance}\n" +
            "Height: chest to eye level, lens held straight\n" +
            "Lens: " + when {
                category == 4 -> "1x, or wider if people don't fit"
                category == 0 || category == 5 -> "about 2x zoom if there is enough light"
                else -> "1x"
            })
        Section("Framing", c.framing)
        Section("Lighting",
            if (place == 0) "Use open shade or the hour after sunrise / before sunset. Avoid harsh noon sun."
            else "Face a window at an angle. Avoid a bright window behind the subject.")
        Section("Background", c.background)
        if (selfie) {
            Section("Setup", "Rest the phone on a tripod or stable surface, mark where to stand " +
                "and check the framing. For group or full-body shots, use the rear camera and ask someone to tap Capture.")
        } else {
            Section("Photographer", "Take several shots per pose. Check the edges of the frame and keep the phone level.")
            Section("Subject", "Relax your shoulders, shift weight to one leg and give your hands something to do.")
        }
        Button(onClick = onOpenCamera, modifier = Modifier.fillMaxWidth()) { Text("Open camera") }
        OutlinedButton(
            onClick = { onStartSession(c.name, places[place], modes[mode]) },
            modifier = Modifier.fillMaxWidth()
        ) { Text("Start session") }
    }
}
