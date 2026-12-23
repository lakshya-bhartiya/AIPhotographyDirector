package com.example.aiphotographydirector.features.camera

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

internal fun toast(context: Context, text: String) =
    Toast.makeText(context, text, Toast.LENGTH_SHORT).show()

internal fun flip(context: Context, controller: LifecycleCameraController) {
    val next = if (controller.cameraInfo?.lensFacing == CameraSelector.LENS_FACING_BACK)
        CameraSelector.DEFAULT_FRONT_CAMERA else CameraSelector.DEFAULT_BACK_CAMERA
    try {
        if (controller.hasCamera(next)) controller.cameraSelector = next
        else toast(context, "Camera not available")
    } catch (e: IllegalStateException) {
        toast(context, "Camera is still starting")
    }
}

/** Saves a real camera capture to Pictures/AIPhotographyDirector. */
internal fun takePhoto(context: Context, controller: LifecycleCameraController, onDone: (Uri?) -> Unit) {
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

internal fun hasMic(context: Context) =
    context.checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED

/** Records to Movies/AIPhotographyDirector. Returns null if the camera is not ready. */
@SuppressLint("MissingPermission")
internal fun startVideo(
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
