package com.centromedia.data

import android.content.ContentUris
import android.content.Context
import android.net.Uri
import android.os.Build
import android.provider.MediaStore

object LocalMedia {
    private fun videoCollection(): Uri =
        if (Build.VERSION.SDK_INT >= 29) MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL)
        else MediaStore.Video.Media.EXTERNAL_CONTENT_URI

    private fun audioCollection(): Uri =
        if (Build.VERSION.SDK_INT >= 29) MediaStore.Audio.Media.getContentUri(MediaStore.VOLUME_EXTERNAL)
        else MediaStore.Audio.Media.EXTERNAL_CONTENT_URI

    fun videos(ctx: Context): List<MediaItem> {
        val out = mutableListOf<MediaItem>()
        val proj = arrayOf(
            MediaStore.Video.Media._ID, MediaStore.Video.Media.DISPLAY_NAME,
            MediaStore.Video.Media.DURATION, MediaStore.Video.Media.BUCKET_DISPLAY_NAME
        )
        runCatching {
            ctx.contentResolver.query(videoCollection(), proj, null, null, "${MediaStore.Video.Media.DISPLAY_NAME} ASC")?.use { c ->
                val iId = c.getColumnIndexOrThrow(MediaStore.Video.Media._ID)
                val iName = c.getColumnIndexOrThrow(MediaStore.Video.Media.DISPLAY_NAME)
                val iDur = c.getColumnIndexOrThrow(MediaStore.Video.Media.DURATION)
                val iBucket = c.getColumnIndexOrThrow(MediaStore.Video.Media.BUCKET_DISPLAY_NAME)
                while (c.moveToNext()) {
                    val id = c.getLong(iId)
                    val uri = ContentUris.withAppendedId(videoCollection(), id).toString()
                    out.add(
                        MediaItem(
                            id = "v:$id", title = c.getString(iName).orEmpty().substringBeforeLast('.'),
                            uri = uri, isVideo = true, durationMs = c.getLong(iDur),
                            folder = c.getString(iBucket).orEmpty(), thumb = uri
                        )
                    )
                }
            }
        }
        return out
    }

    fun audio(ctx: Context): List<MediaItem> {
        val out = mutableListOf<MediaItem>()
        val proj = arrayOf(
            MediaStore.Audio.Media._ID, MediaStore.Audio.Media.TITLE, MediaStore.Audio.Media.ARTIST,
            MediaStore.Audio.Media.ALBUM, MediaStore.Audio.Media.DURATION, MediaStore.Audio.Media.ALBUM_ID
        )
        val sel = "${MediaStore.Audio.Media.IS_MUSIC} != 0"
        runCatching {
            ctx.contentResolver.query(audioCollection(), proj, sel, null, "${MediaStore.Audio.Media.TITLE} ASC")?.use { c ->
                val iId = c.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
                val iTitle = c.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE)
                val iArtist = c.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST)
                val iAlbum = c.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM)
                val iDur = c.getColumnIndexOrThrow(MediaStore.Audio.Media.DURATION)
                val iAlbumId = c.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM_ID)
                while (c.moveToNext()) {
                    val id = c.getLong(iId)
                    val artist = c.getString(iArtist).orEmpty().let { if (it == "<unknown>") "Artista desconocido" else it }
                    out.add(
                        MediaItem(
                            id = "a:$id", title = c.getString(iTitle).orEmpty(),
                            uri = ContentUris.withAppendedId(audioCollection(), id).toString(),
                            isVideo = false, durationMs = c.getLong(iDur), artist = artist,
                            album = c.getString(iAlbum).orEmpty(),
                            thumb = "content://media/external/audio/albumart/${c.getLong(iAlbumId)}"
                        )
                    )
                }
            }
        }
        return out
    }

    // ---- Heurística serie / película a partir del nombre ----
    private val epRegex = Regex("""(?i)^(.*?)[\s._-]*[Ss](\d{1,2})[\s._-]*[Ee](\d{1,3})""")
    private val epRegex2 = Regex("""(?i)^(.*?)[\s._-]+(\d{1,2})x(\d{2,3})""")

    data class Episode(val show: String, val season: Int, val episode: Int)

    fun parseEpisode(name: String): Episode? {
        val base = name.substringBeforeLast('.')
        val m = epRegex.find(base) ?: epRegex2.find(base) ?: return null
        val show = cleanTitle(m.groupValues[1])
        if (show.isBlank()) return null
        return Episode(show, m.groupValues[2].toInt(), m.groupValues[3].toInt())
    }

    fun cleanTitle(raw: String): String =
        raw.replace('.', ' ').replace('_', ' ').replace(Regex("""\s+"""), " ").trim()

    /** Agrupa videos por serie (si se detecta SxxExx) y deja el resto como películas / videos. */
    fun groupVideos(items: List<MediaItem>): Pair<Map<String, List<MediaItem>>, List<MediaItem>> {
        val shows = linkedMapOf<String, MutableList<MediaItem>>()
        val others = mutableListOf<MediaItem>()
        for (it in items) {
            val ep = parseEpisode(it.title + ".x")
            if (ep != null) {
                shows.getOrPut(ep.show) { mutableListOf() }.add(it.copy(subtitle = "T${ep.season} · E${ep.episode}"))
            } else others.add(it)
        }
        shows.values.forEach { l ->
            l.sortBy { x -> parseEpisode(x.title + ".x")?.let { e -> e.season * 1000 + e.episode } ?: 0 }
        }
        return shows to others
    }
}
