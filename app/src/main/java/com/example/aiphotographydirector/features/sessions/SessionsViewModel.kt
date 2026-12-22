package com.example.aiphotographydirector.features.sessions

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.aiphotographydirector.data.MediaItem
import com.example.aiphotographydirector.data.MediaRepository
import com.example.aiphotographydirector.data.local.AppDatabase
import com.example.aiphotographydirector.data.local.Session
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class SessionsViewModel(app: Application) : AndroidViewModel(app) {
    private val dao = AppDatabase.get(app).sessionDao()
    private val media = MediaRepository(app)
    val sessions = dao.sessions()

    fun start(category: String, place: String, mode: String, onReady: (Long) -> Unit) {
        viewModelScope.launch {
            onReady(dao.insert(Session(category = category, place = place, mode = mode)))
        }
    }

    /** Files of a session that still exist on the phone. */
    suspend fun files(id: Long): List<MediaItem> {
        val uris = dao.captureUris(id).toSet()
        return withContext(Dispatchers.IO) { media.load().filter { it.uri.toString() in uris } }
    }

    fun delete(session: Session) {
        viewModelScope.launch { dao.delete(session) }
    }
}
