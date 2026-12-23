package com.example.aiphotographydirector.features.settings

import android.app.Application
import android.content.Context
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.aiphotographydirector.data.PreferencesRepository
import com.example.aiphotographydirector.data.UserPrefs
import com.example.aiphotographydirector.data.local.AppDatabase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class SettingsViewModel(app: Application) : AndroidViewModel(app) {
    private val repository = PreferencesRepository(app)
    val prefs = repository.prefs

    fun save(value: UserPrefs) {
        viewModelScope.launch { repository.save(value) }
    }

    /** Removes sessions, favourites and preferences. Photos and videos are kept. */
    fun clearData(onDone: () -> Unit) {
        viewModelScope.launch {
            val app = getApplication<Application>()
            withContext(Dispatchers.IO) { AppDatabase.get(app).clearAllTables() }
            app.getSharedPreferences("gallery", Context.MODE_PRIVATE).edit().clear().apply()
            repository.clear()
            onDone()
        }
    }
}
