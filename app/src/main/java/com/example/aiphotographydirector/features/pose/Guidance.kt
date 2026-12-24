package com.example.aiphotographydirector.features.pose

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp

/** Framing advice from where the nose and shoulders appear on screen. */
fun framingTip(nose: Offset?, left: Offset?, right: Offset?, frame: IntSize, selfie: Boolean): String {
    if (nose == null || left == null || right == null || frame.width == 0) return "Get the head and shoulders in view"
    val x = (left.x + right.x) / 2 / frame.width
    val y = nose.y / frame.height
    val width = (left - right).getDistance() / frame.width
    return when {
        width > 0.6f -> if (selfie) "Move further from the phone" else "Step back"
        width < 0.15f -> "Move closer"
        x < 0.35f -> if (selfie) "Move towards the centre" else "Turn the phone slightly left"
        x > 0.65f -> if (selfie) "Move towards the centre" else "Turn the phone slightly right"
        y < 0.12f -> "Tilt the phone up to leave headroom"
        y > 0.5f -> "Tilt the phone down to reduce empty space above"
        else -> "Framing looks good"
    }
}

// Left elbow, left wrist, right elbow, right wrist, as fractions of the drawing.
private val figures = mapOf(
    "Relaxed" to listOf(0.25f, 0.42f, 0.22f, 0.58f, 0.75f, 0.42f, 0.78f, 0.58f),
    "Hand on hip" to listOf(0.12f, 0.42f, 0.38f, 0.54f, 0.75f, 0.42f, 0.78f, 0.58f),
    "Arms crossed" to listOf(0.28f, 0.45f, 0.66f, 0.38f, 0.72f, 0.45f, 0.34f, 0.38f),
    "Celebrate" to listOf(0.18f, 0.2f, 0.12f, 0.04f, 0.82f, 0.2f, 0.88f, 0.04f),
    "Both hands on hips" to listOf(0.12f, 0.42f, 0.38f, 0.54f, 0.88f, 0.42f, 0.62f, 0.54f),
    "Wave" to listOf(0.15f, 0.3f, 0.18f, 0.1f, 0.75f, 0.42f, 0.78f, 0.58f)
)

@Composable
fun ReferenceFigure(name: String) {
    val a = figures[name] ?: return
    Canvas(Modifier.size(72.dp, 96.dp)) {
        fun at(x: Float, y: Float) = Offset(x * size.width, y * size.height)
        fun line(from: Offset, to: Offset) = drawLine(Color.Yellow, from, to, strokeWidth = 5f)
        drawCircle(Color.Yellow, size.width * 0.1f, at(0.5f, 0.14f))
        line(at(0.5f, 0.22f), at(0.5f, 0.57f))
        line(at(0.32f, 0.27f), at(0.68f, 0.27f))
        line(at(0.32f, 0.27f), at(a[0], a[1]))
        line(at(a[0], a[1]), at(a[2], a[3]))
        line(at(0.68f, 0.27f), at(a[4], a[5]))
        line(at(a[4], a[5]), at(a[6], a[7]))
        line(at(0.5f, 0.57f), at(0.36f, 0.97f))
        line(at(0.5f, 0.57f), at(0.64f, 0.97f))
    }
}
