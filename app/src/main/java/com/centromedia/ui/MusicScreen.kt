package com.centromedia.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.centromedia.data.LocalMedia
import com.centromedia.data.MediaItem
import com.centromedia.data.Prefs
import com.centromedia.player.PlayerHub
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

@Composable
fun MusicScreen(prefs: Prefs, granted: Boolean) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var songs by remember { mutableStateOf<List<MediaItem>>(emptyList()) }
    var tab by remember { mutableIntStateOf(0) }
    var query by remember { mutableStateOf("") }
    var drill by remember { mutableStateOf<Pair<String, List<MediaItem>>?>(null) }
    var refresh by remember { mutableIntStateOf(0) }
    var newListDialog by remember { mutableStateOf(false) }
    var newListName by remember { mutableStateOf("") }
    var openList by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(granted) { if (granted) songs = withContext(Dispatchers.IO) { LocalMedia.audio(ctx) } }

    val filtered = remember(songs, query) {
        if (query.isBlank()) songs else songs.filter { "${it.title} ${it.artist} ${it.album}".contains(query, ignoreCase = true) }
    }
    val titles = listOf("Canciones", "Artistas", "Álbumes", "Listas", "Favoritos", "Historial")

    Column(Modifier.fillMaxSize()) {
        SubTabs(titles, tab) { tab = it; drill = null; openList = null }
        val d = drill
        val ol = openList
        Column(Modifier.weight(1f).padding(horizontal = 16.dp)) {
            if (tab <= 2 && d == null) {
                OutlinedTextField(query, { query = it }, Modifier.fillMaxWidth().padding(top = 8.dp), singleLine = true,
                    leadingIcon = { Icon(Icons.Default.Search, null) }, placeholder = { Text("Buscar canciones, artistas, álbumes") })
                Row(Modifier.padding(vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(enabled = filtered.isNotEmpty(), onClick = { playItems(ctx, scope, filtered, 0, shuffle = true) }) {
                        Icon(Icons.Default.Shuffle, null); Spacer(Modifier.width(6.dp)); Text("Aleatorio")
                    }
                    OutlinedButton(enabled = filtered.isNotEmpty(), onClick = { playItems(ctx, scope, filtered, 0) }) {
                        Icon(Icons.Default.PlayArrow, null); Spacer(Modifier.width(6.dp)); Text("Reproducir")
                    }
                }
            }
            if (!granted) { EmptyState("Falta el permiso para leer tu música.") }
            else if (d != null) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { drill = null }) { Icon(Icons.Default.ArrowBack, "Volver") }
                    Text(d.first, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    TextButton(onClick = { playItems(ctx, scope, d.second, 0, shuffle = true) }) { Text("Aleatorio") }
                }
                SongList(d.second, prefs) { refresh++ }
            } else when (tab) {
                0 -> if (filtered.isEmpty()) EmptyState("No hay música para mostrar.") else SongList(filtered, prefs) { refresh++ }
                1 -> GroupList(filtered.groupBy { it.artist.ifBlank { "Artista desconocido" } }.toSortedMap(String.CASE_INSENSITIVE_ORDER), "canciones") { k, v -> drill = k to v }
                2 -> GroupList(filtered.groupBy { it.album.ifBlank { "Álbum desconocido" } }.toSortedMap(String.CASE_INSENSITIVE_ORDER), "canciones") { k, v -> drill = k to v }
                3 -> {
                    key(refresh) {
                        if (ol == null) {
                            Row(Modifier.padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                                Text("Mis listas", Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                                Button(onClick = { newListDialog = true }) { Icon(Icons.Default.Add, null); Text("Nueva") }
                            }
                            val names = prefs.playlistNames()
                            if (names.isEmpty()) EmptyState("Todavía no tenés listas. Creá una o agregá canciones desde el menú ⋮.")
                            LazyColumn { items(names) { n ->
                                ListItem(headlineContent = { Text(n) }, supportingContent = { Text("${prefs.playlist(n).size} elementos") },
                                    leadingContent = { Icon(Icons.Default.QueueMusic, null) },
                                    trailingContent = { IconButton(onClick = { prefs.deletePlaylist(n); refresh++ }) { Icon(Icons.Default.Delete, "Borrar lista") } },
                                    modifier = Modifier.clickable { openList = n })
                            } }
                        } else {
                            val list = prefs.playlist(ol)
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconButton(onClick = { openList = null }) { Icon(Icons.Default.ArrowBack, "Volver") }
                                Text(ol, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                                TextButton(enabled = list.isNotEmpty(), onClick = { playItems(ctx, scope, list, 0, shuffle = true) }) { Text("Aleatorio") }
                            }
                            if (list.isEmpty()) EmptyState("Lista vacía.")
                            LazyColumn { items(list, key = { it.id }) { m ->
                                ItemRow(m, prefs, onPlay = { playItems(ctx, scope, list, list.indexOf(m)) }, extraMenu = { dismiss ->
                                    DropdownMenuItem(text = { Text("Quitar de la lista") }, onClick = { prefs.removeFromPlaylist(ol, m.id); dismiss(); refresh++ })
                                })
                            } }
                        }
                    }
                }
                4 -> key(refresh) {
                    val favs = prefs.favorites().filter { !it.isVideo || it.id.startsWith("a:") || it.id.startsWith("ia:") }
                    if (favs.isEmpty()) EmptyState("Marcá canciones con ★ para verlas acá.") else SongList(favs, prefs) { refresh++ }
                }
                else -> key(refresh) {
                    val hist = prefs.history().filter { !it.isVideo }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Reproducido recientemente", Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                        TextButton(onClick = { prefs.clearHistory(); refresh++ }) { Text("Borrar") }
                    }
                    if (hist.isEmpty()) EmptyState("Sin historial todavía.") else SongList(hist, prefs) { refresh++ }
                }
            }
        }
        NowPlayingBar()
    }

    if (newListDialog) {
        AlertDialog(onDismissRequest = { newListDialog = false }, title = { Text("Nueva lista") },
            text = { OutlinedTextField(newListName, { newListName = it }, singleLine = true, label = { Text("Nombre") }) },
            confirmButton = { TextButton(onClick = { prefs.createPlaylist(newListName.trim()); newListName = ""; newListDialog = false; refresh++ }) { Text("Crear") } },
            dismissButton = { TextButton(onClick = { newListDialog = false }) { Text("Cancelar") } })
    }
}

@Composable
private fun SongList(list: List<MediaItem>, prefs: Prefs, onChanged: () -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    LazyColumn(Modifier.fillMaxSize()) {
        items(list, key = { it.id }) { m ->
            ItemRow(m, prefs, onPlay = { playItems(ctx, scope, list, list.indexOf(m)) }, onFavChanged = onChanged)
        }
    }
}

@Composable
private fun GroupList(groups: Map<String, List<MediaItem>>, unit: String, onOpen: (String, List<MediaItem>) -> Unit) {
    if (groups.isEmpty()) { EmptyState("No hay música para mostrar."); return }
    LazyColumn(Modifier.fillMaxSize()) {
        items(groups.entries.toList(), key = { it.key }) { e ->
            ListItem(headlineContent = { Text(e.key, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                supportingContent = { Text("${e.value.size} $unit") },
                leadingContent = { Thumb(e.value.first().thumb, Modifier.size(48.dp), Icons.Default.MusicNote) },
                modifier = Modifier.clickable { onOpen(e.key, e.value) })
        }
    }
}

/** Mini reproductor: muestra lo que suena y permite pausar / saltar. */
@Composable
private fun NowPlayingBar() {
    var title by remember { mutableStateOf("") }
    var artist by remember { mutableStateOf("") }
    var playing by remember { mutableStateOf(false) }
    var has by remember { mutableStateOf(false) }
    var shuffle by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        while (true) {
            val c = PlayerHub.current()
            has = c != null && c.mediaItemCount > 0
            if (c != null) {
                title = c.mediaMetadata.title?.toString().orEmpty()
                artist = c.mediaMetadata.artist?.toString().orEmpty()
                playing = c.isPlaying
                shuffle = c.shuffleModeEnabled
            }
            delay(500)
        }
    }
    if (!has) return
    Surface(tonalElevation = 3.dp, modifier = Modifier.fillMaxWidth()) {
        Row(Modifier.padding(horizontal = 12.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(title, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodyMedium)
                Text(artist, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            IconButton(onClick = { PlayerHub.current()?.let { it.shuffleModeEnabled = !it.shuffleModeEnabled } }) {
                Icon(Icons.Default.Shuffle, "Aleatorio", tint = if (shuffle) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
            }
            IconButton(onClick = { PlayerHub.current()?.seekToPreviousMediaItem() }) { Icon(Icons.Default.SkipPrevious, "Anterior") }
            IconButton(onClick = { PlayerHub.current()?.let { if (it.isPlaying) it.pause() else it.play() } }) {
                Icon(if (playing) Icons.Default.Pause else Icons.Default.PlayArrow, "Reproducir/Pausar")
            }
            IconButton(onClick = { PlayerHub.current()?.seekToNextMediaItem() }) { Icon(Icons.Default.SkipNext, "Siguiente") }
        }
    }
}
