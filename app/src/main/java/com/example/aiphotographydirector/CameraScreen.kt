package com.example.aiphotographydirector

import android.Manifest
import android.annotation.SuppressLint
import androidx.camera.video.MediaStoreOutputOptions
import androidx.camera.video.Recording
import androidx.camera.video.VideoRecordEvent
import androidx.camera.view.CameraController
import androidx.camera.view.video.AudioConfig
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.MediaStore
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ZoomState
import androidx.lifecycle.Observer
import kotlin.math.roundToInt
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.view.LifecycleCameraController
import androidx.camera.view.PreviewView
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.ui.graphics.Color
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.LocalLifecycleOwner

@Composable
fun CameraScreen() {
    val context = LocalContext.current
    var granted by remember {
        mutableStateOf(context.checkSelfPermission(Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED)
    }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted = it }
    LaunchedEffect(Unit) { if (!granted) launcher.launch(Manifest.permission.CAMERA) }

    if (granted) {
        CameraContent()
    } else {
        Column(
            Modifier.fillMaxSize().padding(24.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text("Camera permission is needed to take photos.")
            Button(onClick = { launcher.launch(Manifest.permission.CAMERA) }) { Text("Allow camera") }
            // Android stops showing the dialog after repeated denial.
            TextButton(onClick = {
                context.startActivity(
                    Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                        Uri.fromParts("package", context.packageName, null))
                )
            }) { Text("Open app settings (then return and reopen camera)") }
        }
    }
}

@Composable
private fun CameraContent() {
    val context = LocalContext.current
    val owner = LocalLifecycleOwner.current
    val controller = remember { LifecycleCameraController(context) }
    var saving by remember { mutableStateOf(false) }

    // Binds the camera to the lifecycle and releases it when leaving this screen.
    DisposableEffect(owner) {
        controller.bindToLifecycle(owner)
        onDispose { controller.unbind() }
    }

    // Updates once the camera is ready, on zoom changes and after flipping.
    var zoom by remember { mutableStateOf<ZoomState?>(null) }
    DisposableEffect(owner) {
        val observer = Observer<ZoomState> { zoom = it }
        controller.zoomState.observe(owner, observer)
        onDispose { controller.zoomState.removeObserver(observer) }
    }
    val info = if (zoom != null) controller.cameraInfo else null
    val exposure = info?.exposureState
    var ev by remember(info) { mutableStateOf(exposure?.exposureCompensationIndex?.toFloat() ?: 0f) }
    var flash by remember { mutableStateOf(ImageCapture.FLASH_MODE_OFF) }

    var reviewUri by remember { mutableStateOf<Uri?>(null) }
    var videoMode by remember { mutableStateOf(false) }
    var recording by remember { mutableStateOf<Recording?>(null) }
    var seconds by remember { mutableStateOf(0L) }

    fun record() {
        seconds = 0
        recording = startVideo(context, controller) { event ->
            if (event is VideoRecordEvent.Status) {
                seconds = event.recordingStats.recordedDurationNanos / 1_000_000_000
            } else if (event is VideoRecordEvent.Finalize) {
                recording = null
                toast(context, if (event.hasError()) "Recording ended with error ${event.error}" else "Video saved")
            }
        }
    }
    // Record with or without sound, depending on the user's answer.
    val micLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { record() }
    DisposableEffect(Unit) { onDispose { recording?.stop() } }

    Box(Modifier.fillMaxSize()) {
        AndroidView(
            factory = { PreviewView(it).apply { this.controller = controller } },
            modifier = Modifier.fillMaxSize()
        )
        if (!videoMode) PoseLayer(controller)
        Column(
            Modifier.align(Alignment.BottomCenter).fillMaxWidth()
                .background(Color.Black.copy(alpha = 0.5f))
                .navigationBarsPadding().padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
        zoom?.let { z ->
            if (z.maxZoomRatio > z.minZoomRatio) {
                Text("Zoom ${(z.zoomRatio * 10).roundToInt() / 10f}x", color = Color.White)
                Slider(
                    value = z.zoomRatio.coerceIn(z.minZoomRatio, z.maxZoomRatio),
                    onValueChange = { controller.setZoomRatio(it) },
                    valueRange = z.minZoomRatio..z.maxZoomRatio
                )
            }
        }
        if (exposure != null && exposure.isExposureCompensationSupported) {
            val range = exposure.exposureCompensationRange
            Text("Exposure ${ev.roundToInt()}", color = Color.White)
            Slider(
                value = ev,
                onValueChange = {
                    ev = it
                    controller.cameraControl?.setExposureCompensationIndex(it.roundToInt())
                },
                valueRange = range.lower.toFloat()..range.upper.toFloat()
            )
        }
        if (recording != null) {
            Text("REC %02d:%02d".format(seconds / 60, seconds % 60), color = Color.Red)
        }
        TextButton(enabled = recording == null && !saving, onClick = {
            videoMode = !videoMode
            controller.setEnabledUseCases(
                if (videoMode) CameraController.VIDEO_CAPTURE else CameraController.IMAGE_CAPTURE or CameraController.IMAGE_ANALYSIS
            )
        }) { Text(if (videoMode) "Switch to photo" else "Switch to video") }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            if (!videoMode && info?.hasFlashUnit() == true) {
                FilledTonalButton(onClick = {
                    flash = when (flash) {
                        ImageCapture.FLASH_MODE_OFF -> ImageCapture.FLASH_MODE_AUTO
                        ImageCapture.FLASH_MODE_AUTO -> ImageCapture.FLASH_MODE_ON
                        else -> ImageCapture.FLASH_MODE_OFF
                    }
                    controller.imageCaptureFlashMode = flash
                }) {
                    Text(when (flash) {
                        ImageCapture.FLASH_MODE_AUTO -> "Flash auto"
                        ImageCapture.FLASH_MODE_ON -> "Flash on"
                        else -> "Flash off"
                    })
                }
            }
            FilledTonalButton(enabled = !saving && recording == null, onClick = { flip(context, controller) }) { Text("Flip") }
            Button(enabled = !saving, onClick = {
                if (!videoMode) {
                    saving = true
                    reviewUri = null
                    takePhoto(context, controller) { uri ->
                        saving = false
                        reviewUri = uri
                    }
                } else if (recording != null) {
                    recording?.stop()
                } else if (hasMic(context)) {
                    record()
                } else {
                    micLauncher.launch(Manifest.permission.RECORD_AUDIO)
                }
            }) {
                Text(when {
                    recording != null -> "Stop"
                    videoMode -> "Record"
                    saving -> "Saving..."
                    else -> "Capture"
                })
            }
        }
        }
        reviewUri?.let { ReviewCard(it, { reviewUri = null }, Modifier.align(Alignment.Center)) }
    }
}

private fun toast(context: Context, text: String) =
    Toast.makeText(context, text, Toast.LENGTH_SHORT).show()

private fun flip(context: Context, controller: LifecycleCameraController) {
    val next = if (controller.cameraSelector == CameraSelector.DEFAULT_BACK_CAMERA)
        CameraSelector.DEFAULT_FRONT_CAMERA else CameraSelector.DEFAULT_BACK_CAMERA
    try {
        if (controller.hasCamera(next)) controller.cameraSelector = next
        else toast(context, "Camera not available")
    } catch (e: IllegalStateException) {
        toast(context, "Camera is still starting")
    }
}

/** Saves a real camera capture to Pictures/AIPhotographyDirector. */
private fun takePhoto(context: Context, controller: LifecycleCameraController, onDone: (Uri?) -> Unit) {
    val values = ContentValues().apply {
        put(MediaStore.MediaColumns.DISPLAY_NAME, "APD_${System.currentTimeMillis()}")
        put(MediaStore.MediaColumns.MIME_TYPE, "image/jpeg")
        put(MediaStore.MediaColumns.RELATIVE_PATH, "Pictures/AIPhotographyDirector")
    }
    val options = ImageCapture.OutputFileOptions.Builder(
        context.contentResolver, MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values
    ).build()
    try {
        controller.takePicture(options, context.mainExecutor, object : ImageCapture.OnImageSavedCallback {
            override fun onImageSaved(result: ImageCapture.OutputFileResults) {
                toast(context, "Photo saved"); onDone(result.savedUri)
            }
            override fun onError(e: ImageCaptureException) {
                toast(context, "Capture failed: ${e.message}"); onDone(null)
            }
        })
    } catch (e: IllegalStateException) {
        toast(context, "Camera is not ready"); onDone(null)
    }
}

private fun hasMic(context: Context) =
    context.checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED

/** Records to Movies/AIPhotographyDirector. Returns null if the camera is not ready. */
@SuppressLint("MissingPermission")
private fun startVideo(
    context: Context,
    controller: LifecycleCameraController,
    onEvent: (VideoRecordEvent) -> Unit
): Recording? {
    val values = ContentValues().apply {
        put(MediaStore.MediaColumns.DISPLAY_NAME, "APD_${System.currentTimeMillis()}")
        put(MediaStore.MediaColumns.MIME_TYPE, "video/mp4")
        put(MediaStore.MediaColumns.RELATIVE_PATH, "Movies/AIPhotographyDirector")
    }
    val options = MediaStoreOutputOptions.Builder(
        context.contentResolver, MediaStore.Video.Media.EXTERNAL_CONTENT_URI
    ).setContentValues(values).build()
    val audio = if (hasMic(context)) AudioConfig.create(true) else AudioConfig.AUDIO_DISABLED
    return try {
        controller.startRecording(options, audio, context.mainExecutor) { onEvent(it) }
    } catch (e: IllegalStateException) {
        toast(context, "Camera is not ready")
        null
    }
}
