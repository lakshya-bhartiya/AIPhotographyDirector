package com.example.aiphotographydirector.features.camera

import android.hardware.camera2.CameraCharacteristics
import androidx.camera.camera2.interop.Camera2CameraInfo
import androidx.camera.camera2.interop.ExperimentalCamera2Interop
import androidx.camera.core.CameraInfo
import androidx.camera.core.CameraSelector
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.video.Quality
import androidx.camera.video.Recorder
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext

private val qualityNames = mapOf(Quality.UHD to "4K", Quality.FHD to "1080p", Quality.HD to "720p", Quality.SD to "480p")

@androidx.annotation.OptIn(ExperimentalCamera2Interop::class)
private fun lensName(info: CameraInfo): String {
    val focal = Camera2CameraInfo.from(info)
        .getCameraCharacteristic(CameraCharacteristics.LENS_INFO_AVAILABLE_FOCAL_LENGTHS)?.firstOrNull()
    return if (focal == null) "Lens" else "Lens $focal mm"
}

/** Cycles through the rear cameras that this phone exposes to apps. */
@Composable
fun LensButton(current: CameraInfo?, enabled: Boolean, onSelect: (CameraSelector) -> Unit) {
    val context = LocalContext.current
    val cameras by produceState(emptyList<CameraInfo>()) {
        val future = ProcessCameraProvider.getInstance(context)
        future.addListener({
            value = future.get().availableCameraInfos.filter { it.lensFacing == CameraSelector.LENS_FACING_BACK }
        }, context.mainExecutor)
    }
    if (cameras.size < 2 || current?.lensFacing != CameraSelector.LENS_FACING_BACK) return
    TextButton(enabled = enabled, onClick = {
        val next = cameras[(cameras.indexOf(current) + 1) % cameras.size]
        onSelect(CameraSelector.Builder().addCameraFilter { list -> list.filter { it == next } }.build())
    }) { Text(lensName(current)) }
}

/** Cycles through the video resolutions this camera supports. */
@Composable
fun QualityButton(info: CameraInfo?, selected: Quality?, enabled: Boolean, onSelect: (Quality) -> Unit) {
    if (info == null) return
    val supported = remember(info) {
        Recorder.getVideoCapabilities(info)
            .getSupportedQualities(androidx.camera.core.DynamicRange.SDR)
    }
    if (supported.isEmpty()) return
    TextButton(enabled = enabled, onClick = {
        onSelect(supported[(supported.indexOf(selected) + 1) % supported.size])
    }) { Text("Resolution: ${qualityNames[selected] ?: "auto"}") }
}
