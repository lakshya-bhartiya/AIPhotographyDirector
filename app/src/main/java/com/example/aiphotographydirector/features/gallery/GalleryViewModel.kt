package com.example.aiphotographydirector.features.gallery

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.aiphotographydirector.data.MediaItem
import com.example.aiphotographydirector.data.MediaRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class GalleryViewModel(app: Application) : AndroidViewModel(app) {
    private val repository = MediaRepository(app)

    var items by mutableStateOf<List<MediaItem>>(emptyList())
        private set
    var favourites by mutableStateOf(repository.favourites())
        private set

    fun load() {
        viewModelScope.launch {
            items = withContext(Dispatchers.IO) { repository.load() }
        }
    }

    fun toggleFavourite(item: MediaItem) {
        val key = item.uri.toString()
        favourites = if (key in favourites) favourites - key else favourites + key
        repository.saveFavourites(favourites)
    }

    fun delete(item: MediaItem, onFailed: () -> Unit) {
        viewModelScope.launch {
            if (withContext(Dispatchers.IO) { repository.delete(item) }) {
                if (item.uri.toString() in favourites) toggleFavourite(item)
                load()
            } else onFailed()
        }
    }
}
