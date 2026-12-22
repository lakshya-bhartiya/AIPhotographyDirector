package com.example.aiphotographydirector.features.gallery

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.util.Size
import android.widget.Toast
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.aiphotographydirector.data.MediaItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun GalleryScreen() {
    val vm: GalleryViewModel = viewModel()
    val context = LocalContext.current
    var onlyFavourites by remember { mutableStateOf(false) }
    var toDelete by remember { mutableStateOf<MediaItem?>(null) }

    // Reload when coming back, in case something changed outside the app.
    LifecycleResumeEffect(Unit) {
        vm.load()
        onPauseOrDispose { }
    }

    val shown = if (onlyFavourites) vm.items.filter { it.uri.toString() in vm.favourites } else vm.items

    Column(Modifier.fillMaxSize().safeDrawingPadding().padding(8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("My gallery", style = MaterialTheme.typography.headlineSmall, modifier = Modifier.weight(1f))
            TextButton(onClick = { onlyFavourites = !onlyFavourites }) {
                Text(if (onlyFavourites) "Show all" else "Favourites")
            }
        }
        if (shown.isEmpty()) Text("Nothing here yet")
        LazyVerticalGrid(GridCells.Adaptive(150.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(shown, key = { it.uri.toString() }) { item ->
                Column {
                    Box(Modifier.aspectRatio(1f).clickable { open(context, item) }) {
                        Thumbnail(item)
                        if (item.isVideo) Badge(Modifier.align(Alignment.BottomStart)) { Text("VIDEO") }
                    }
                    Row {
                        TextButton(onClick = { vm.toggleFavourite(item) }) {
                            Text(if (item.uri.toString() in vm.favourites) "★" else "☆")
                        }
                        TextButton(onClick = { toDelete = item }) { Text("Delete") }
                    }
                }
            }
        }
    }

    toDelete?.let { item ->
        AlertDialog(
            onDismissRequest = { toDelete = null },
            title = { Text("Delete this file?") },
            text = { Text("It will be removed from your phone permanently.") },
            confirmButton = {
                TextButton(onClick = {
                    vm.delete(item) { Toast.makeText(context, "Could not delete", Toast.LENGTH_SHORT).show() }
                    toDelete = null
                }) { Text("Delete") }
            },
            dismissButton = { TextButton(onClick = { toDelete = null }) { Text("Cancel") } }
        )
    }
}

@Composable
internal fun Thumbnail(item: MediaItem) {
    val context = LocalContext.current
    val bitmap by produceState<Bitmap?>(null, item.uri) {
        value = withContext(Dispatchers.IO) {
            runCatching { context.contentResolver.loadThumbnail(item.uri, Size(400, 400), null) }.getOrNull()
        }
    }
    bitmap?.let {
        Image(it.asImageBitmap(), "Saved media", Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
    }
}

internal fun open(context: Context, item: MediaItem) {
    val intent = Intent(Intent.ACTION_VIEW)
        .setDataAndType(item.uri, if (item.isVideo) "video/*" else "image/*")
        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    runCatching { context.startActivity(intent) }
        .onFailure { Toast.makeText(context, "No app can open this", Toast.LENGTH_SHORT).show() }
}
