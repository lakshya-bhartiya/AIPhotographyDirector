package com.example.aiphotographydirector.features.pose

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Matrix
import android.graphics.RectF
import android.os.SystemClock
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import androidx.compose.ui.geometry.Offset
import com.google.mediapipe.framework.image.BitmapImageBuilder
import com.google.mediapipe.tasks.core.BaseOptions
import com.google.mediapipe.tasks.vision.core.RunningMode
import com.google.mediapipe.tasks.vision.poselandmarker.PoseLandmarker
import kotlin.math.roundToInt

/** Landmarks in PreviewView pixels, keyed by the standard 33-point index. */
class Body(val points: Map<Int, Offset>)

class PoseFrame(val body: Body?, val outline: List<Offset>, val debug: String)

class PoseDetector(private val context: Context, private val onFrame: (PoseFrame) -> Unit) : ImageAnalysis.Analyzer {
    @Volatile private var sensorToView: Matrix? = null
    private var landmarker: PoseLandmarker? = null
    private var failed = false
    private var previous = emptyMap<Int, Offset>()

    override fun getTargetCoordinateSystem() = ImageAnalysis.COORDINATE_SYSTEM_VIEW_REFERENCED

    override fun updateTransform(matrix: Matrix?) {
        sensorToView = matrix?.let { Matrix(it) }
    }

    override fun analyze(image: ImageProxy) {
        image.use {
            val toView = sensorToView ?: return
            val model = load() ?: return
            val start = SystemClock.uptimeMillis()
            val degrees = image.imageInfo.rotationDegrees
            val raw = image.toBitmap()
            val rotate = Matrix().apply { postRotate(degrees.toFloat()) }
            val upright = Bitmap.createBitmap(raw, 0, 0, raw.width, raw.height, rotate, true)

            // Upright image -> camera buffer -> sensor -> screen. The last step
            // handles crop, scale and front camera mirroring.
            val bounds = RectF(0f, 0f, raw.width.toFloat(), raw.height.toFloat())
            rotate.mapRect(bounds)
            val bufferToUpright = Matrix(rotate).apply { postTranslate(-bounds.left, -bounds.top) }
            val sensorToUpright = Matrix(image.imageInfo.sensorToBufferTransformMatrix)
            sensorToUpright.postConcat(bufferToUpright)
            val uprightToView = Matrix()
            if (!sensorToUpright.invert(uprightToView)) return
            uprightToView.postConcat(toView)

            fun map(x: Float, y: Float): Offset {
                val p = floatArrayOf(x * upright.width, y * upright.height)
                uprightToView.mapPoints(p)
                return Offset(p[0], p[1])
            }

            val result = model.detectForVideo(BitmapImageBuilder(upright).build(), start)
            val found = result.landmarks().firstOrNull().orEmpty()
            val points = mutableMapOf<Int, Offset>()
            found.forEachIndexed { i, mark ->
                val inside = mark.x() in 0f..1f && mark.y() in 0f..1f
                if (inside && mark.visibility().orElse(0f) > 0.6f) {
                    val now = map(mark.x(), mark.y())
                    val old = previous[i]
                    // Smooth small jitter, but follow large movements quickly.
                    points[i] = if (old == null) now else {
                        val weight = ((now - old).getDistance() / 60f).coerceIn(0.35f, 1f)
                        old + (now - old) * weight
                    }
                }
            }
            previous = points
            // Without both shoulders there is no reliable body to draw.
            val body = if (11 in points && 12 in points) Body(points) else null
            val outline = listOf(map(0f, 0f), map(1f, 0f), map(1f, 1f), map(0f, 1f))
            val shoulders = listOf(11, 12).joinToString("/") { i ->
                found.getOrNull(i)?.visibility()?.orElse(0f)?.let { "${(it * 100).roundToInt()}%" } ?: "-"
            }
            onFrame(PoseFrame(body, outline, "${upright.width}x${upright.height} rot $degrees, " +
                "${SystemClock.uptimeMillis() - start} ms, shoulders $shoulders"))
        }
    }

    private fun load(): PoseLandmarker? {
        if (landmarker == null && !failed) {
            runCatching {
                PoseLandmarker.createFromOptions(context, PoseLandmarker.PoseLandmarkerOptions.builder()
                    .setBaseOptions(BaseOptions.builder().setModelAssetPath("pose_landmarker_lite.task").build())
                    .setRunningMode(RunningMode.VIDEO)
                    .setNumPoses(1)
                    .setMinPoseDetectionConfidence(0.6f)
                    .setMinPosePresenceConfidence(0.6f)
                    .build())
            }.onSuccess { landmarker = it }.onFailure {
                failed = true
                onFrame(PoseFrame(null, emptyList(), "Pose model failed: ${it.message}"))
            }
        }
        return landmarker
    }

    /** Call on the analysis thread. */
    fun close() {
        landmarker?.close()
        landmarker = null
    }
}
