package com.iptvplayer.app.data

import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException
import java.util.concurrent.TimeUnit

class ApiException(message: String) : Exception(message)

const val USER_AGENT = "IPTVPlayer/1.0 (Android)"

private val httpClient: OkHttpClient by lazy {
    OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()
}

/** Limpa o que o usuário digitou: adiciona http://, remove barra final e sufixos como /player_api.php. */
fun normalizeBaseUrl(raw: String): String {
    var u = raw.trim()
    if (u.isEmpty()) return ""
    if (!u.startsWith("http://", ignoreCase = true) && !u.startsWith("https://", ignoreCase = true)) {
        u = "http://$u"
    }
    u = u.substringBefore('?').substringBefore('#').trimEnd('/')
    val suffixes = listOf("/player_api.php", "/get.php", "/panel_api.php", "/xmltv.php", "/c")
    for (s in suffixes) {
        if (u.endsWith(s, ignoreCase = true)) {
            u = u.dropLast(s.length).trimEnd('/')
        }
    }
    return u
}

private fun JsonElement?.str(): String? = when (this) {
    null -> null
    is JsonNull -> null
    is JsonPrimitive -> content
    else -> null
}

private fun JsonElement?.obj(): JsonObject? = this as? JsonObject

private fun String?.clean(): String? = this?.trim()?.takeIf { it.isNotEmpty() }

class XtreamApi(private val creds: Credentials) {

    private val json = Json { ignoreUnknownKeys = true; isLenient = true }

    private fun apiUrl(action: String?, extra: Map<String, String> = emptyMap()): HttpUrl {
        val base = (creds.baseUrl + "/player_api.php").toHttpUrlOrNull()
            ?: throw ApiException("URL do servidor inválida.")
        return base.newBuilder().apply {
            addQueryParameter("username", creds.username)
            addQueryParameter("password", creds.password)
            if (action != null) addQueryParameter("action", action)
            extra.forEach { (k, v) -> addQueryParameter(k, v) }
        }.build()
    }

    private suspend fun fetch(url: HttpUrl): JsonElement = withContext(Dispatchers.IO) {
        val request = Request.Builder().url(url).header("User-Agent", USER_AGENT).build()
        try {
            httpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    throw ApiException("O servidor respondeu com erro ${response.code}.")
                }
                val body = response.body?.string().orEmpty()
                try {
                    json.parseToJsonElement(body)
                } catch (e: Exception) {
                    throw ApiException("Resposta inválida do servidor. Verifique a URL.")
                }
            }
        } catch (e: IOException) {
            throw ApiException("Não foi possível conectar ao servidor. Verifique a URL e sua internet.")
        }
    }

    suspend fun authenticate(): Account {
        val root = fetch(apiUrl(null)).obj()
            ?: throw ApiException("Resposta inválida do servidor. Verifique a URL.")
        val ui = root["user_info"].obj()
            ?: throw ApiException("Usuário ou senha inválidos.")
        val auth = ui["auth"].str()
        if (auth == "0" || auth.equals("false", ignoreCase = true)) {
            throw ApiException("Usuário ou senha inválidos.")
        }
        fun seconds(key: String): Long? =
            ui[key].str()?.toLongOrNull()?.takeIf { it > 0 }?.times(1000)

        val server = root["server_info"].obj()
        val formats = (ui["allowed_output_formats"] as? JsonArray)
            ?.mapNotNull { it.str() }
            .orEmpty()
        return Account(
            username = ui["username"].str() ?: creds.username,
            status = ui["status"].str() ?: "Active",
            expiresAtMillis = seconds("exp_date"),
            createdAtMillis = seconds("created_at"),
            isTrial = ui["is_trial"].str() == "1",
            activeConnections = ui["active_cons"].str()?.toIntOrNull(),
            maxConnections = ui["max_connections"].str()?.toIntOrNull(),
            serverUrl = server?.get("url").str(),
            serverTimezone = server?.get("timezone").str(),
            allowedFormats = formats,
        )
    }

    suspend fun categories(kind: Kind): List<Category> {
        val action = when (kind) {
            Kind.LIVE -> "get_live_categories"
            Kind.MOVIE -> "get_vod_categories"
            else -> "get_series_categories"
        }
        val arr = fetch(apiUrl(action)) as? JsonArray ?: return emptyList()
        return arr.mapNotNull { e ->
            val o = e.obj() ?: return@mapNotNull null
            val id = o["category_id"].str() ?: return@mapNotNull null
            Category(id, o["category_name"].str().clean() ?: id)
        }
    }

    suspend fun items(kind: Kind): List<Item> {
        val action = when (kind) {
            Kind.LIVE -> "get_live_streams"
            Kind.MOVIE -> "get_vod_streams"
            else -> "get_series"
        }
        val arr = fetch(apiUrl(action)) as? JsonArray ?: return emptyList()
        return withContext(Dispatchers.Default) {
            arr.mapNotNull { e ->
                val o = e.obj() ?: return@mapNotNull null
                val rating = (o["rating"].str() ?: o["rating_5based"].str()).clean()
                    ?.takeIf { it != "0" }
                when (kind) {
                    Kind.LIVE -> {
                        val id = o["stream_id"].str() ?: return@mapNotNull null
                        Item(Kind.LIVE, id, o["name"].str().clean() ?: "Canal $id",
                            icon = o["stream_icon"].str().clean(),
                            categoryId = o["category_id"].str())
                    }
                    Kind.MOVIE -> {
                        val id = o["stream_id"].str() ?: return@mapNotNull null
                        Item(Kind.MOVIE, id, o["name"].str().clean() ?: "Filme $id",
                            icon = o["stream_icon"].str().clean(),
                            ext = o["container_extension"].str().clean(),
                            categoryId = o["category_id"].str(),
                            rating = rating)
                    }
                    else -> {
                        val id = o["series_id"].str() ?: return@mapNotNull null
                        Item(Kind.SERIES, id, o["name"].str().clean() ?: "Série $id",
                            icon = o["cover"].str().clean(),
                            categoryId = o["category_id"].str(),
                            rating = rating)
                    }
                }
            }
        }
    }

    suspend fun seriesInfo(item: Item): SeriesDetail {
        val root = fetch(apiUrl("get_series_info", mapOf("series_id" to item.id))).obj()
            ?: throw ApiException("Resposta inválida do servidor.")
        val info = root["info"].obj()
        // "episodes" pode ser um objeto {"1":[...], "2":[...]} ou uma lista de listas.
        val raw = mutableListOf<JsonElement>()
        fun collect(v: JsonElement) {
            if (v is JsonArray) raw.addAll(v) else raw.add(v)
        }
        when (val eps = root["episodes"]) {
            is JsonObject -> eps.values.forEach { collect(it) }
            is JsonArray -> eps.forEach { collect(it) }
            else -> Unit
        }
        val episodes = raw.mapNotNull { e ->
            val o = e.obj() ?: return@mapNotNull null
            val id = o["id"].str() ?: return@mapNotNull null
            val ei = o["info"].obj()
            EpisodeInfo(
                id = id,
                title = o["title"].str().clean() ?: "Episódio",
                season = o["season"].str()?.toIntOrNull() ?: 1,
                number = o["episode_num"].str()?.toIntOrNull() ?: 0,
                ext = o["container_extension"].str().clean() ?: "mp4",
                icon = ei?.get("movie_image").str().clean(),
                plot = ei?.get("plot").str().clean(),
            )
        }.sortedWith(compareBy({ it.season }, { it.number }))
        return SeriesDetail(
            item = item,
            plot = info?.get("plot").str().clean(),
            cover = info?.get("cover").str().clean() ?: item.icon,
            genre = info?.get("genre").str().clean(),
            episodes = episodes,
        )
    }

    suspend fun vodInfo(item: Item): VodDetail {
        val root = fetch(apiUrl("get_vod_info", mapOf("vod_id" to item.id))).obj()
            ?: throw ApiException("Resposta inválida do servidor.")
        val info = root["info"].obj()
        val data = root["movie_data"].obj()
        val ext = data?.get("container_extension").str().clean() ?: item.ext
        return VodDetail(
            item = item.copy(ext = ext),
            plot = info?.get("plot").str().clean(),
            genre = info?.get("genre").str().clean(),
            releaseDate = (info?.get("releasedate").str() ?: info?.get("release_date").str()).clean(),
            duration = info?.get("duration").str().clean(),
            rating = info?.get("rating").str().clean(),
        )
    }

    /** Lista de URLs a tentar, em ordem. */
    fun streamUrls(item: Item, liveFormat: String): List<String> {
        val b = creds.baseUrl
        val u = Uri.encode(creds.username)
        val p = Uri.encode(creds.password)
        return when (item.kind) {
            Kind.LIVE -> {
                val first = if (liveFormat == "m3u8") "m3u8" else "ts"
                val other = if (first == "ts") "m3u8" else "ts"
                listOf(
                    "$b/live/$u/$p/${item.id}.$first",
                    "$b/live/$u/$p/${item.id}.$other",
                    "$b/$u/$p/${item.id}",
                )
            }
            Kind.MOVIE -> {
                val ext = item.ext?.takeIf { it.isNotBlank() } ?: "mp4"
                listOf("$b/movie/$u/$p/${item.id}.$ext", "$b/$u/$p/${item.id}")
            }
            Kind.EPISODE -> {
                val ext = item.ext?.takeIf { it.isNotBlank() } ?: "mp4"
                listOf("$b/series/$u/$p/${item.id}.$ext", "$b/$u/$p/${item.id}")
            }
            Kind.SERIES -> emptyList()
        }
    }
}
