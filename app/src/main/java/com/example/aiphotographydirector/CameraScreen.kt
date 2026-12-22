package com.example.aiphotographydirector

import android.Manifest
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

    Box(Modifier.fillMaxSize()) {
        AndroidView(
            factory = { PreviewView(it).apply { this.controller = controller } },
            modifier = Modifier.fillMaxSize()
        )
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
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            if (info?.hasFlashUnit() == true) {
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
            FilledTonalButton(enabled = !saving, onClick = { flip(context, controller) }) { Text("Flip") }
            Button(enabled = !saving, onClick = {
                saving = true
                takePhoto(context, controller) { saving = false }
            }) { Text(if (saving) "Saving..." else "Capture") }
        }
        }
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
private fun takePhoto(context: Context, controller: LifecycleCameraController, onDone: () -> Unit) {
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
                toast(context, "Photo saved"); onDone()
            }
            override fun onError(e: ImageCaptureException) {
                toast(context, "Capture failed: ${e.message}"); onDone()
            }
        })
    } catch (e: IllegalStateException) {
        toast(context, "Camera is not ready"); onDone()
    }
}
