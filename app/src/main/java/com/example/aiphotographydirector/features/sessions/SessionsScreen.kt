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
import com.example.aiphotographydirector.features.review.Report
import com.example.aiphotographydirector.features.review.analyze
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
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
        val scope = rememberCoroutineScope()
        var best by remember(session.id) { mutableStateOf<Pair<MediaItem, Report>?>(null) }
        var status by remember(session.id) { mutableStateOf("") }
        LazyColumn(modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
            item { Text(title(session), style = MaterialTheme.typography.titleLarge) }
            item { Text("${session.place}, ${session.mode}, ${files.size} file(s)") }
            item {
                Button(enabled = files.any { !it.isVideo } && status != "Checking...", onClick = {
                    status = "Checking..."
                    scope.launch {
                        best = withContext(Dispatchers.Default) {
                            files.filterNot { it.isVideo }.mapNotNull { file ->
                                runCatching { analyze(context, file.uri) }.getOrNull()?.let { file to it }
                            }.maxByOrNull { it.second.score }
                        }
                        status = if (best == null) "Could not check these photos" else ""
                    }
                }) { Text("Pick best photo") }
                if (status.isNotEmpty()) Text(status)
            }
            items(files, key = { it.uri.toString() }) { file ->
                best?.takeIf { it.first == file }?.let { Text("★ Best shot\n${it.second.text}") }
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
