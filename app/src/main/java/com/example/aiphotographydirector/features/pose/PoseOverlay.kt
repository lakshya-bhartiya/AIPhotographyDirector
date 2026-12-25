package com.example.aiphotographydirector.features.pose


import com.example.aiphotographydirector.data.PreferencesRepository
import com.example.aiphotographydirector.data.UserPrefs
import androidx.camera.view.LifecycleCameraController
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import java.util.concurrent.Executors

// Pairs of body points joined by a line.
private val bones = listOf(
    11 to 12, 23 to 24, 11 to 23, 12 to 24, 11 to 13, 13 to 15,
    12 to 14, 14 to 16, 23 to 25, 25 to 27, 24 to 26, 26 to 28
)

private fun Body.point(type: Int): Offset? = points[type]

private fun Body.arm(types: List<Int>): Arm? {
    val p = types.map { point(it) ?: return null }
    return Arm(p[0], p[1], p[2], p[3])
}

private fun advice(pose: Body?, target: TargetPose, detailed: Boolean): String {
    val left = pose?.arm(leftArmPoints)
    val right = pose?.arm(rightArmPoints)
    if (left == null || right == null) return "Step back: show your arms and hips"
    val failed = target.checks.filterNot { it.passed(left, right) }
    val score = (target.checks.size - failed.size) * 100 / target.checks.size
    return "$score% match\n" + (if (failed.isEmpty()) "Great, hold it!"
        else failed.take(if (detailed) failed.size else 1).joinToString("\n") { it.tip })
}

@Composable
fun PoseLayer(controller: LifecycleCameraController) {
    val context = LocalContext.current
    var latest by remember { mutableStateOf<PoseFrame?>(null) }
    val pose = latest?.body
    var debug by rememberSaveable { mutableStateOf(false) }
    var showGuide by rememberSaveable { mutableStateOf(true) }

    var selected by rememberSaveable { mutableStateOf(0) }
    val target = targetPoses[selected]
    val prefs by remember { PreferencesRepository(context).prefs }.collectAsState(initial = UserPrefs())

    DisposableEffect(controller) {
        val executor = Executors.newSingleThreadExecutor()
        var active = true
        val detector = PoseDetector(context.applicationContext) { result ->
            context.mainExecutor.execute { if (active) latest = result }
        }
        controller.setImageAnalysisAnalyzer(executor, detector)
        onDispose {
            active = false
            controller.clearImageAnalysisAnalyzer()
            executor.execute { detector.close() }
            executor.shutdown()
        }
    }

    var frame by remember { mutableStateOf(IntSize.Zero) }

    Box(Modifier.fillMaxSize().onSizeChanged { frame = it }) {
        Canvas(Modifier.fillMaxSize()) {
            val outline = latest?.outline.orEmpty()
            if (debug && outline.size == 4) {
                // Should follow the camera image edges (they may lie off screen).
                for (i in 0..3) drawLine(Color.Red, outline[i], outline[(i + 1) % 4], strokeWidth = 8f)
                pose?.points?.values?.forEach { drawCircle(Color.Magenta, 12f, it) }
            }
            val p = pose ?: return@Canvas
            bones.forEach { (a, b) ->
                val start = p.point(a)
                val end = p.point(b)
                if (start != null && end != null) {
                    drawLine(Color.Green, start, end, strokeWidth = 6f)
                    drawCircle(Color.White, 8f, start)
                    drawCircle(Color.White, 8f, end)
                }
            }
        }
        Column(
            Modifier.align(Alignment.TopCenter).statusBarsPadding().padding(12.dp)
                .background(Color.Black.copy(alpha = 0.6f)).padding(8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(if (pose == null) "No person detected (show head and shoulders)" else "Person detected", color = Color.White)
            Row {
                TextButton(onClick = { showGuide = !showGuide }) { Text(if (showGuide) "Hide guide" else "Show guide") }
                TextButton(onClick = { debug = !debug }) { Text("Debug") }
            }
            if (debug) Text(latest?.debug ?: "Waiting for camera", color = Color.White)
            if (showGuide) {
            TextButton(onClick = { selected = (selected + 1) % targetPoses.size }) {
                Text("Pose: ${target.name} (tap to change)")
            }
            ReferenceFigure(target.name)
            Text(target.hint, color = Color.LightGray)
            val selfie = prefs.mode == 1
            val framing = framingTip(
                pose?.point(0), pose?.point(11),
                pose?.point(12), frame, selfie
            )
            Text((if (selfie) "Setup: " else "Photographer: ") + framing, color = Color.Cyan)
            Text((if (selfie) "You: " else "Subject: ") + advice(pose, target, prefs.detailed), color = Color.White)
            }
        }
    }
}
