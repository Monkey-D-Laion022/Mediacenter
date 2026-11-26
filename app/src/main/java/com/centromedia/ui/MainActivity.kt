package com.centromedia.ui

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.centromedia.data.Prefs

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { CentroTheme { App() } }
    }
}

private fun mediaPermissions(): Array<String> =
    if (Build.VERSION.SDK_INT >= 33) arrayOf(Manifest.permission.READ_MEDIA_VIDEO, Manifest.permission.READ_MEDIA_AUDIO, Manifest.permission.POST_NOTIFICATIONS)
    else arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE)

private fun mediaGranted(ctx: android.content.Context): Boolean {
    val needed = if (Build.VERSION.SDK_INT >= 33) listOf(Manifest.permission.READ_MEDIA_VIDEO, Manifest.permission.READ_MEDIA_AUDIO)
    else listOf(Manifest.permission.READ_EXTERNAL_STORAGE)
    return needed.all { ContextCompat.checkSelfPermission(ctx, it) == PackageManager.PERMISSION_GRANTED }
}

@Composable
fun App() {
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val prefs = remember { Prefs.get(ctx) }
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var sub by rememberSaveable { mutableIntStateOf(0) }
    var granted by remember { mutableStateOf(mediaGranted(ctx)) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { granted = mediaGranted(ctx) }
    LaunchedEffect(Unit) { if (!granted) launcher.launch(mediaPermissions()) }

    fun go(t: Int, s: Int = 0) { tab = t; sub = s }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = {
            NavigationBar {
                val items = listOf("Inicio" to Icons.Default.Home, "Biblioteca" to Icons.Default.VideoLibrary,
                    "Música" to Icons.Default.MusicNote, "Explorar" to Icons.Default.Explore, "Más" to Icons.Default.Build)
                items.forEachIndexed { i, (label, icon) ->
                    NavigationBarItem(selected = tab == i, onClick = { go(i) }, icon = { Icon(icon, label) }, label = { Text(label) })
                }
            }
        }
    ) { pad ->
        Box(Modifier.padding(pad).fillMaxSize()) {
            // key(sub) fuerza a reiniciar la sub-pestaña cuando se navega desde Inicio
            when (tab) {
                0 -> HomeScreen(prefs, granted, onRequest = { launcher.launch(mediaPermissions()) }, onNav = { t, s -> go(t, s) })
                1 -> key(sub) { LibraryScreen(prefs, granted, sub) }
                2 -> MusicScreen(prefs, granted)
                3 -> key(sub) { ExploreScreen(prefs, sub) }
                else -> key(sub) { ToolsScreen(prefs, sub) }
            }
        }
    }
}
