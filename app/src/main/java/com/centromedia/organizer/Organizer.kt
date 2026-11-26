package com.centromedia.organizer

import android.content.Context
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.webkit.MimeTypeMap
import androidx.documentfile.provider.DocumentFile
import com.centromedia.data.LocalMedia
import com.centromedia.data.Net
import com.centromedia.data.Prefs
import java.security.MessageDigest

/**
 * Organiza una carpeta elegida por el usuario (Storage Access Framework).
 *  - Detecta películas, series, música y videos.
 *  - Clasifica en carpetas dentro de "Organizado/" (Películas, Series, Música, Videos).
 *  - Detecta duplicados (tamaño + huellas del contenido) y NO los copia.
 *  - Renombra con un esquema limpio. COPIA los archivos: nunca borra ni mueve los originales.
 *  - Opcional: descarga póster y sinopsis desde TMDB con la clave propia del usuario.
 */
object Organizer {
    const val OUT = "Organizado"

    private val videoExt = setOf("mp4", "mkv", "avi", "mov", "webm", "m4v", "ts", "3gp", "flv", "wmv")
    private val audioExt = setOf("mp3", "flac", "m4a", "ogg", "opus", "wav", "aac", "wma")
    private val yearRegex = Regex("""(?<![0-9])(19[2-9][0-9]|20[0-4][0-9])(?![0-9])""")

    enum class Kind { MOVIE, SERIES, MUSIC, VIDEO }

    data class Plan(
        val source: DocumentFile,
        val kind: Kind,
        val relPath: List<String>,   // carpetas destino dentro de OUT
        val newName: String,
        val show: String = "",
        val movieTitle: String = "",
        val year: Int = 0
    )

    data class Result(
        val scanned: Int,
        val copied: Int,
        val alreadyThere: Int,
        val duplicates: List<String>,
        val skipped: List<String>,
        val metadata: Int
    ) {
        fun report(): String = buildString {
            appendLine("Archivos analizados: $scanned")
            appendLine("Copiados y ordenados: $copied")
            appendLine("Ya estaban ordenados: $alreadyThere")
            appendLine("Duplicados detectados (no se copiaron ni se borró nada): ${duplicates.size}")
            duplicates.take(30).forEach { appendLine("  • $it") }
            if (skipped.isNotEmpty()) { appendLine("Omitidos: ${skipped.size}"); skipped.take(15).forEach { appendLine("  • $it") } }
            appendLine("Carátulas/sinopsis descargadas: $metadata")
        }
    }

    fun safe(s: String): String = s.replace(Regex("""[\\/:*?"<>|]"""), "").replace(Regex("""\s+"""), " ").trim().ifBlank { "Sin nombre" }

    private fun ext(name: String) = name.substringAfterLast('.', "").lowercase()

    private fun walk(dir: DocumentFile, out: MutableList<DocumentFile>, isRoot: Boolean) {
        for (f in dir.listFiles()) {
            if (f.isDirectory) {
                if (isRoot && f.name == OUT) continue   // no re-escanear lo ya organizado
                walk(f, out, false)
            } else out.add(f)
        }
    }

    fun scan(ctx: Context, tree: Uri): List<DocumentFile> {
        val root = DocumentFile.fromTreeUri(ctx, tree) ?: return emptyList()
        val out = mutableListOf<DocumentFile>()
        walk(root, out, true)
        return out.filter { (it.name?.let { n -> ext(n) } ?: "") in videoExt + audioExt }
    }

    fun classify(ctx: Context, f: DocumentFile): Plan? {
        val name = f.name ?: return null
        val e = ext(name)
        val base = name.substringBeforeLast('.')
        if (e in audioExt) {
            var artist = ""; var album = ""; var title = ""; var track = ""
            runCatching {
                val r = MediaMetadataRetriever()
                r.setDataSource(ctx, f.uri)
                artist = r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ARTIST).orEmpty()
                album = r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ALBUM).orEmpty()
                title = r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_TITLE).orEmpty()
                track = r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_CD_TRACK_NUMBER).orEmpty()
                r.release()
            }
            val a = safe(artist.ifBlank { "Artista desconocido" })
            val al = safe(album.ifBlank { "Álbum desconocido" })
            val t = safe(title.ifBlank { LocalMedia.cleanTitle(base) })
            val n = track.substringBefore('/').toIntOrNull()
            val prefix = if (n != null) "%02d ".format(n) else ""
            return Plan(f, Kind.MUSIC, listOf("Música", a, al), "$prefix$t.$e")
        }
        if (e in videoExt) {
            val ep = LocalMedia.parseEpisode(name)
            if (ep != null) {
                val show = safe(ep.show)
                val nn = "$show S%02dE%02d.$e".format(ep.season, ep.episode)
                return Plan(f, Kind.SERIES, listOf("Series", show, "Temporada %02d".format(ep.season)), nn, show = show)
            }
            val ym = yearRegex.find(base)
            if (ym != null) {
                val year = ym.value.toInt()
                val title = safe(LocalMedia.cleanTitle(base.substring(0, ym.range.first).trimEnd('(', '[', ' ', '.', '-', '_')))
                if (title.length >= 2) {
                    val folder = "$title ($year)"
                    return Plan(f, Kind.MOVIE, listOf("Películas", folder), "$folder.$e", movieTitle = title, year = year)
                }
            }
            return Plan(f, Kind.VIDEO, listOf("Videos"), safe(LocalMedia.cleanTitle(base)) + ".$e")
        }
        return null
    }

    /** Huella barata: tamaño + SHA-1 de los primeros y últimos 256 KB. */
    private fun fingerprint(ctx: Context, f: DocumentFile): String? = runCatching {
        val md = MessageDigest.getInstance("SHA-1")
        val len = f.length()
        ctx.contentResolver.openInputStream(f.uri)?.use { ins ->
            val buf = ByteArray(256 * 1024)
            val n = ins.read(buf); if (n > 0) md.update(buf, 0, n)
            if (len > 512 * 1024) {
                ins.skip(len - 256 * 1024 - maxOf(n, 0))
                val m = ins.read(buf); if (m > 0) md.update(buf, 0, m)
            }
        } ?: return null
        "$len:" + md.digest().joinToString("") { "%02x".format(it) }
    }.getOrNull()

    private fun ensureDir(parent: DocumentFile, name: String): DocumentFile? =
        parent.findFile(name)?.takeIf { it.isDirectory } ?: parent.createDirectory(name)

    private fun mimeFor(name: String): String =
        MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext(name))
            ?: when (ext(name)) { "mkv" -> "video/x-matroska"; "ts" -> "video/mp2t"; "opus" -> "audio/ogg"; else -> "application/octet-stream" }

    fun run(ctx: Context, tree: Uri, onProgress: (String) -> Unit = {}): Result {
        val prefs = Prefs.get(ctx)
        val root = DocumentFile.fromTreeUri(ctx, tree) ?: return Result(0, 0, 0, emptyList(), listOf("No se pudo abrir la carpeta"), 0)
        val outRoot = ensureDir(root, OUT) ?: return Result(0, 0, 0, emptyList(), listOf("No se pudo crear la carpeta $OUT"), 0)

        val files = scan(ctx, tree)
        val seen = HashMap<String, String>()
        val dups = mutableListOf<String>()
        val skipped = mutableListOf<String>()
        var copied = 0; var already = 0; var meta = 0
        val metaDone = HashSet<String>()

        files.forEachIndexed { i, f ->
            onProgress("(${i + 1}/${files.size}) ${f.name}")
            val plan = classify(ctx, f)
            if (plan == null) { skipped.add(f.name ?: "?"); return@forEachIndexed }

            val fp = fingerprint(ctx, f)
            if (fp != null) {
                val prev = seen[fp]
                if (prev != null) { dups.add("${f.name}  =  $prev"); return@forEachIndexed }
                seen[fp] = f.name ?: "?"
            }

            var dir: DocumentFile = outRoot
            for (part in plan.relPath) dir = ensureDir(dir, part) ?: run { skipped.add("${f.name}: carpeta no creada"); return@forEachIndexed }

            val existing = dir.findFile(plan.newName)
            if (existing != null && existing.length() == f.length()) { already++ }
            else {
                val target = dir.createFile(mimeFor(plan.newName), plan.newName.substringBeforeLast('.'))
                if (target == null) { skipped.add("${f.name}: no se pudo crear el destino"); return@forEachIndexed }
                val ok = runCatching {
                    ctx.contentResolver.openInputStream(f.uri)!!.use { ins ->
                        ctx.contentResolver.openOutputStream(target.uri, "w")!!.use { outs -> ins.copyTo(outs, 256 * 1024) }
                    }
                }.isSuccess
                if (ok) copied++ else { target.delete(); skipped.add("${f.name}: error al copiar") }
            }

            if (prefs.tmdbKey.isNotBlank() && (plan.kind == Kind.SERIES || plan.kind == Kind.MOVIE)) {
                val key = plan.relPath.take(2).joinToString("/")
                val folder = if (plan.kind == Kind.SERIES) dir.parentFile else dir
                if (folder != null && metaDone.add(key) && folder.findFile("poster.jpg") == null) {
                    if (fetchMeta(ctx, prefs.tmdbKey, plan, folder)) meta++
                }
            }
        }
        return Result(files.size, copied, already, dups, skipped, meta)
    }

    /** Póster y sinopsis desde TMDB (API oficial, clave propia del usuario). */
    private fun fetchMeta(ctx: Context, key: String, plan: Plan, folder: DocumentFile): Boolean = runCatching {
        val isTv = plan.kind == Kind.SERIES
        val q = Net.enc(if (isTv) plan.show else plan.movieTitle)
        var url = "https://api.themoviedb.org/3/search/${if (isTv) "tv" else "movie"}?api_key=$key&language=es-ES&query=$q"
        if (!isTv && plan.year > 0) url += "&year=${plan.year}"
        val r = Net.getJson(url).getJSONArray("results")
        if (r.length() == 0) return false
        val first = r.getJSONObject(0)
        val poster = first.optString("poster_path")
        val overview = first.optString("overview")
        var ok = false
        if (poster.isNotBlank() && poster != "null") {
            val img = java.net.URL("https://image.tmdb.org/t/p/w500$poster").openStream().use { it.readBytes() }
            folder.createFile("image/jpeg", "poster")?.let { f ->
                ctx.contentResolver.openOutputStream(f.uri, "w")?.use { it.write(img) }; ok = true
            }
        }
        if (overview.isNotBlank()) {
            folder.createFile("text/plain", "sinopsis")?.let { f ->
                ctx.contentResolver.openOutputStream(f.uri, "w")?.use { it.write(overview.toByteArray()) }; ok = true
            }
        }
        ok
    }.getOrDefault(false)
}
