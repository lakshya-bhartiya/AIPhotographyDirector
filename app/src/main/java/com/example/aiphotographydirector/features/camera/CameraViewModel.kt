package com.example.aiphotographydirector.features.camera

import android.app.Application
import android.net.Uri
import androidx.camera.core.ImageCapture
import androidx.camera.video.Quality
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.SavedStateHandle
import com.example.aiphotographydirector.data.local.AppDatabase
import com.example.aiphotographydirector.data.local.Capture
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

// Outlives the screen, so a video that finishes after Back is still recorded.
private val saveScope = CoroutineScope(Dispatchers.IO)

/** Camera screen state that survives configuration changes. */
class CameraViewModel(app: Application, handle: SavedStateHandle) : AndroidViewModel(app) {
    var videoMode by mutableStateOf(false)
    var flash by mutableStateOf(ImageCapture.FLASH_MODE_OFF)
    var timer by mutableStateOf(0)
    var quality by mutableStateOf<Quality?>(null)
    var reviewUri by mutableStateOf<Uri?>(null)

    private val sessionId: Long = handle["session"] ?: -1L
    private val dao = AppDatabase.get(app).sessionDao()

    fun addCapture(uri: Uri) {
        if (sessionId > 0) saveScope.launch {
            // The session may have been deleted meanwhile.
            runCatching { dao.insert(Capture(uri.toString(), sessionId)) }
        }
    }
}
