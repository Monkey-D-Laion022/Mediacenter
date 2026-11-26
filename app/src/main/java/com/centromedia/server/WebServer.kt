package com.centromedia.server

import android.content.ContentUris
import android.content.Context
import android.net.Uri
import android.provider.MediaStore
import com.centromedia.data.LocalMedia
import fi.iki.elonen.NanoHTTPD
import org.json.JSONArray
import org.json.JSONObject
import java.io.FileInputStream
import java.io.FilterInputStream
import java.io.InputStream

/**
 * Servidor web local: abre http://IP-DEL-CELULAR:8080 en cualquier navegador de tu red Wi-Fi
 * y reproduce los videos y la música del celular con un reproductor web moderno.
 * Protegido con un PIN de 4 dígitos que se muestra en la app.
 */
class WebServer(private val ctx: Context, port: Int, private val pin: String) : NanoHTTPD(port) {

    override fun serve(session: IHTTPSession): Response {
        val path = session.uri
        val params = session.parameters
        val given = params["pin"]?.firstOrNull() ?: session.headers["x-pin"] ?: ""

        if (path == "/" || path == "/index.html") return asset("web/index.html", "text/html; charset=utf-8")
        if (path == "/api/check") return json(JSONObject().put("ok", given == pin), if (given == pin) Response.Status.OK else Response.Status.UNAUTHORIZED)
        if (given != pin) return json(JSONObject().put("error", "PIN incorrecto"), Response.Status.UNAUTHORIZED)

        return when {
            path == "/api/list" -> listAll()
            path.startsWith("/media/") -> media(path.removePrefix("/media/"), session.headers["range"])
            else -> newFixedLengthResponse(Response.Status.NOT_FOUND, MIME_PLAINTEXT, "No encontrado")
        }
    }

    private fun json(o: Any, status: Response.IStatus = Response.Status.OK) =
        newFixedLengthResponse(status, "application/json; charset=utf-8", o.toString()).also { it.addHeader("Cache-Control", "no-store") }

    private fun asset(name: String, mime: String): Response = runCatching {
        val bytes = ctx.assets.open(name).use { it.readBytes() }
        newFixedLengthResponse(Response.Status.OK, mime, bytes.inputStream(), bytes.size.toLong())
    }.getOrElse { newFixedLengthResponse(Response.Status.INTERNAL_ERROR, MIME_PLAINTEXT, "Falta $name") }

    private fun listAll(): Response {
        val arr = JSONArray()
        (LocalMedia.videos(ctx) + LocalMedia.audio(ctx)).forEach {
            arr.put(
                JSONObject().put("id", it.id).put("title", it.title).put("video", it.isVideo)
                    .put("duration", it.durationMs).put("artist", it.artist).put("album", it.album).put("folder", it.folder)
            )
        }
        return json(arr)
    }

    private fun uriFor(id: String): Uri? {
        val n = id.substringAfter(':', "").toLongOrNull() ?: return null
        return when (id.substringBefore(':')) {
            "v" -> ContentUris.withAppendedId(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, n)
            "a" -> ContentUris.withAppendedId(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, n)
            else -> null
        }
    }

    private class Limited(inp: InputStream, private var left: Long, private val onClose: () -> Unit) : FilterInputStream(inp) {
        override fun read(): Int { if (left <= 0) return -1; val r = super.read(); if (r >= 0) left--; return r }
        override fun read(b: ByteArray, off: Int, len: Int): Int {
            if (left <= 0) return -1
            val r = super.read(b, off, minOf(len.toLong(), left).toInt())
            if (r > 0) left -= r
            return r
        }
        override fun close() { runCatching { super.close() }; onClose() }
    }

    private fun media(rawId: String, range: String?): Response {
        val id = Uri.decode(rawId)
        val uri = uriFor(id) ?: return newFixedLengthResponse(Response.Status.NOT_FOUND, MIME_PLAINTEXT, "Id inválido")
        val mime = ctx.contentResolver.getType(uri) ?: "application/octet-stream"
        val afd = runCatching { ctx.contentResolver.openAssetFileDescriptor(uri, "r") }.getOrNull()
            ?: return newFixedLengthResponse(Response.Status.NOT_FOUND, MIME_PLAINTEXT, "No se pudo abrir")
        val total = afd.length
        if (total <= 0) { afd.close(); return newFixedLengthResponse(Response.Status.INTERNAL_ERROR, MIME_PLAINTEXT, "Tamaño desconocido") }

        var start = 0L
        var end = total - 1
        var partial = false
        if (range != null && range.startsWith("bytes=")) {
            val spec = range.removePrefix("bytes=").substringBefore(',').trim()
            val a = spec.substringBefore('-'); val b = spec.substringAfter('-', "")
            if (a.isEmpty()) { start = (total - (b.toLongOrNull() ?: 0L)).coerceAtLeast(0) }
            else { start = a.toLongOrNull() ?: 0L; if (b.isNotEmpty()) end = b.toLongOrNull() ?: end }
            end = minOf(end, total - 1)
            if (start > end) {
                afd.close()
                return newFixedLengthResponse(Response.Status.RANGE_NOT_SATISFIABLE, MIME_PLAINTEXT, "").also { it.addHeader("Content-Range", "bytes */$total") }
            }
            partial = true
        }
        val len = end - start + 1
        val fis = FileInputStream(afd.fileDescriptor)
        fis.channel.position(afd.startOffset + start)
        val stream = Limited(fis, len) { runCatching { afd.close() } }
        val res = newFixedLengthResponse(if (partial) Response.Status.PARTIAL_CONTENT else Response.Status.OK, mime, stream, len)
        res.addHeader("Accept-Ranges", "bytes")
        if (partial) res.addHeader("Content-Range", "bytes $start-$end/$total")
        return res
    }
}
