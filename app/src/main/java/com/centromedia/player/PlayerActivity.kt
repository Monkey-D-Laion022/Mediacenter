package com.centromedia.player

import android.app.AlertDialog
import android.app.PictureInPictureParams
import android.content.Context
import android.content.Intent
import android.content.pm.ActivityInfo
import android.graphics.Color
import android.media.AudioManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.util.Rational
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.widget.Button
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.SeekBar
import android.widget.TextView
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.media3.common.C
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import com.centromedia.data.MediaItem
import com.centromedia.data.Prefs
import androidx.media3.common.MediaItem as MItem

/**
 * Reproductor de video: controles, subtítulos externos (.srt/.vtt/.ass), volumen, velocidad,
 * pantalla completa, lista de reproducción y continuidad (retoma donde lo dejaste).
 */
class PlayerActivity : ComponentActivity() {
    private lateinit var player: ExoPlayer
    private lateinit var view: PlayerView
    private lateinit var prefs: Prefs
    private lateinit var items: List<MediaItem>
    private var subtitleFor: MutableMap<String, Uri> = mutableMapOf()
    private val speeds = floatArrayOf(0.5f, 0.75f, 1f, 1.25f, 1.5f, 2f)
    private var speedIdx = 2
    private lateinit var titleView: TextView

    private val pickSubtitle = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) applySubtitle(uri)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        prefs = Prefs.get(this)
        items = PlayerQueue.items
        if (items.isEmpty()) { finish(); return }
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE

        player = ExoPlayer.Builder(this).build()
        view = PlayerView(this).apply {
            this.player = this@PlayerActivity.player
            setShowSubtitleButton(true)
            controllerShowTimeoutMs = 3500
            setBackgroundColor(Color.BLACK)
        }

        val root = FrameLayout(this).apply { setBackgroundColor(Color.BLACK) }
        root.addView(view, FrameLayout.LayoutParams(-1, -1))
        root.addView(buildTopBar(), FrameLayout.LayoutParams(-1, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.TOP))
        setContentView(root)
        hideSystemBars()

        player.addListener(object : Player.Listener {
            override fun onMediaItemTransition(mediaItem: MItem?, reason: Int) {
                titleView.text = mediaItem?.mediaMetadata?.title ?: ""
                items.firstOrNull { it.id == mediaItem?.mediaId }?.let { prefs.addHistory(it) }
            }
            override fun onPlayerError(error: PlaybackException) {
                titleView.text = "Error: ${error.errorCodeName}"
            }
        })

        player.setMediaItems(items.map { buildItem(it, null) }, PlayerQueue.index.coerceIn(0, items.lastIndex), C.TIME_UNSET)
        val first = items[PlayerQueue.index.coerceIn(0, items.lastIndex)]
        val resume = prefs.position(first.id)
        if (resume > 0) player.seekTo(PlayerQueue.index.coerceIn(0, items.lastIndex), resume)
        player.prepare()
        player.playWhenReady = true
        prefs.addHistory(first)
    }

    private fun buildItem(i: MediaItem, sub: Uri?): MItem {
        val b = MItem.Builder().setMediaId(i.id).setUri(i.uri)
            .setMediaMetadata(androidx.media3.common.MediaMetadata.Builder().setTitle(i.title).build())
        val s = sub ?: subtitleFor[i.id]
        if (s != null) {
            val name = s.toString().lowercase()
            val mime = when {
                name.endsWith(".vtt") -> MimeTypes.TEXT_VTT
                name.endsWith(".ass") || name.endsWith(".ssa") -> MimeTypes.TEXT_SSA
                else -> MimeTypes.APPLICATION_SUBRIP
            }
            b.setSubtitleConfigurations(
                listOf(
                    MItem.SubtitleConfiguration.Builder(s).setMimeType(mime).setLanguage("es")
                        .setSelectionFlags(C.SELECTION_FLAG_DEFAULT).build()
                )
            )
        }
        return b.build()
    }

    private fun applySubtitle(uri: Uri) {
        val idx = player.currentMediaItemIndex
        val pos = player.currentPosition
        val cur = items.getOrNull(idx) ?: return
        subtitleFor[cur.id] = uri
        player.replaceMediaItem(idx, buildItem(cur, uri))
        player.seekTo(idx, pos)
    }

    private fun btn(text: String, onClick: () -> Unit) = Button(this).apply {
        this.text = text
        isAllCaps = false
        textSize = 12f
        setTextColor(Color.WHITE)
        setBackgroundColor(0x66000000)
        setPadding(18, 4, 18, 4)
        setOnClickListener { onClick() }
        layoutParams = LinearLayout.LayoutParams(-2, -2).apply { marginEnd = 8 }
    }

    private fun buildTopBar(): View {
        val bar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(24, 24, 24, 12)
            setBackgroundColor(0x33000000)
        }
        titleView = TextView(this).apply {
            setTextColor(Color.WHITE); textSize = 14f; maxLines = 1
            layoutParams = LinearLayout.LayoutParams(0, -2, 1f)
        }
        val speedBtn = btn("1x") {}
        speedBtn.setOnClickListener {
            speedIdx = (speedIdx + 1) % speeds.size
            player.setPlaybackSpeed(speeds[speedIdx])
            speedBtn.text = "${speeds[speedIdx]}x"
        }
        val am = getSystemService(Context.AUDIO_SERVICE) as AudioManager
        val vol = SeekBar(this).apply {
            max = am.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
            progress = am.getStreamVolume(AudioManager.STREAM_MUSIC)
            layoutParams = LinearLayout.LayoutParams(260, -2)
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(s: SeekBar?, p: Int, fromUser: Boolean) {
                    if (fromUser) am.setStreamVolume(AudioManager.STREAM_MUSIC, p, 0)
                }
                override fun onStartTrackingTouch(s: SeekBar?) {}
                override fun onStopTrackingTouch(s: SeekBar?) {}
            })
        }
        bar.addView(btn("←") { finish() })
        bar.addView(titleView)
        bar.addView(TextView(this).apply { text = "Vol"; setTextColor(Color.WHITE); textSize = 12f })
        bar.addView(vol)
        bar.addView(speedBtn)
        bar.addView(btn("Subtítulos") { pickSubtitle.launch(arrayOf("*/*")) })
        bar.addView(btn("Lista") { showQueue() })
        bar.addView(btn("Girar") {
            requestedOrientation = if (resources.configuration.orientation == android.content.res.Configuration.ORIENTATION_LANDSCAPE)
                ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT else ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        })
        // La barra se oculta junto con los controles del reproductor
        view.setControllerVisibilityListener(PlayerView.ControllerVisibilityListener { v ->
            bar.visibility = if (v == View.VISIBLE) View.VISIBLE else View.GONE
        })
        return bar
    }

    private fun showQueue() {
        val names = items.map { it.title }.toTypedArray()
        AlertDialog.Builder(this)
            .setTitle("Lista de reproducción")
            .setItems(names) { _, which ->
                player.seekTo(which, prefs.position(items[which].id))
                player.play()
            }.show()
    }

    private fun hideSystemBars() {
        val c = WindowInsetsControllerCompat(window, window.decorView)
        c.hide(WindowInsetsCompat.Type.systemBars())
        c.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
    }

    private fun savePosition() {
        if (!::player.isInitialized) return
        val cur = items.getOrNull(player.currentMediaItemIndex) ?: return
        prefs.savePosition(cur.id, player.currentPosition, player.duration.takeIf { it != C.TIME_UNSET } ?: 0L)
    }

    override fun onUserLeaveHint() {
        if (Build.VERSION.SDK_INT >= 26 && player.isPlaying) {
            enterPictureInPictureMode(PictureInPictureParams.Builder().setAspectRatio(Rational(16, 9)).build())
        }
    }

    override fun onPause() { savePosition(); super.onPause() }
    override fun onStop() { savePosition(); super.onStop() }
    override fun onDestroy() { savePosition(); if (::player.isInitialized) player.release(); super.onDestroy() }

    companion object {
        fun launch(ctx: Context, list: List<MediaItem>, index: Int) {
            val playable = list.filter { it.uri.isNotBlank() }
            if (playable.isEmpty()) return
            val start = playable.indexOfFirst { it.id == list.getOrNull(index)?.id }.coerceAtLeast(0)
            PlayerQueue.items = playable
            PlayerQueue.index = start
            ctx.startActivity(Intent(ctx, PlayerActivity::class.java))
        }
    }
}
