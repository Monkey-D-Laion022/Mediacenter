package com.centromedia.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.centromedia.data.Jellyfin
import com.centromedia.data.LocalMedia
import com.centromedia.data.MediaItem
import com.centromedia.data.Prefs
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun LibraryScreen(prefs: Prefs, granted: Boolean, initialSub: Int) {
    var sub by remember { mutableIntStateOf(initialSub) }
    Column(Modifier.fillMaxSize()) {
        SubTabs(listOf("Mi biblioteca", "Jellyfin"), sub) { sub = it }
        if (sub == 0) LocalLibrary(prefs, granted) else JellyfinLibrary(prefs)
    }
}

@Composable
private fun LocalLibrary(prefs: Prefs, granted: Boolean) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var videos by remember { mutableStateOf<List<MediaItem>>(emptyList()) }
    var loading by remember { mutableStateOf(false) }
    var query by remember { mutableStateOf("") }
    var section by remember { mutableStateOf("Todo") }
    var openShow by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(granted) {
        if (granted) {
            loading = true
            videos = withContext(Dispatchers.IO) { LocalMedia.videos(ctx) }
            loading = false
        }
    }
    val filtered = remember(videos, query) {
        if (query.isBlank()) videos else videos.filter { (it.title + " " + it.folder).contains(query, ignoreCase = true) }
    }
    val grouped = remember(filtered) { LocalMedia.groupVideos(filtered) }
    val shows = grouped.first
    val movies = grouped.second

    val showName = openShow
    if (showName != null) {
        val eps = shows[showName] ?: emptyList()
        Column(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { openShow = null }) { Icon(Icons.Default.ArrowBack, "Volver") }
                Text(showName, style = MaterialTheme.typography.titleLarge)
            }
            LazyColumn {
                val seasons = eps.groupBy { LocalMedia.parseEpisode(it.title + ".x")?.season ?: 0 }.toSortedMap()
                seasons.forEach { (s, list) ->
                    item { SectionTitle("Temporada $s") }
                    items(list, key = { it.id }) { ep -> ItemRow(ep, prefs, onPlay = { playItems(ctx, scope, eps, eps.indexOf(ep)) }) }
                }
            }
        }
        return
    }

    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        OutlinedTextField(query, { query = it }, Modifier.fillMaxWidth().padding(top = 8.dp), singleLine = true,
            leadingIcon = { Icon(Icons.Default.Search, null) }, placeholder = { Text("Buscar películas, series, videos…") })
        ChipRow(listOf("Todo", "Series", "Películas y videos"), section) { section = it }
        when {
            !granted -> EmptyState("Falta el permiso para leer tus videos.")
            loading -> Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            videos.isEmpty() -> EmptyState("No se encontraron videos en este dispositivo.")
            else -> LazyVerticalGrid(GridCells.Adaptive(150.dp), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (section != "Películas y videos") {
                    items(shows.keys.toList(), key = { "s:$it" }) { name ->
                        val eps = shows[name].orEmpty()
                        PosterCard(eps.firstOrNull()?.thumb ?: "", name, "${eps.size} episodios · serie") { openShow = name }
                    }
                }
                if (section != "Series") {
                    items(movies, key = { it.id }) { m ->
                        PosterCard(m.thumb, m.title, m.folder) { playItems(ctx, scope, movies, movies.indexOf(m)) }
                    }
                }
            }
        }
    }
}

@Composable
fun PosterCard(thumb: String, title: String, subtitle: String, onClick: () -> Unit) {
    Column(Modifier.clickable { onClick() }) {
        Thumb(thumb, Modifier.fillMaxWidth().aspectRatio(16f / 10f))
        Text(title, maxLines = 2, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(top = 4.dp))
        if (subtitle.isNotBlank()) Text(subtitle, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun JellyfinLibrary(prefs: Prefs) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var loggedIn by remember { mutableStateOf(Jellyfin.isLoggedIn(prefs)) }
    var url by remember { mutableStateOf(prefs.jellyfinUrl.ifBlank { "http://192.168.0.10:8096" }) }
    var user by remember { mutableStateOf(prefs.jellyfinUser) }
    var pass by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf("") }

    if (!loggedIn) {
        Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Conectar con tu servidor Jellyfin", style = MaterialTheme.typography.titleMedium)
            Text("Instalá Jellyfin en tu PC/NAS (gratis, código abierto), agregá tus carpetas de películas, series y videos propios y conectate desde acá. Jellyfin se encarga de carátulas, sinopsis, temporadas y géneros.",
                color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
            OutlinedTextField(url, { url = it }, Modifier.fillMaxWidth(), label = { Text("Dirección del servidor") }, singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri))
            OutlinedTextField(user, { user = it }, Modifier.fillMaxWidth(), label = { Text("Usuario") }, singleLine = true)
            OutlinedTextField(pass, { pass = it }, Modifier.fillMaxWidth(), label = { Text("Contraseña") }, singleLine = true, visualTransformation = PasswordVisualTransformation())
            if (error.isNotBlank()) Text(error, color = MaterialTheme.colorScheme.error)
            Button(enabled = !busy && url.isNotBlank() && user.isNotBlank(), onClick = {
                busy = true; error = ""
                scope.launch {
                    val r = withContext(Dispatchers.IO) { Jellyfin.login(prefs, url, user, pass) }
                    busy = false
                    if (r.isSuccess) loggedIn = true else error = "No se pudo conectar: ${r.exceptionOrNull()?.message ?: "error"}"
                }
            }) { Text(if (busy) "Conectando…" else "Conectar") }
        }
        return
    }

    var stack by remember { mutableStateOf(listOf<Pair<String?, String>>(null to "Bibliotecas")) }
    var items by remember { mutableStateOf<List<MediaItem>>(emptyList()) }
    var libs by remember { mutableStateOf<List<Jellyfin.Library>>(emptyList()) }
    var query by remember { mutableStateOf("") }
    var genre by remember { mutableStateOf("") }
    var loading by remember { mutableStateOf(false) }
    var err by remember { mutableStateOf("") }

    fun load() {
        scope.launch {
            loading = true; err = ""
            val top = stack.last()
            val r = withContext(Dispatchers.IO) {
                runCatching {
                    if (top.first == null && query.isBlank() && genre.isBlank()) {
                        libs = Jellyfin.libraries(prefs); emptyList()
                    } else Jellyfin.items(prefs, top.first, query, genre)
                }
            }
            loading = false
            r.onSuccess { items = it }.onFailure { err = "Error: ${it.message}" }
        }
    }
    LaunchedEffect(stack, query, genre) { load() }

    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (stack.size > 1) IconButton(onClick = { stack = stack.dropLast(1) }) { Icon(Icons.Default.ArrowBack, "Volver") }
            Text(stack.last().second, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            TextButton(onClick = { Jellyfin.logout(prefs); loggedIn = false }) { Text("Salir") }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(query, { query = it }, Modifier.weight(2f), singleLine = true, placeholder = { Text("Buscar") }, leadingIcon = { Icon(Icons.Default.Search, null) })
            OutlinedTextField(genre, { genre = it }, Modifier.weight(1.3f), singleLine = true, placeholder = { Text("Género") })
        }
        if (err.isNotBlank()) Text(err, color = MaterialTheme.colorScheme.error)
        if (loading) LinearProgressIndicator(Modifier.fillMaxWidth())
        LazyColumn(Modifier.fillMaxSize()) {
            if (stack.last().first == null && query.isBlank() && genre.isBlank()) {
                items(libs, key = { it.id }) { l ->
                    ListItem(headlineContent = { Text(l.name) }, supportingContent = { Text(l.type) },
                        leadingContent = { Icon(Icons.Default.Folder, null) },
                        modifier = Modifier.clickable { stack = stack + (l.id to l.name) })
                }
            } else {
                items(items, key = { it.id }) { m ->
                    if (m.category == "folder" || m.uri.isBlank()) {
                        ListItem(headlineContent = { Text(m.title) }, supportingContent = { if (m.subtitle.isNotBlank()) Text(m.subtitle) },
                            leadingContent = { Thumb(m.thumb, Modifier.size(48.dp), Icons.Default.Folder) },
                            modifier = Modifier.clickable { query = ""; genre = ""; stack = stack + (m.id.removePrefix("jf:") to m.title) })
                    } else {
                        val playable = items.filter { it.uri.isNotBlank() }
                        ItemRow(m, prefs, onPlay = { playItems(ctx, scope, playable, playable.indexOf(m)) })
                    }
                }
            }
        }
    }
}
