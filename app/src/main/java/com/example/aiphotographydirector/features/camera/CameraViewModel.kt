package com.example.aiphotographydirector.features.camera

import android.net.Uri
import androidx.camera.core.ImageCapture
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel

/** Camera screen state that survives configuration changes. */
class CameraViewModel : ViewModel() {
    var videoMode by mutableStateOf(false)
    var flash by mutableStateOf(ImageCapture.FLASH_MODE_OFF)
    var reviewUri by mutableStateOf<Uri?>(null)
}
