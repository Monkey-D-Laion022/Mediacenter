package com.centromedia.data

/** Búsqueda en Internet Archive (archive.org): películas de dominio público, documentales, conferencias, audio libre. */
object Archive {
    data class Category(val label: String, val query: String, val video: Boolean = true)

    val categories = listOf(
        Category("Películas de dominio público", "collection:(feature_films) AND mediatype:(movies)"),
        Category("Documentales", "subject:(documentary) AND mediatype:(movies)"),
        Category("Educación y cursos", "(collection:(opensource_movies) AND subject:(education OR lecture OR course)) AND mediatype:(movies)"),
        Category("Ciencia y tecnología", "subject:(science OR technology) AND mediatype:(movies)"),
        Category("Historia", "subject:(history) AND mediatype:(movies)"),
        Category("Cine clásico / cortos", "collection:(classic_cinema OR short_films) AND mediatype:(movies)"),
        Category("Animación", "subject:(animation) AND mediatype:(movies)"),
        Category("Música libre (Audio)", "collection:(opensource_audio OR netlabels) AND mediatype:(audio)", false),
        Category("Podcasts y radio", "collection:(podcasts OR radioprograms) AND mediatype:(audio)", false)
    )

    val languages = listOf("Todos" to "", "Español" to "spa", "Inglés" to "eng", "Francés" to "fre", "Portugués" to "por", "Italiano" to "ita")
    val durations = listOf("Cualquiera" to 0, "Corto (< 30 min)" to 1, "Medio (30–90 min)" to 2, "Largo (> 90 min)" to 3)

    fun search(cat: Category, text: String, lang: String, page: Int = 1): List<MediaItem> {
        var q = "(${cat.query})"
        if (text.isNotBlank()) q += " AND (${text.replace("\"", " ")})"
        if (lang.isNotBlank()) q += " AND language:($lang)"
        val url = "https://archive.org/advancedsearch.php?q=${Net.enc(q)}" +
            "&fl[]=identifier&fl[]=title&fl[]=creator&fl[]=year&fl[]=language&fl[]=runtime&fl[]=subject&fl[]=mediatype" +
            "&sort[]=downloads+desc&rows=40&page=$page&output=json"
        val docs = Net.getJson(url).getJSONObject("response").getJSONArray("docs")
        return (0 until docs.length()).map { i ->
            val d = docs.getJSONObject(i)
            val id = d.getString("identifier")
            val title = d.optString("title", id)
            val runtime = d.optString("runtime")
            MediaItem(
                id = "ia:$id", title = title,
                uri = "",  // se resuelve al reproducir (ver resolve)
                subtitle = listOf(d.optString("creator"), d.optString("year")).filter { it.isNotBlank() }.joinToString(" · "),
                isVideo = cat.video, durationMs = parseRuntime(runtime),
                thumb = "https://archive.org/services/img/$id", year = d.optInt("year"),
                language = d.optString("language"), category = cat.label,
                webUrl = "https://archive.org/details/$id"
            )
        }
    }

    private fun parseRuntime(r: String): Long {
        if (r.isBlank()) return 0
        val parts = r.split(":").mapNotNull { it.trim().toLongOrNull() }
        if (parts.isEmpty()) return 0
        return when (parts.size) { 3 -> parts[0] * 3600 + parts[1] * 60 + parts[2]; 2 -> parts[0] * 60 + parts[1]; else -> parts[0] * 60 } * 1000
    }

    fun filterDuration(list: List<MediaItem>, mode: Int): List<MediaItem> = when (mode) {
        1 -> list.filter { it.durationMs in 1..(30 * 60_000L) }
        2 -> list.filter { it.durationMs in (30 * 60_000L)..(90 * 60_000L) }
        3 -> list.filter { it.durationMs > 90 * 60_000L }
        else -> list
    }

    /** Busca el primer archivo reproducible (mp4/ogv/webm/mp3/ogg) del ítem y devuelve su URL directa. */
    fun resolve(item: MediaItem): MediaItem {
        if (item.uri.isNotBlank()) return item
        val id = item.id.removePrefix("ia:")
        val files = Net.getJson("https://archive.org/metadata/$id").optJSONArray("files") ?: return item
        val exts = if (item.isVideo) listOf("mp4", "m4v", "webm", "ogv") else listOf("mp3", "ogg", "m4a", "flac")
        var best: String? = null
        outer@ for (ext in exts) {
            for (i in 0 until files.length()) {
                val name = files.getJSONObject(i).optString("name")
                if (name.endsWith(".$ext", ignoreCase = true) && !name.contains("_thumb")) { best = name; break@outer }
            }
        }
        val file = best ?: return item
        val encoded = file.split("/").joinToString("/") { Net.enc(it).replace("+", "%20") }
        return item.copy(uri = "https://archive.org/download/$id/$encoded")
    }
}
