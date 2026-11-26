package com.centromedia.server

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import java.net.Inet4Address
import java.net.NetworkInterface

/** Estado observable por la interfaz. */
object ServerState {
    var running by mutableStateOf(false)
    var url by mutableStateOf("")
    var pin by mutableStateOf("")
    var error by mutableStateOf("")
}

class ServerService : Service() {
    private var server: WebServer? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) { stopServer(); stopSelf(); return START_NOT_STICKY }
        startInForeground()
        if (server == null) {
            val pin = (1000..9999).random().toString()
            try {
                val s = WebServer(applicationContext, PORT, pin)
                s.start(30_000, false)
                server = s
                ServerState.pin = pin
                ServerState.url = "http://${localIp()}:$PORT"
                ServerState.error = ""
                ServerState.running = true
            } catch (e: Exception) {
                ServerState.error = e.message ?: "No se pudo iniciar el servidor"
                ServerState.running = false
                stopSelf()
            }
        }
        return START_NOT_STICKY
    }

    private fun startInForeground() {
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= 26) nm.createNotificationChannel(NotificationChannel(CHANNEL, "Servidor web local", NotificationManager.IMPORTANCE_LOW))
        val stop = android.app.PendingIntent.getService(
            this, 0, Intent(this, ServerService::class.java).setAction(ACTION_STOP),
            android.app.PendingIntent.FLAG_IMMUTABLE or android.app.PendingIntent.FLAG_UPDATE_CURRENT
        )
        val n: Notification = NotificationCompat.Builder(this, CHANNEL)
            .setSmallIcon(android.R.drawable.ic_media_play)
            .setContentTitle("Centro Media · servidor web activo")
            .setContentText("Abrí la dirección desde un navegador de tu red")
            .addAction(0, "Detener", stop)
            .setOngoing(true).build()
        if (Build.VERSION.SDK_INT >= 29) startForeground(ID, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK)
        else startForeground(ID, n)
    }

    private fun stopServer() {
        server?.stop(); server = null
        ServerState.running = false; ServerState.url = ""; ServerState.pin = ""
    }

    override fun onDestroy() { stopServer(); super.onDestroy() }

    private fun localIp(): String = runCatching {
        NetworkInterface.getNetworkInterfaces().toList().flatMap { it.inetAddresses.toList() }
            .firstOrNull { !it.isLoopbackAddress && it is Inet4Address && it.isSiteLocalAddress }?.hostAddress
    }.getOrNull() ?: "IP-DEL-CELULAR"

    companion object {
        const val PORT = 8080
        const val ACTION_STOP = "com.centromedia.STOP_SERVER"
        private const val CHANNEL = "web_server"
        private const val ID = 4081
        fun start(ctx: Context) = ContextCompat.startForegroundService(ctx, Intent(ctx, ServerService::class.java))
        fun stop(ctx: Context) { ctx.startService(Intent(ctx, ServerService::class.java).setAction(ACTION_STOP)) }
    }
}
