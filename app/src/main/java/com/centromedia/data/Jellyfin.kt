package com.centromedia.data

import org.json.JSONObject

/** Cliente mínimo de la API REST de Jellyfin (tu propio servidor, tu propio contenido). */
object Jellyfin {
    private const val AUTH_BASE = "MediaBrowser Client=\"CentroMedia\", Device=\"Android\", DeviceId=\"centromedia-android\", Version=\"1.0.0\""

    private fun authHeader(token: String?): Map<String, String> {
        val v = if (token.isNullOrBlank()) AUTH_BASE else "$AUTH_BASE, Token=\"$token\""
        return mapOf("X-Emby-Authorization" to v, "Authorization" to v)
    }

    data class Library(val id: String, val name: String, val type: String)

    fun login(prefs: Prefs, url: String, user: String, password: String): Result<Unit> = runCatching {
        val base = url.trim().trimEnd('/')
        val body = JSONObject().put("Username", user).put("Pw", password).toString()
        val res = JSONObject(Net.request("$base/Users/AuthenticateByName", "POST", body, authHeader(null)))
        prefs.jellyfinUrl = base
        prefs.jellyfinUser = user
        prefs.jellyfinToken = res.getString("AccessToken")
        prefs.jellyfinUserId = res.getJSONObject("User").getString("Id")
    }

    fun logout(prefs: Prefs) { prefs.jellyfinToken = ""; prefs.jellyfinUserId = "" }
    fun isLoggedIn(prefs: Prefs) = prefs.jellyfinToken.isNotBlank() && prefs.jellyfinUrl.isNotBlank()

    fun libraries(prefs: Prefs): List<Library> {
        val o = Net.getJson("${prefs.jellyfinUrl}/Users/${prefs.jellyfinUserId}/Views", authHeader(prefs.jellyfinToken))
        val a = o.getJSONArray("Items")
        return (0 until a.length()).map {
            val x = a.getJSONObject(it)
            Library(x.getString("Id"), x.optString("Name"), x.optString("CollectionType", "mixed"))
        }
    }

    /** Lista elementos de una carpeta/biblioteca. Si no es reproducible (serie, temporada) se puede entrar con parentId. */
    fun items(prefs: Prefs, parentId: String?, search: String = "", genre: String = ""): List<MediaItem> {
        val sb = StringBuilder("${prefs.jellyfinUrl}/Users/${prefs.jellyfinUserId}/Items?")
        sb.append("SortBy=SortName&SortOrder=Ascending&Fields=Overview,Genres,ProductionYear,RunTimeTicks")
        if (parentId != null) sb.append("&ParentId=$parentId")
        if (search.isNotBlank()) sb.append("&SearchTerm=${Net.enc(search)}&Recursive=true")
        if (genre.isNotBlank()) sb.append("&Genres=${Net.enc(genre)}&Recursive=true")
        val o = Net.getJson(sb.toString(), authHeader(prefs.jellyfinToken))
        val a = o.getJSONArray("Items")
        return (0 until a.length()).map { i ->
            val x = a.getJSONObject(i)
            val id = x.getString("Id")
            val type = x.optString("Type")
            val playable = type in setOf("Movie", "Episode", "Video", "Audio", "MusicVideo")
            val genres = x.optJSONArray("Genres")?.let { g -> (0 until g.length()).joinToString(", ") { g.getString(it) } }.orEmpty()
            MediaItem(
                id = "jf:$id",
                title = x.optString("Name"),
                uri = if (playable) streamUrl(prefs, id, type == "Audio") else "",
                subtitle = listOf(type, genres).filter { it.isNotBlank() }.joinToString(" · "),
                isVideo = type != "Audio",
                durationMs = x.optLong("RunTimeTicks") / 10_000,
                thumb = "${prefs.jellyfinUrl}/Items/$id/Images/Primary?maxHeight=400",
                year = x.optInt("ProductionYear"),
                category = if (x.optBoolean("IsFolder")) "folder" else "item",
                webUrl = x.optString("Overview")
            )
        }
    }

    fun streamUrl(prefs: Prefs, id: String, audio: Boolean): String =
        if (audio) "${prefs.jellyfinUrl}/Audio/$id/stream?static=true&api_key=${prefs.jellyfinToken}"
        else "${prefs.jellyfinUrl}/Videos/$id/stream?static=true&api_key=${prefs.jellyfinToken}"
}
