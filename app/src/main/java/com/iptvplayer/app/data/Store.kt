package com.iptvplayer.app.data

import android.content.Context
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

/**
 * Armazenamento local (SharedPreferences privado do app).
 * Atenção: a senha fica em texto simples dentro do armazenamento privado do app (sem criptografia).
 */
class Store(context: Context) {
    private val prefs = context.applicationContext
        .getSharedPreferences("iptv_player", Context.MODE_PRIVATE)
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    fun saveCredentials(c: Credentials) {
        prefs.edit()
            .putString("url", c.baseUrl)
            .putString("user", c.username)
            .putString("pass", c.password)
            .apply()
    }

    fun loadCredentials(): Credentials? {
        val url = prefs.getString("url", null)
        val user = prefs.getString("user", null)
        val pass = prefs.getString("pass", null)
        if (url.isNullOrBlank() || user.isNullOrBlank() || pass == null) return null
        return Credentials(url, user, pass)
    }

    fun clearCredentials() {
        prefs.edit().remove("url").remove("user").remove("pass").apply()
    }

    fun liveFormat(): String = prefs.getString("live_format", "ts") ?: "ts"

    fun setLiveFormat(format: String) {
        prefs.edit().putString("live_format", format).apply()
    }

    fun favorites(accountKey: String): List<Item> = readList("fav_$accountKey")

    fun saveFavorites(accountKey: String, list: List<Item>) = writeList("fav_$accountKey", list)

    fun history(accountKey: String): List<HistoryEntry> = readList("hist_$accountKey")

    fun saveHistory(accountKey: String, list: List<HistoryEntry>) = writeList("hist_$accountKey", list)

    private inline fun <reified T> readList(key: String): List<T> = try {
        val raw = prefs.getString(key, null)
        if (raw == null) emptyList() else json.decodeFromString<List<T>>(raw)
    } catch (e: Exception) {
        emptyList()
    }

    private inline fun <reified T> writeList(key: String, list: List<T>) {
        prefs.edit().putString(key, json.encodeToString(list)).apply()
    }
}
