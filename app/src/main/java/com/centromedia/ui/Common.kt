package com.centromedia.ui

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.ImageLoader
import coil.compose.AsyncImage
import coil.decode.VideoFrameDecoder
import com.centromedia.data.Archive
import com.centromedia.data.MediaItem
import com.centromedia.data.Prefs
import com.centromedia.data.formatDuration
import com.centromedia.player.PlayerActivity
import com.centromedia.player.PlayerHub
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

object Img {
    @Volatile private var loader: ImageLoader? = null
    fun get(ctx: Context): ImageLoader = loader ?: synchronized(this) {
        loader ?: ImageLoader.Builder(ctx.applicationContext).components { add(VideoFrameDecoder.Factory()) }.crossfade(true).build().also { loader = it }
    }
}

@Composable
fun Thumb(model: String, modifier: Modifier = Modifier, icon: ImageVector = Icons.Default.Movie) {
    val ctx = LocalContext.current
    val painter = rememberVectorPainter(icon)
    AsyncImage(
        model = model.ifBlank { null }, contentDescription = null, imageLoader = Img.get(ctx),
        placeholder = painter, error = painter, fallback = painter,
        contentScale = ContentScale.Crop, modifier = modifier.clip(RoundedCornerShape(8.dp))
    )
}

@Composable
fun SectionTitle(text: String, modifier: Modifier = Modifier) {
    Text(text, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary, modifier = modifier.padding(vertical = 8.dp))
}

@Composable
fun EmptyState(text: String) {
    Box(Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
        Text(text, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

fun toast(ctx: Context, msg: String) = Toast.makeText(ctx, msg, Toast.LENGTH_LONG).show()

fun openUrl(ctx: Context, url: String) {
    runCatching { ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
        .onFailure { toast(ctx, "No se pudo abrir el enlace") }
}

/** Reproduce un elemento de una lista. Resuelve la URL de Internet Archive si hace falta. */
fun playItems(ctx: Context, scope: CoroutineScope, list: List<MediaItem>, index: Int, shuffle: Boolean = false) {
    val item = list.getOrNull(index) ?: return
    scope.launch {
        val resolved = if (item.uri.isBlank() && item.id.startsWith("ia:")) {
            toast(ctx, "Buscando archivo reproducible…")
            withContext(Dispatchers.IO) { runCatching { Archive.resolve(item) }.getOrNull() }
        } else item
        if (resolved == null || resolved.uri.isBlank()) {
            if (item.webUrl.isNotBlank()) { toast(ctx, "No hay archivo directo; se abre la página original"); openUrl(ctx, item.webUrl) }
            else toast(ctx, "No se puede reproducir este elemento")
            return@launch
        }
        val replaced = list.toMutableList().also { it[index] = resolved }
        val sub = replaced.filter { it.isVideo == resolved.isVideo }
        val idx = sub.indexOfFirst { it.id == resolved.id }.coerceAtLeast(0)
        if (resolved.isVideo) PlayerActivity.launch(ctx, sub, idx)
        else PlayerHub.playList(ctx, sub, idx, shuffle)
    }
}

@Composable
fun PlaylistPicker(prefs: Prefs, item: MediaItem, onDismiss: () -> Unit) {
    val ctx = LocalContext.current
    var names by remember { mutableStateOf(prefs.playlistNames()) }
    var newName by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Agregar a lista") },
        text = {
            Column {
                names.forEach { n ->
                    TextButton(onClick = { prefs.addToPlaylist(n, item); toast(ctx, "Agregado a $n"); onDismiss() }) { Text(n) }
                }
                OutlinedTextField(newName, { newName = it }, label = { Text("Nueva lista") }, singleLine = true)
            }
        },
        confirmButton = {
            TextButton(onClick = {
                if (newName.isNotBlank()) { prefs.createPlaylist(newName.trim()); prefs.addToPlaylist(newName.trim(), item); toast(ctx, "Lista creada"); onDismiss() }
            }) { Text("Crear y agregar") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } }
    )
}

/** Fila estándar: miniatura, título, favorito y menú. */
@Composable
fun ItemRow(
    item: MediaItem, prefs: Prefs, onPlay: () -> Unit,
    onFavChanged: () -> Unit = {}, extraMenu: (@Composable (dismiss: () -> Unit) -> Unit)? = null
) {
    var fav by remember(item.id) { mutableStateOf(prefs.isFavorite(item.id)) }
    var menu by remember { mutableStateOf(false) }
    var picker by remember { mutableStateOf(false) }
    val ctx = LocalContext.current
    Row(
        Modifier.fillMaxWidth().clickable { onPlay() }.padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Thumb(item.thumb, Modifier.size(width = if (item.isVideo) 96.dp else 56.dp, height = 56.dp),
            if (item.isVideo) Icons.Default.Movie else Icons.Default.MusicNote)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(item.title, maxLines = 2, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodyLarge)
            val sub = listOf(item.artist.ifBlank { item.subtitle }, formatDuration(item.durationMs)).filter { it.isNotBlank() }.joinToString(" · ")
            if (sub.isNotBlank()) Text(sub, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        IconButton(onClick = { fav = prefs.toggleFavorite(item); onFavChanged() }) {
            Icon(if (fav) Icons.Default.Star else Icons.Default.StarBorder, "Favorito", tint = if (fav) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Box {
            IconButton(onClick = { menu = true }) { Icon(Icons.Default.MoreVert, "Más") }
            DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                DropdownMenuItem(text = { Text("Agregar a lista…") }, onClick = { menu = false; picker = true })
                if (item.webUrl.startsWith("http")) DropdownMenuItem(text = { Text("Abrir página original") }, onClick = { menu = false; openUrl(ctx, item.webUrl) })
                extraMenu?.invoke { menu = false }
            }
        }
    }
    if (picker) PlaylistPicker(prefs, item) { picker = false }
}

@Composable
fun ChipRow(options: List<String>, selected: String, onSelect: (String) -> Unit) {
    androidx.compose.foundation.lazy.LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp), contentPadding = PaddingValues(vertical = 4.dp)) {
        items(options.size) { i ->
            FilterChip(selected = options[i] == selected, onClick = { onSelect(options[i]) }, label = { Text(options[i]) })
        }
    }
}

@Composable
fun SubTabs(titles: List<String>, selected: Int, onSelect: (Int) -> Unit) {
    ScrollableTabRow(selectedTabIndex = selected, edgePadding = 8.dp, containerColor = MaterialTheme.colorScheme.background) {
        titles.forEachIndexed { i, t -> Tab(selected = selected == i, onClick = { onSelect(i) }, text = { Text(t) }) }
    }
}
