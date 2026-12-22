package com.example.aiphotographydirector.features.sessions

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.aiphotographydirector.data.MediaItem
import com.example.aiphotographydirector.data.local.Session
import com.example.aiphotographydirector.features.gallery.Thumbnail
import com.example.aiphotographydirector.features.gallery.open
import java.text.DateFormat
import java.util.Date

private fun title(s: Session) =
    "${s.category} • ${DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(Date(s.createdAt))}"

@Composable
fun SessionsScreen() {
    val vm: SessionsViewModel = viewModel()
    val context = LocalContext.current
    val sessions by vm.sessions.collectAsState(initial = emptyList())
    var selected by remember { mutableStateOf<Session?>(null) }
    var toDelete by remember { mutableStateOf<Session?>(null) }
    val modifier = Modifier.fillMaxSize().safeDrawingPadding().padding(12.dp)

    val session = selected
    if (session == null) {
        LazyColumn(modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
            item { Text("My sessions", style = MaterialTheme.typography.headlineSmall) }
            if (sessions.isEmpty()) item { Text("Start one from Plan a shoot") }
            items(sessions, key = { it.id }) { s ->
                Card(Modifier.fillMaxWidth().clickable { selected = s }) {
                    Column(Modifier.padding(12.dp)) {
                        Text(title(s))
                        Text("${s.place}, ${s.mode}")
                        TextButton(onClick = { toDelete = s }) { Text("Delete session") }
                    }
                }
            }
        }
    } else {
        BackHandler { selected = null }
        val files by produceState(emptyList<MediaItem>(), session.id) { value = vm.files(session.id) }
        LazyColumn(modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
            item { Text(title(session), style = MaterialTheme.typography.titleLarge) }
            item { Text("${session.place}, ${session.mode}, ${files.size} file(s)") }
            items(files, key = { it.uri.toString() }) { file ->
                Box(Modifier.fillMaxWidth().height(220.dp).clickable { open(context, file) }) { Thumbnail(file) }
            }
        }
    }

    toDelete?.let { s ->
        AlertDialog(
            onDismissRequest = { toDelete = null },
            title = { Text("Delete this session?") },
            text = { Text("Photos and videos stay in your gallery.") },
            confirmButton = { TextButton(onClick = { vm.delete(s); toDelete = null }) { Text("Delete") } },
            dismissButton = { TextButton(onClick = { toDelete = null }) { Text("Cancel") } }
        )
    }
}
