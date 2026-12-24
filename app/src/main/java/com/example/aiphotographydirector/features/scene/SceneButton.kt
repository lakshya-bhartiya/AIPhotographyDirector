package com.example.aiphotographydirector.features.scene

import androidx.camera.view.PreviewView
import androidx.compose.material3.*
import androidx.compose.runtime.*
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.label.ImageLabeling
import com.google.mlkit.vision.label.defaults.ImageLabelerOptions

private class Scene(val name: String, val keywords: List<String>, val tips: String)

private val scenes = listOf(
    Scene("Beach", listOf("beach", "sand", "sea", "ocean", "surfing"),
        "Pose: walk along the water.\nCamera: waist height, horizon level.\nLight: low sun gives soft side light."),
    Scene("Park or nature", listOf("park", "garden", "plant", "flower", "forest", "mountain", "lake", "river", "grass"),
        "Pose: sit on grass or lean on a tree.\nCamera: eye level, try 2x for a softer background.\nLight: open shade."),
    Scene("Street or buildings", listOf("building", "skyscraper", "road", "street", "architecture", "bridge", "vehicle"),
        "Pose: walk or lean on a wall.\nCamera: low angle, use leading lines.\nLight: avoid harsh noon sun."),
    Scene("Indoor", listOf("room", "couch", "bed", "chair", "desk", "curtain", "shelf", "television", "cushion"),
        "Pose: sit and turn slightly.\nCamera: eye level, remove clutter.\nLight: face a window at an angle.")
)

private const val GENERAL = "General portrait\nPose: relaxed, weight on one leg.\nCamera: eye level.\nLight: face the main light."

/** labels: name to confidence. The scene with the highest total wins. */
private fun describe(labels: List<Pair<String, Float>>): String {
    fun score(s: Scene) = labels.filter { it.first.lowercase() in s.keywords }.sumOf { it.second.toDouble() }
    val best = scenes.maxByOrNull { score(it) }?.takeIf { score(it) > 0 }
    val seen = labels.take(4).joinToString { it.first }.ifEmpty { "nothing clear" }
    return (best?.let { "${it.name}\n${it.tips}" } ?: GENERAL) + "\n\nSeen: $seen"
}

@Composable
fun SceneButton(preview: PreviewView, enabled: Boolean) {
    var result by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }

    // Runs once per tap, so it adds no continuous load.
    TextButton(enabled = enabled && !busy, onClick = {
        val frame = preview.bitmap
        if (frame == null) {
            result = "Camera is not ready"
        } else {
            busy = true
            val labeler = ImageLabeling.getClient(ImageLabelerOptions.DEFAULT_OPTIONS)
            labeler.process(InputImage.fromBitmap(frame, 0))
                .addOnSuccessListener { list -> result = describe(list.map { it.text to it.confidence }) }
                .addOnFailureListener { result = "Scene detection failed" }
                .addOnCompleteListener { busy = false; labeler.close() }
        }
    }) { Text(if (busy) "Detecting..." else "Detect scene") }

    result?.let {
        AlertDialog(
            onDismissRequest = { result = null },
            title = { Text("Scene suggestion") },
            text = { Text(it) },
            confirmButton = { TextButton(onClick = { result = null }) { Text("Close") } }
        )
    }
}
