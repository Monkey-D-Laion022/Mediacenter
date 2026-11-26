package com.centromedia.ui

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.centromedia.data.Catalog
import com.centromedia.data.Prefs
import com.centromedia.organizer.OrganizeWorker
import com.centromedia.organizer.Organizer
import com.centromedia.server.ServerService
import com.centromedia.server.ServerState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun ToolsScreen(prefs: Prefs, initialSub: Int) {
    var sub by remember { mutableIntStateOf(initialSub) }
    Column(Modifier.fillMaxSize()) {
        SubTabs(listOf("Servidor web", "Organizador", "Ajustes"), sub) { sub = it }
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            when (sub) {
                0 -> WebServerTab()
                1 -> OrganizerTab(prefs)
                else -> SettingsTab(prefs)
            }
        }
    }
}

@Composable
private fun WebServerTab() {
    val ctx = LocalContext.current
    Text("Reproductor web para tu portátil", style = MaterialTheme.typography.titleMedium)
    Text("Convierte tu celular en un servidor local: abrís una dirección en el navegador de tu portátil (misma red Wi-Fi) y reproducís tus videos y música con un reproductor moderno: búsqueda, favoritos, listas, aleatorio, subtítulos .srt/.vtt, pantalla completa, volumen y continuidad de reproducción.",
        color = MaterialTheme.colorScheme.onSurfaceVariant)
    if (ServerState.running) {
        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Servidor activo", color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.titleSmall)
                Text("Abrí en tu portátil:")
                SelectionContainer { Text(ServerState.url, style = MaterialTheme.typography.headlineSmall) }
                Text("PIN:  ${ServerState.pin}", style = MaterialTheme.typography.titleLarge)
            }
        }
        Button(onClick = { ServerService.stop(ctx) }) { Text("Detener servidor") }
    } else {
        if (ServerState.error.isNotBlank()) Text(ServerState.error, color = MaterialTheme.colorScheme.error)
        Button(onClick = { ServerService.start(ctx) }) { Text("Iniciar servidor") }
    }
    Text("Cómo usarlo", style = MaterialTheme.typography.titleSmall)
    Text("1. Conectá el celular y el portátil a la misma red Wi-Fi.\n2. Tocá «Iniciar servidor».\n3. En el portátil abrí la dirección que aparece y escribí el PIN.\n4. Elegí un video o canción. Para detenerlo, tocá «Detener servidor».\n\nEl servidor solo funciona en tu red local y está protegido con PIN. Algunos formatos (p. ej. MKV) pueden no reproducirse en el navegador.",
        style = MaterialTheme.typography.bodyMedium)
}

@Composable
private fun OrganizerTab(prefs: Prefs) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var tree by remember { mutableStateOf(prefs.organizerTree) }
    var auto by remember { mutableStateOf(prefs.autoOrganize) }
    var running by remember { mutableStateOf(false) }
    var progress by remember { mutableStateOf("") }
    var report by remember { mutableStateOf(prefs.lastOrganizeReport) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri: Uri? ->
        if (uri != null) {
            runCatching {
                ctx.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION)
            }
            tree = uri.toString(); prefs.organizerTree = tree
        }
    }

    Text("Organizador automático", style = MaterialTheme.typography.titleMedium)
    Text("Detecta películas, series, música y videos de una carpeta, los copia ordenados en «${Organizer.OUT}/» con nombres limpios, detecta duplicados y (opcional) descarga carátulas y sinopsis. Nunca borra ni mueve tus originales.",
        color = MaterialTheme.colorScheme.onSurfaceVariant)
    Text("Estructura: Películas/Título (Año) · Series/Serie/Temporada 01 · Música/Artista/Álbum · Videos", style = MaterialTheme.typography.bodySmall)
    OutlinedButton(onClick = { picker.launch(null) }) { Text(if (tree.isBlank()) "Elegir carpeta" else "Cambiar carpeta") }
    if (tree.isNotBlank()) Text(Uri.decode(tree).substringAfterLast(':'), style = MaterialTheme.typography.bodySmall)
    Button(enabled = tree.isNotBlank() && !running, onClick = {
        running = true; report = ""
        scope.launch {
            val r = withContext(Dispatchers.IO) {
                runCatching { Organizer.run(ctx, Uri.parse(tree)) { p -> progress = p } }
            }
            running = false
            report = r.fold({ it.report() }, { "Error: ${it.message}" })
            prefs.lastOrganizeReport = report
        }
    }) { Text(if (running) "Organizando…" else "Organizar ahora") }
    if (running) { LinearProgressIndicator(Modifier.fillMaxWidth()); Text(progress, style = MaterialTheme.typography.bodySmall) }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Switch(checked = auto, enabled = tree.isNotBlank(), onCheckedChange = {
            auto = it; prefs.autoOrganize = it; OrganizeWorker.schedule(ctx, it)
        })
        Spacer(Modifier.width(8.dp))
        Text("Actualizar la biblioteca automáticamente (cada 12 h)")
    }
    if (report.isNotBlank()) {
        Card(Modifier.fillMaxWidth()) { Text(report, Modifier.padding(12.dp), style = MaterialTheme.typography.bodySmall) }
    }
    if (prefs.tmdbKey.isBlank()) Text("Tip: cargá tu clave de TMDB en Ajustes para descargar carátulas y sinopsis.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
private fun SettingsTab(prefs: Prefs) {
    var tmdb by remember { mutableStateOf(prefs.tmdbKey) }
    var region by remember { mutableStateOf(prefs.region) }
    val ctx = LocalContext.current
    Text("Ajustes", style = MaterialTheme.typography.titleMedium)
    OutlinedTextField(tmdb, { tmdb = it; prefs.tmdbKey = it }, Modifier.fillMaxWidth(), singleLine = true,
        label = { Text("Clave de TMDB (opcional)") }, visualTransformation = PasswordVisualTransformation(),
        supportingText = { Text("Se guarda solo en este dispositivo. Se usa para descargar carátulas y sinopsis (fuente autorizada: themoviedb.org).") })
    Text("País para el catálogo de plataformas", style = MaterialTheme.typography.labelMedium)
    ChipRow(Catalog.regions.map { it.second }, Catalog.regions.first { it.first == region }.second) { l ->
        region = Catalog.regions.first { it.second == l }.first; prefs.region = region
    }
    OutlinedButton(onClick = { prefs.clearHistory(); toast(ctx, "Historial borrado") }) { Text("Borrar historial") }
    Text("Centro Media 1.0.0 · Usá solo contenido propio o que tengas derecho a reproducir.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
}
