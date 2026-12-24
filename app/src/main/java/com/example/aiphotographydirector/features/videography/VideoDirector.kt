package com.example.aiphotographydirector.features.videography

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.hypot
import kotlin.math.roundToInt

private class Shot(val name: String, val camera: String, val subject: String, val seconds: Int)

private val shots = listOf(
    Shot("Wide establishing", "Hold still at chest height, or pan very slowly", "Enter the frame and stop", 6),
    Shot("Medium walking", "Waist up, walk backwards at the subject's pace", "Walk naturally towards the camera", 8),
    Shot("Close-up detail", "Move closer or zoom a little, hold steady", "Slowly move your hands or turn your head", 4),
    Shot("Side angle", "Stand to the side and move along with the subject", "Walk across, looking ahead", 8),
    Shot("Final shot", "Start low and raise the phone slowly", "Walk away from the camera", 7)
)

/** Degrees away from level, or null when the phone points mostly up or down. */
@Composable
private fun rememberTilt(): Int? {
    val context = LocalContext.current
    var tilt by remember { mutableStateOf<Int?>(null) }
    DisposableEffect(Unit) {
        val manager = context.getSystemService(Context.SENSOR_SERVICE) as SensorManager
        val listener = object : SensorEventListener {
            override fun onSensorChanged(e: SensorEvent) {
                val (x, y) = e.values[0] to e.values[1]
                tilt = if (hypot(x, y) < 4f) null else {
                    val roll = abs(Math.toDegrees(atan2(x, y).toDouble())) % 90
                    minOf(roll, 90 - roll).roundToInt()
                }
            }
            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
        }
        manager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)?.let {
            manager.registerListener(listener, it, SensorManager.SENSOR_DELAY_UI)
        }
        onDispose { manager.unregisterListener(listener) }
    }
    return tilt
}

@Composable
fun VideoDirector(recording: Boolean, seconds: Long, modifier: Modifier = Modifier) {
    var index by rememberSaveable { mutableStateOf(0) }
    val shot = shots[index]
    val tilt = rememberTilt()

    Column(
        modifier.statusBarsPadding().padding(12.dp)
            .background(Color.Black.copy(alpha = 0.6f)).padding(8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text("Shot ${index + 1} of ${shots.size}: ${shot.name}", color = Color.White)
        Text("Camera: ${shot.camera}", color = Color.Cyan)
        Text("Subject: ${shot.subject}", color = Color.White)
        Text(
            when {
                !recording -> "Aim for about ${shot.seconds}s"
                seconds < shot.seconds -> "Keep going: ${shot.seconds - seconds}s"
                else -> "Long enough, you can stop"
            }, color = Color.LightGray
        )
        if (tilt != null) {
            Text(
                if (tilt <= 3) "Phone is level" else "Tilted $tilt°",
                color = if (tilt <= 3) Color.Green else Color.Yellow
            )
        }
        Row {
            TextButton(enabled = !recording && index > 0, onClick = { index-- }) { Text("Previous") }
            TextButton(enabled = !recording && index < shots.lastIndex, onClick = { index++ }) { Text("Next shot") }
        }
    }
}
