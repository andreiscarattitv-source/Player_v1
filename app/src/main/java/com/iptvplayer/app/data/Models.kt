package com.iptvplayer.app.data

import kotlinx.serialization.Serializable

@Serializable
enum class Kind { LIVE, MOVIE, SERIES, EPISODE }

/** Um canal, filme, série ou episódio. */
@Serializable
data class Item(
    val kind: Kind,
    val id: String,
    val name: String,
    val icon: String? = null,
    val ext: String? = null,
    val categoryId: String? = null,
    val rating: String? = null,
) {
    val key: String get() = "${kind.name}:$id"
}

data class Category(val id: String, val name: String)

@Serializable
data class HistoryEntry(val item: Item, val watchedAt: Long)

data class Credentials(
    val baseUrl: String,
    val username: String,
    val password: String,
) {
    /** Favoritos e histórico são guardados por usuário. */
    val accountKey: String get() = username.lowercase()
}

data class Account(
    val username: String,
    val status: String,
    val expiresAtMillis: Long?,
    val createdAtMillis: Long?,
    val isTrial: Boolean,
    val activeConnections: Int?,
    val maxConnections: Int?,
    val serverUrl: String?,
    val serverTimezone: String?,
    val allowedFormats: List<String>,
) {
    val isExpired: Boolean
        get() = expiresAtMillis != null && expiresAtMillis < System.currentTimeMillis()
}

data class EpisodeInfo(
    val id: String,
    val title: String,
    val season: Int,
    val number: Int,
    val ext: String,
    val icon: String?,
    val plot: String?,
)

data class SeriesDetail(
    val item: Item,
    val plot: String?,
    val cover: String?,
    val genre: String?,
    val episodes: List<EpisodeInfo>,
)

data class VodDetail(
    val item: Item,
    val plot: String?,
    val genre: String?,
    val releaseDate: String?,
    val duration: String?,
    val rating: String?,
)
