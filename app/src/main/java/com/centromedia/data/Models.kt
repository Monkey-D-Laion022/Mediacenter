package com.centromedia.data

import org.json.JSONArray
import org.json.JSONObject

/** Elemento reproducible (local, Jellyfin o Internet Archive). */
data class MediaItem(
    val id: String,
    val title: String,
    val uri: String,
    val subtitle: String = "",
    val isVideo: Boolean = true,
    val durationMs: Long = 0L,
    val artist: String = "",
    val album: String = "",
    val folder: String = "",
    val thumb: String = "",
    val year: Int = 0,
    val language: String = "",
    val category: String = "",
    val webUrl: String = ""
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("id", id); put("title", title); put("uri", uri); put("subtitle", subtitle)
        put("isVideo", isVideo); put("durationMs", durationMs); put("artist", artist)
        put("album", album); put("folder", folder); put("thumb", thumb); put("year", year)
        put("language", language); put("category", category); put("webUrl", webUrl)
    }

    companion object {
        fun fromJson(o: JSONObject) = MediaItem(
            id = o.optString("id"), title = o.optString("title"), uri = o.optString("uri"),
            subtitle = o.optString("subtitle"), isVideo = o.optBoolean("isVideo", true),
            durationMs = o.optLong("durationMs"), artist = o.optString("artist"),
            album = o.optString("album"), folder = o.optString("folder"),
            thumb = o.optString("thumb"), year = o.optInt("year"),
            language = o.optString("language"), category = o.optString("category"),
            webUrl = o.optString("webUrl")
        )

        fun listToJson(l: List<MediaItem>): String = JSONArray().also { a -> l.forEach { a.put(it.toJson()) } }.toString()
        fun listFromJson(s: String): List<MediaItem> = runCatching {
            val a = JSONArray(s); (0 until a.length()).map { fromJson(a.getJSONObject(it)) }
        }.getOrDefault(emptyList())
    }
}

data class Platform(
    val name: String,
    val content: String,
    val registration: String,
    val limits: String,
    val url: String,
    val regions: String,
    val official: Boolean = true
)

data class EduSource(
    val name: String,
    val category: String,
    val language: String,
    val duration: String,
    val url: String,
    val description: String
)

fun formatDuration(ms: Long): String {
    if (ms <= 0) return ""
    val s = ms / 1000
    val h = s / 3600
    val m = (s % 3600) / 60
    val sec = s % 60
    return if (h > 0) "%d:%02d:%02d".format(h, m, sec) else "%d:%02d".format(m, sec)
}
