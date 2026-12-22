package com.example.aiphotographydirector.features.review


import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

/** Reads a small copy of the photo. The original is never changed. */
private fun loadSmall(context: Context, uri: Uri): Bitmap? {
    fun decode(options: BitmapFactory.Options) =
        context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, options) }

    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    decode(bounds)
    var sample = 1
    while (maxOf(bounds.outWidth, bounds.outHeight) / sample > 1600) sample *= 2
    val full = decode(BitmapFactory.Options().apply { inSampleSize = sample }) ?: return null
    // Same size every time, so the blur score is comparable between photos.
    val scale = 640f / maxOf(full.width, full.height)
    return Bitmap.createScaledBitmap(full, (full.width * scale).toInt(), (full.height * scale).toInt(), true)
}

private fun review(bitmap: Bitmap): String {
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
    return "$blur (score ${sharpness.roundToInt()})\n$light (level ${mean.roundToInt()})"
}

@Composable
fun ReviewCard(uri: Uri, onClose: () -> Unit, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    var result by remember(uri) { mutableStateOf("Checking photo...") }
    LaunchedEffect(uri) {
        result = withContext(Dispatchers.Default) {
            runCatching { loadSmall(context, uri)?.let(::review) }.getOrNull() ?: "Could not check this photo"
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
