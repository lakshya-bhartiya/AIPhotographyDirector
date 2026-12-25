package com.example.aiphotographydirector.features.camera

import androidx.camera.video.FallbackStrategy
import androidx.compose.runtime.saveable.rememberSaveable
import com.example.aiphotographydirector.features.videography.VideoDirector
import com.example.aiphotographydirector.features.scene.SceneButton
import androidx.camera.video.Quality
import androidx.camera.video.QualitySelector
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.aiphotographydirector.features.pose.PoseLayer
import com.example.aiphotographydirector.features.review.ReviewCard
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
    val vm: CameraViewModel = viewModel()

    // Re-apply saved settings to the new controller, for example after rotation.
    LaunchedEffect(controller) {
        controller.setEnabledUseCases(
            if (vm.videoMode) CameraController.VIDEO_CAPTURE
            else CameraController.IMAGE_CAPTURE or CameraController.IMAGE_ANALYSIS
        )
        controller.imageCaptureFlashMode = vm.flash
        vm.quality?.let { controller.videoCaptureQualitySelector = qualitySelector(it) }
    }
    var saving by remember { mutableStateOf(false) }
    var expanded by rememberSaveable { mutableStateOf(false) }
    val previewView = remember { PreviewView(context) }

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

    var recording by remember { mutableStateOf<Recording?>(null) }
    var seconds by remember { mutableStateOf(0L) }

    fun record() {
        seconds = 0
        recording = startVideo(context, controller) { event ->
            if (event is VideoRecordEvent.Status) {
                seconds = event.recordingStats.recordedDurationNanos / 1_000_000_000
            } else if (event is VideoRecordEvent.Finalize) {
                recording = null
                if (!event.hasError()) vm.addCapture(event.outputResults.outputUri)
                toast(context, if (event.hasError()) "Recording ended with error ${event.error}" else "Video saved")
            }
        }
    }
    // Record with or without sound, depending on the user's answer.
    val micLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { record() }
    DisposableEffect(Unit) { onDispose { recording?.stop() } }

    var countdown by remember { mutableStateOf(0) }
    var countdownJob by remember { mutableStateOf<Job?>(null) }
    val scope = rememberCoroutineScope()

    fun shoot() {
        if (!vm.videoMode) {
            saving = true
            vm.reviewUri = null
            takePhoto(context, controller) { uri ->
                saving = false
                vm.reviewUri = uri
                uri?.let(vm::addCapture)
            }
        } else if (recording != null) {
            recording?.stop()
        } else if (hasMic(context)) {
            record()
        } else {
            micLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }
    val idle = recording == null && !saving && countdown == 0

    Box(Modifier.fillMaxSize()) {
        AndroidView(
            factory = { previewView.apply { this.controller = controller } },
            modifier = Modifier.fillMaxSize()
        )
        if (!vm.videoMode) PoseLayer(controller)
        else VideoDirector(recording != null, seconds, Modifier.align(Alignment.TopCenter))
        Column(
            Modifier.align(Alignment.BottomCenter).fillMaxWidth()
                .background(Color.Black.copy(alpha = 0.5f))
                .navigationBarsPadding().padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
        if (expanded) {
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
        }
        if (recording != null) {
            Text("REC %02d:%02d".format(seconds / 60, seconds % 60), color = Color.Red)
        }
        TextButton(enabled = idle, onClick = {
            vm.videoMode = !vm.videoMode
            controller.setEnabledUseCases(
                if (vm.videoMode) CameraController.VIDEO_CAPTURE else CameraController.IMAGE_CAPTURE or CameraController.IMAGE_ANALYSIS
            )
        }) { Text(if (vm.videoMode) "Switch to photo" else "Switch to video") }
        TextButton(onClick = { expanded = !expanded }) { Text(if (expanded) "Hide controls" else "More controls") }
        if (expanded) {
        SceneButton(previewView, idle)
        Row {
            TextButton(enabled = idle, onClick = {
                vm.timer = when (vm.timer) { 0 -> 3; 3 -> 10; else -> 0 }
            }) { Text(if (vm.timer == 0) "Timer off" else "Timer ${vm.timer}s") }
            LensButton(info, idle) { controller.cameraSelector = it }
            if (vm.videoMode) QualityButton(info, vm.quality, idle) {
                vm.quality = it
                controller.videoCaptureQualitySelector = qualitySelector(it)
            }
        }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            if (!vm.videoMode && info?.hasFlashUnit() == true) {
                FilledTonalButton(onClick = {
                    vm.flash = when (vm.flash) {
                        ImageCapture.FLASH_MODE_OFF -> ImageCapture.FLASH_MODE_AUTO
                        ImageCapture.FLASH_MODE_AUTO -> ImageCapture.FLASH_MODE_ON
                        else -> ImageCapture.FLASH_MODE_OFF
                    }
                    controller.imageCaptureFlashMode = vm.flash
                }) {
                    Text(when (vm.flash) {
                        ImageCapture.FLASH_MODE_AUTO -> "Flash auto"
                        ImageCapture.FLASH_MODE_ON -> "Flash on"
                        else -> "Flash off"
                    })
                }
            }
            FilledTonalButton(enabled = idle, onClick = { flip(context, controller) }) { Text("Flip") }
            Button(enabled = !saving, onClick = {
                if (countdown > 0) {
                    countdownJob?.cancel()
                    countdown = 0
                } else if (vm.timer == 0 || recording != null) {
                    shoot()
                } else {
                    countdownJob = scope.launch {
                        for (left in vm.timer downTo 1) {
                            countdown = left
                            delay(1000)
                        }
                        countdown = 0
                        shoot()
                    }
                }
            }) {
                Text(when {
                    countdown > 0 -> "Cancel ($countdown)"
                    recording != null -> "Stop"
                    vm.videoMode -> "Record"
                    saving -> "Saving..."
                    else -> "Capture"
                })
            }
        }
        }
        vm.reviewUri?.let { ReviewCard(it, { vm.reviewUri = null }, Modifier.align(Alignment.Center)) }
    }
}


private fun qualitySelector(q: Quality) =
    QualitySelector.from(q, FallbackStrategy.lowerQualityOrHigherThan(q))
