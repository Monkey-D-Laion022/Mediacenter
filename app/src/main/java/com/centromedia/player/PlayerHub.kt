package com.centromedia.player

import android.content.ComponentName
import android.content.Context
import android.net.Uri
import androidx.core.content.ContextCompat
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.centromedia.data.MediaItem
import com.centromedia.data.Prefs
import androidx.media3.common.MediaItem as MItem

/** Cola compartida para el reproductor de video (evita pasar listas grandes por Intent). */
object PlayerQueue {
    @Volatile var items: List<MediaItem> = emptyList()
    @Volatile var index: Int = 0
}

/** Puente hacia el MediaController del servicio de música. */
object PlayerHub {
    private var controller: MediaController? = null
    private var pending: MutableList<(MediaController) -> Unit> = mutableListOf()
    private var connecting = false

    fun toMedia(i: MediaItem): MItem = MItem.Builder()
        .setMediaId(i.id)
        .setUri(i.uri)
        .setMediaMetadata(
            MediaMetadata.Builder()
                .setTitle(i.title)
                .setArtist(i.artist.ifBlank { i.subtitle })
                .setAlbumTitle(i.album)
                .apply { if (i.thumb.isNotBlank()) setArtworkUri(Uri.parse(i.thumb)) }
                .build()
        ).build()

    fun withController(ctx: Context, block: (MediaController) -> Unit) {
        val c = controller
        if (c != null && c.isConnected) { block(c); return }
        pending.add(block)
        if (connecting) return
        connecting = true
        val app = ctx.applicationContext
        val token = SessionToken(app, ComponentName(app, PlaybackService::class.java))
        val f = MediaController.Builder(app, token).buildAsync()
        f.addListener({
            connecting = false
            runCatching { f.get() }.onSuccess { mc ->
                controller = mc
                pending.toList().forEach { it(mc) }
            }
            pending.clear()
        }, ContextCompat.getMainExecutor(app))
    }

    fun playList(ctx: Context, list: List<MediaItem>, start: Int, shuffle: Boolean = false) {
        val playable = list.filter { it.uri.isNotBlank() }
        if (playable.isEmpty()) return
        val startItem = list.getOrNull(start)
        val idx = playable.indexOfFirst { it.id == startItem?.id }.coerceAtLeast(0)
        withController(ctx) { c ->
            c.setMediaItems(playable.map { toMedia(it) }, if (shuffle) 0 else idx, 0L)
            c.shuffleModeEnabled = shuffle
            c.repeatMode = Player.REPEAT_MODE_OFF
            c.prepare()
            c.play()
            Prefs.get(ctx).addHistory(playable[idx])
        }
    }

    fun current(): MediaController? = controller?.takeIf { it.isConnected }
}
