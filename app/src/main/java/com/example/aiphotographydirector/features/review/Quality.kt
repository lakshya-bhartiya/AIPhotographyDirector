package com.example.aiphotographydirector.features.review


import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.media.ExifInterface
import com.google.android.gms.tasks.Tasks
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.face.FaceDetection
import com.google.mlkit.vision.face.FaceDetectorOptions
import kotlin.math.abs
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

/** Reads a reduced copy of the photo. The original is never changed. */
private fun load(context: Context, uri: Uri): Bitmap? {
    fun decode(options: BitmapFactory.Options) =
        context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, options) }

    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    decode(bounds)
    var sample = 1
    while (maxOf(bounds.outWidth, bounds.outHeight) / sample > 1600) sample *= 2
    val full = decode(BitmapFactory.Options().apply { inSampleSize = sample }) 
    return full
}

class Report(val text: String, val score: Int)

/** Call from a background thread. */
fun analyze(context: Context, uri: Uri): Report? {
    val full = load(context, uri) ?: return null
    // Same size every time, so the blur score is comparable between photos.
    val scale = 640f / maxOf(full.width, full.height)
    val bitmap = Bitmap.createScaledBitmap(full, (full.width * scale).toInt(), (full.height * scale).toInt(), true)
    // Camera photos are often stored sideways, with the rotation noted in EXIF.
    val rotation = context.contentResolver.openInputStream(uri)?.use {
        when (ExifInterface(it).getAttributeInt(ExifInterface.TAG_ORIENTATION, 1)) {
            ExifInterface.ORIENTATION_ROTATE_90 -> 90
            ExifInterface.ORIENTATION_ROTATE_180 -> 180
            ExifInterface.ORIENTATION_ROTATE_270 -> 270
            else -> 0
        }
    } ?: 0
    val w = bitmap.width
    val h = bitmap.height
    val pixels = IntArray(w * h).also { bitmap.getPixels(it, 0, w, 0, 0, w, h) }
    val gray = IntArray(w * h) {
        val p = pixels[it]
        (((p shr 16) and 255) * 299 + ((p shr 8) and 255) * 587 + (p and 255) * 114) / 1000
    }
    val mean = gray.average()
    val clipped = gray.count { it > 250 } * 100 / gray.size

    // Sharpness: variance of the Laplacian (edge strength) in a 4x4 grid.
    // The sharpest tile counts, so a soft background is not called blur.
    var sharpness = 0.0
    for (ty in 0 until 4) for (tx in 0 until 4) {
        var sum = 0.0
        var squares = 0.0
        var n = 0
        for (y in maxOf(1, ty * h / 4) until minOf(h - 1, (ty + 1) * h / 4)) {
            for (x in maxOf(1, tx * w / 4) until minOf(w - 1, (tx + 1) * w / 4)) {
                val i = y * w + x
                val edge = 4 * gray[i] - gray[i - 1] - gray[i + 1] - gray[i - w] - gray[i + w]
                sum += edge
                squares += edge.toDouble() * edge
                n++
            }
        }
        if (n > 0) sharpness = maxOf(sharpness, squares / n - (sum / n) * (sum / n))
    }

    val blur = if (sharpness < 80) "May be blurry: hold still and tap to focus" else "Sharpness looks fine"
    val light = when {
        mean < 70 -> "Dark: add light or raise exposure"
        mean > 190 -> "Very bright: lower exposure"
        clipped > 8 -> "Some highlights are washed out"
        else -> "Brightness looks fine"
    }

    val detector = FaceDetection.getClient(
        FaceDetectorOptions.Builder()
            .setPerformanceMode(FaceDetectorOptions.PERFORMANCE_MODE_ACCURATE)
            .setClassificationMode(FaceDetectorOptions.CLASSIFICATION_MODE_ALL)
            .build()
    )
    val faces = try {
        Tasks.await(detector.process(InputImage.fromBitmap(full, rotation)))
    } finally {
        detector.close()
    }
    val sideways = rotation == 90 || rotation == 270
    val width = if (sideways) full.height else full.width
    val height = if (sideways) full.width else full.height

    // The least open eye among all faces decides.
    val eyes = faces.flatMap { listOfNotNull(it.leftEyeOpenProbability, it.rightEyeOpenProbability) }.minOrNull()
    val face = when {
        faces.isEmpty() -> "No face found"
        eyes != null && eyes < 0.4f -> "Eyes may be closed"
        faces.any { it.boundingBox.top < height * 0.02f } -> "A head may be cut off at the top"
        faces.size == 1 && faces[0].boundingBox.centerX() !in (width / 5)..(width * 4 / 5) ->
            "Face is close to the side edge"
        else -> "${faces.size} face(s) visible"
    }
    val score = (minOf(sharpness / 200, 1.0) * 40 +
        (1 - minOf(abs(mean - 125) / 125, 1.0)) * 30 +
        if (faces.isEmpty()) 0.0 else (eyes ?: 0.5f) * 30.0).roundToInt()
    return Report(
        "$blur (score ${sharpness.roundToInt()})\n$light (level ${mean.roundToInt()})\n$face", score
    )
}

@Composable
fun ReviewCard(uri: Uri, onClose: () -> Unit, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    var result by remember(uri) { mutableStateOf("Checking photo...") }
    LaunchedEffect(uri) {
        result = withContext(Dispatchers.Default) {
            runCatching { analyze(context, uri)?.text }.getOrNull() ?: "Could not check this photo"
        }
    }
    Card(modifier.padding(24.dp)) {
        Column(Modifier.padding(16.dp)) {
            Text("Photo check", style = MaterialTheme.typography.titleMedium)
            Text(result)
            TextButton(onClick = onClose) { Text("Close") }
        }
    }
}
