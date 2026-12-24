package com.example.aiphotographydirector.features.pose


import com.example.aiphotographydirector.data.PreferencesRepository
import com.example.aiphotographydirector.data.UserPrefs
import androidx.camera.mlkit.vision.MlKitAnalyzer
import androidx.camera.view.CameraController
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
import com.google.mlkit.vision.pose.Pose
import com.google.mlkit.vision.pose.PoseDetection
import com.google.mlkit.vision.pose.PoseLandmark
import com.google.mlkit.vision.pose.defaults.PoseDetectorOptions

// Pairs of body points joined by a line.
private val bones = listOf(
    PoseLandmark.LEFT_SHOULDER to PoseLandmark.RIGHT_SHOULDER,
    PoseLandmark.LEFT_HIP to PoseLandmark.RIGHT_HIP,
    PoseLandmark.LEFT_SHOULDER to PoseLandmark.LEFT_HIP,
    PoseLandmark.RIGHT_SHOULDER to PoseLandmark.RIGHT_HIP,
    PoseLandmark.LEFT_SHOULDER to PoseLandmark.LEFT_ELBOW,
    PoseLandmark.LEFT_ELBOW to PoseLandmark.LEFT_WRIST,
    PoseLandmark.RIGHT_SHOULDER to PoseLandmark.RIGHT_ELBOW,
    PoseLandmark.RIGHT_ELBOW to PoseLandmark.RIGHT_WRIST,
    PoseLandmark.LEFT_HIP to PoseLandmark.LEFT_KNEE,
    PoseLandmark.LEFT_KNEE to PoseLandmark.LEFT_ANKLE,
    PoseLandmark.RIGHT_HIP to PoseLandmark.RIGHT_KNEE,
    PoseLandmark.RIGHT_KNEE to PoseLandmark.RIGHT_ANKLE
)

/** Returns the point only if ML Kit is reasonably sure it is in the frame. */
private fun Pose.point(type: Int): Offset? =
    getPoseLandmark(type)?.takeIf { it.inFrameLikelihood > 0.7f }
        ?.let { Offset(it.position.x, it.position.y) }

private fun Pose.arm(types: List<Int>): Arm? {
    val p = types.map { point(it) ?: return null }
    return Arm(p[0], p[1], p[2], p[3])
}

private fun advice(pose: Pose?, target: TargetPose, detailed: Boolean): String {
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
    var pose by remember { mutableStateOf<Pose?>(null) }

    var selected by rememberSaveable { mutableStateOf(0) }
    val target = targetPoses[selected]
    val prefs by remember { PreferencesRepository(context).prefs }.collectAsState(initial = UserPrefs())

    DisposableEffect(controller) {
        val detector = PoseDetection.getClient(
            PoseDetectorOptions.Builder().setDetectorMode(PoseDetectorOptions.STREAM_MODE).build()
        )
        // MlKitAnalyzer converts points to preview coordinates and closes each frame.
        controller.setImageAnalysisAnalyzer(
            context.mainExecutor,
            MlKitAnalyzer(
                listOf(detector), CameraController.COORDINATE_SYSTEM_VIEW_REFERENCED, context.mainExecutor
            ) { result -> pose = result.getValue(detector) }
        )
        onDispose {
            controller.clearImageAnalysisAnalyzer()
            detector.close()
        }
    }

    var frame by remember { mutableStateOf(IntSize.Zero) }

    Box(Modifier.fillMaxSize().onSizeChanged { frame = it }) {
        Canvas(Modifier.fillMaxSize()) {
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
            TextButton(onClick = { selected = (selected + 1) % targetPoses.size }) {
                Text("Pose: ${target.name} (tap to change)")
            }
            ReferenceFigure(target.name)
            Text(target.hint, color = Color.LightGray)
            val selfie = prefs.mode == 1
            val framing = framingTip(
                pose?.point(PoseLandmark.NOSE), pose?.point(PoseLandmark.LEFT_SHOULDER),
                pose?.point(PoseLandmark.RIGHT_SHOULDER), frame, selfie
            )
            Text((if (selfie) "Setup: " else "Photographer: ") + framing, color = Color.Cyan)
            Text((if (selfie) "You: " else "Subject: ") + advice(pose, target, prefs.detailed), color = Color.White)
        }
    }
}
