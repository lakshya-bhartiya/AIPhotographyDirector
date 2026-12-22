package com.example.aiphotographydirector.data

import android.content.ContentUris
import android.content.Context
import android.net.Uri
import android.provider.MediaStore

data class MediaItem(val uri: Uri, val isVideo: Boolean, val added: Long)

/** Photos and videos saved by this app, plus the favourites list. */
class MediaRepository(private val context: Context) {
    private val prefs = context.getSharedPreferences("gallery", Context.MODE_PRIVATE)

    fun load(): List<MediaItem> =
        (query(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, "Pictures", false) +
            query(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, "Movies", true))
            .sortedByDescending { it.added }

    private fun query(collection: Uri, root: String, isVideo: Boolean): List<MediaItem> {
        val items = mutableListOf<MediaItem>()
        context.contentResolver.query(
            collection,
            arrayOf(MediaStore.MediaColumns._ID, MediaStore.MediaColumns.DATE_ADDED),
            "${MediaStore.MediaColumns.RELATIVE_PATH} LIKE ?",
            arrayOf("$root/AIPhotographyDirector%"),
            null
        )?.use {
            while (it.moveToNext()) {
                items += MediaItem(ContentUris.withAppendedId(collection, it.getLong(0)), isVideo, it.getLong(1))
            }
        }
        return items
    }

    fun favourites(): Set<String> = prefs.getStringSet("favourites", emptySet()).orEmpty().toSet()

    fun saveFavourites(value: Set<String>) = prefs.edit().putStringSet("favourites", value).apply()

    fun delete(item: MediaItem): Boolean =
        runCatching { context.contentResolver.delete(item.uri, null, null) > 0 }.getOrDefault(false)
}
