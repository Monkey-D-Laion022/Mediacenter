package com.centromedia.data

import android.content.Context
import android.content.SharedPreferences
import org.json.JSONArray
import org.json.JSONObject

/** Persistencia simple (SharedPreferences + JSON): ajustes, favoritos, historial, listas y posiciones. */
class Prefs private constructor(ctx: Context) {
    private val sp: SharedPreferences = ctx.applicationContext.getSharedPreferences("centromedia", Context.MODE_PRIVATE)

    // ---- Ajustes ----
    var jellyfinUrl: String
        get() = sp.getString("jf_url", "") ?: ""
        set(v) = sp.edit().putString("jf_url", v.trim().trimEnd('/')).apply()
    var jellyfinUser: String
        get() = sp.getString("jf_user", "") ?: ""
        set(v) = sp.edit().putString("jf_user", v).apply()
    var jellyfinToken: String
        get() = sp.getString("jf_token", "") ?: ""
        set(v) = sp.edit().putString("jf_token", v).apply()
    var jellyfinUserId: String
        get() = sp.getString("jf_uid", "") ?: ""
        set(v) = sp.edit().putString("jf_uid", v).apply()
    /** Clave propia de TMDB (opcional, se carga desde Ajustes; nunca va en el código). */
    var tmdbKey: String
        get() = sp.getString("tmdb_key", "") ?: ""
        set(v) = sp.edit().putString("tmdb_key", v.trim()).apply()
    var organizerTree: String
        get() = sp.getString("org_tree", "") ?: ""
        set(v) = sp.edit().putString("org_tree", v).apply()
    var autoOrganize: Boolean
        get() = sp.getBoolean("auto_org", false)
        set(v) = sp.edit().putBoolean("auto_org", v).apply()
    var region: String
        get() = sp.getString("region", "AR") ?: "AR"
        set(v) = sp.edit().putString("region", v).apply()
    var lastOrganizeReport: String
        get() = sp.getString("org_report", "") ?: ""
        set(v) = sp.edit().putString("org_report", v).apply()

    // ---- Favoritos (por id) ----
    private fun readItems(key: String): MutableList<MediaItem> =
        MediaItem.listFromJson(sp.getString(key, "[]") ?: "[]").toMutableList()

    private fun writeItems(key: String, l: List<MediaItem>) =
        sp.edit().putString(key, MediaItem.listToJson(l)).apply()

    fun favorites(): List<MediaItem> = readItems("fav")
    fun isFavorite(id: String) = favorites().any { it.id == id }
    fun toggleFavorite(item: MediaItem): Boolean {
        val l = readItems("fav")
        val existing = l.indexOfFirst { it.id == item.id }
        return if (existing >= 0) { l.removeAt(existing); writeItems("fav", l); false }
        else { l.add(0, item); writeItems("fav", l); true }
    }

    // ---- Historial ----
    fun history(): List<MediaItem> = readItems("hist")
    fun addHistory(item: MediaItem) {
        val l = readItems("hist")
        l.removeAll { it.id == item.id }
        l.add(0, item)
        writeItems("hist", l.take(100))
    }
    fun clearHistory() = writeItems("hist", emptyList())

    // ---- Listas de reproducción ----
    fun playlistNames(): List<String> = playlistsObj().keys().asSequence().toList().sorted()
    private fun playlistsObj(): JSONObject = runCatching { JSONObject(sp.getString("playlists", "{}") ?: "{}") }.getOrDefault(JSONObject())
    fun playlist(name: String): List<MediaItem> {
        val a = playlistsObj().optJSONArray(name) ?: return emptyList()
        return (0 until a.length()).map { MediaItem.fromJson(a.getJSONObject(it)) }
    }
    fun createPlaylist(name: String) {
        val o = playlistsObj()
        if (!o.has(name) && name.isNotBlank()) { o.put(name.trim(), JSONArray()); sp.edit().putString("playlists", o.toString()).apply() }
    }
    fun deletePlaylist(name: String) {
        val o = playlistsObj(); o.remove(name); sp.edit().putString("playlists", o.toString()).apply()
    }
    fun addToPlaylist(name: String, item: MediaItem) {
        val o = playlistsObj()
        val cur = playlist(name).toMutableList()
        if (cur.none { it.id == item.id }) cur.add(item)
        o.put(name, JSONArray(MediaItem.listToJson(cur)))
        sp.edit().putString("playlists", o.toString()).apply()
    }
    fun removeFromPlaylist(name: String, id: String) {
        val o = playlistsObj()
        val cur = playlist(name).filter { it.id != id }
        o.put(name, JSONArray(MediaItem.listToJson(cur)))
        sp.edit().putString("playlists", o.toString()).apply()
    }

    // ---- Continuidad de reproducción ----
    fun savePosition(id: String, posMs: Long, durMs: Long) {
        val o = runCatching { JSONObject(sp.getString("pos", "{}") ?: "{}") }.getOrDefault(JSONObject())
        if (durMs > 0 && posMs > durMs - 5000) o.remove(id) else o.put(id, posMs)
        sp.edit().putString("pos", o.toString()).apply()
    }
    fun position(id: String): Long =
        runCatching { JSONObject(sp.getString("pos", "{}") ?: "{}").optLong(id, 0L) }.getOrDefault(0L)

    companion object {
        @Volatile private var inst: Prefs? = null
        fun get(ctx: Context): Prefs = inst ?: synchronized(this) { inst ?: Prefs(ctx).also { inst = it } }
    }
}
