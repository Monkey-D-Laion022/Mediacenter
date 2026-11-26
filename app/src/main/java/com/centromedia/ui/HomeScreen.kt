package com.centromedia.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.centromedia.data.Prefs

private data class Tile(val title: String, val desc: String, val icon: ImageVector, val tab: Int, val sub: Int)

@Composable
fun HomeScreen(prefs: Prefs, granted: Boolean, onRequest: () -> Unit, onNav: (Int, Int) -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val tiles = listOf(
        Tile("Mi biblioteca", "Películas y series locales", Icons.Default.VideoLibrary, 1, 0),
        Tile("Jellyfin", "Tu servidor multimedia", Icons.Default.Dns, 1, 1),
        Tile("Música", "Biblioteca, listas, favoritos", Icons.Default.MusicNote, 2, 0),
        Tile("Plataformas gratis", "Servicios legales por país", Icons.Default.Tv, 3, 0),
        Tile("Documentales y cursos", "Contenido libre y educativo", Icons.Default.School, 3, 1),
        Tile("Servidor web", "Reproductor para tu portátil", Icons.Default.Language, 4, 0),
        Tile("Organizador", "Ordena tus archivos sin borrar", Icons.Default.AutoFixHigh, 4, 1)
    )
    var history by remember { mutableStateOf(prefs.history().take(12)) }
    LaunchedEffect(Unit) { history = prefs.history().take(12) }

    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp)) {
        item {
            Text("Centro Media", style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.primary)
            Text("Tu entretenimiento personal: gratis, legal y sin suscripciones.", color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(12.dp))
            if (!granted) {
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp)) {
                        Text("Para ver tus videos y música locales necesito permiso de lectura de medios.")
                        Spacer(Modifier.height(8.dp))
                        Button(onClick = onRequest) { Text("Dar permiso") }
                    }
                }
                Spacer(Modifier.height(12.dp))
            }
        }
        items(tiles.chunked(2)) { pair ->
            Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                pair.forEach { t ->
                    Card(Modifier.weight(1f).clickable { onNav(t.tab, t.sub) }, shape = RoundedCornerShape(14.dp)) {
                        Column(Modifier.padding(14.dp)) {
                            Icon(t.icon, null, tint = MaterialTheme.colorScheme.primary)
                            Spacer(Modifier.height(6.dp))
                            Text(t.title, style = MaterialTheme.typography.titleSmall)
                            Text(t.desc, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
                if (pair.size == 1) Spacer(Modifier.weight(1f))
            }
        }
        if (history.isNotEmpty()) {
            item { SectionTitle("Continuar / reciente", Modifier.padding(top = 12.dp)) }
            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(history, key = { it.id }) { h ->
                        Column(Modifier.width(140.dp).clickable { playItems(ctx, scope, history, history.indexOf(h)) }) {
                            Thumb(h.thumb, Modifier.fillMaxWidth().height(80.dp), if (h.isVideo) Icons.Default.Movie else Icons.Default.MusicNote)
                            Text(h.title, maxLines = 2, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }
        }
    }
}
