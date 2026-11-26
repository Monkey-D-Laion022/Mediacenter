package com.centromedia.ui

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
import androidx.compose.ui.unit.dp
import com.centromedia.data.Archive
import com.centromedia.data.Catalog
import com.centromedia.data.MediaItem
import com.centromedia.data.Prefs
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun ExploreScreen(prefs: Prefs, initialSub: Int) {
    var sub by remember { mutableIntStateOf(initialSub) }
    Column(Modifier.fillMaxSize()) {
        SubTabs(listOf("Plataformas gratis", "Documentales y cursos", "Fuentes educativas", "Favoritos"), sub) { sub = it }
        when (sub) {
            0 -> PlatformsTab(prefs)
            1 -> ArchiveTab(prefs)
            2 -> SourcesTab()
            else -> FavoritesTab(prefs)
        }
    }
}

@Composable
private fun PlatformsTab(prefs: Prefs) {
    val ctx = LocalContext.current
    var region by remember { mutableStateOf(prefs.region) }
    val labels = Catalog.regions.map { it.second }
    val list = remember(region) { Catalog.platformsFor(region) }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            Text("Servicios oficiales, gratuitos y legales. Elegí tu país:", color = MaterialTheme.colorScheme.onSurfaceVariant)
            ChipRow(labels, Catalog.regions.first { it.first == region }.second) { l ->
                region = Catalog.regions.first { it.second == l }.first; prefs.region = region
            }
            Text("La disponibilidad y el catálogo cambian según el país y el momento: confirmá siempre en el sitio oficial.",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        items(list, key = { it.name }) { p ->
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(p.name, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                        if (p.official) AssistChip(onClick = {}, label = { Text("Oficial") })
                    }
                    Text(p.content)
                    Text("Registro: ${p.registration}", style = MaterialTheme.typography.bodySmall)
                    Text("Limitaciones: ${p.limits}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    TextButton(onClick = { openUrl(ctx, p.url) }) { Icon(Icons.Default.OpenInNew, null); Spacer(Modifier.width(6.dp)); Text("Abrir sitio oficial") }
                }
            }
        }
    }
}

@Composable
private fun ArchiveTab(prefs: Prefs) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var cat by remember { mutableStateOf(Archive.categories.first()) }
    var query by remember { mutableStateOf("") }
    var lang by remember { mutableStateOf(Archive.languages.first()) }
    var dur by remember { mutableStateOf(Archive.durations.first()) }
    var results by remember { mutableStateOf<List<MediaItem>>(emptyList()) }
    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf("") }
    var page by remember { mutableIntStateOf(1) }

    fun search(reset: Boolean) {
        if (reset) page = 1
        scope.launch {
            loading = true; error = ""
            val r = withContext(Dispatchers.IO) { runCatching { Archive.search(cat, query, lang.second, page) } }
            loading = false
            r.onSuccess { results = if (reset) it else results + it }.onFailure { error = "No se pudo buscar: ${it.message}" }
        }
    }
    LaunchedEffect(cat, lang) { search(true) }

    val shown = remember(results, dur) { Archive.filterDuration(results, dur.second) }

    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        ChipRow(Archive.categories.map { it.label }, cat.label) { l -> cat = Archive.categories.first { it.label == l } }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(query, { query = it }, Modifier.weight(1f), singleLine = true, placeholder = { Text("Tema, título o autor") },
                leadingIcon = { Icon(Icons.Default.Search, null) })
            Button(onClick = { search(true) }) { Text("Buscar") }
        }
        ChipRow(Archive.languages.map { it.first }, lang.first) { l -> lang = Archive.languages.first { it.first == l } }
        ChipRow(Archive.durations.map { it.first }, dur.first) { l -> dur = Archive.durations.first { it.first == l } }
        Text("Fuente: Internet Archive (dominio público y licencias libres).", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (loading) LinearProgressIndicator(Modifier.fillMaxWidth())
        if (error.isNotBlank()) Text(error, color = MaterialTheme.colorScheme.error)
        LazyColumn(Modifier.fillMaxSize()) {
            items(shown, key = { it.id }) { m ->
                ItemRow(m, prefs, onPlay = { playItems(ctx, scope, shown, shown.indexOf(m)) })
            }
            item {
                if (results.isNotEmpty()) TextButton(onClick = { page++; search(false) }, Modifier.fillMaxWidth()) { Text("Cargar más") }
                if (!loading && shown.isEmpty()) EmptyState("Sin resultados con estos filtros.")
            }
        }
    }
}

@Composable
private fun SourcesTab() {
    val ctx = LocalContext.current
    val cats = remember { listOf("Todas") + Catalog.education.map { it.category }.distinct() }
    val durs = remember { listOf("Todas") + Catalog.education.map { it.duration }.distinct() }
    var cat by remember { mutableStateOf("Todas") }
    var d by remember { mutableStateOf("Todas") }
    val list = Catalog.education.filter { (cat == "Todas" || it.category == cat) && (d == "Todas" || it.duration == d) }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        item {
            Text("Categoría", style = MaterialTheme.typography.labelMedium); ChipRow(cats, cat) { cat = it }
            Text("Duración", style = MaterialTheme.typography.labelMedium); ChipRow(durs, d) { d = it }
        }
        items(list, key = { it.name }) { s ->
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(s.name, style = MaterialTheme.typography.titleMedium)
                    Text(s.description)
                    Text("${s.category} · ${s.language} · ${s.duration}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    TextButton(onClick = { openUrl(ctx, s.url) }) { Icon(Icons.Default.OpenInNew, null); Spacer(Modifier.width(6.dp)); Text("Ir a la fuente original") }
                }
            }
        }
        if (list.isEmpty()) item { EmptyState("Nada con esos filtros.") }
    }
}

@Composable
private fun FavoritesTab(prefs: Prefs) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var refresh by remember { mutableIntStateOf(0) }
    key(refresh) {
        val favs = prefs.favorites()
        if (favs.isEmpty()) EmptyState("Marcá contenido con ★ para guardarlo acá.")
        else LazyColumn(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
            items(favs, key = { it.id }) { m ->
                ItemRow(m, prefs, onPlay = { playItems(ctx, scope, favs, favs.indexOf(m)) }, onFavChanged = { refresh++ })
            }
        }
    }
}
