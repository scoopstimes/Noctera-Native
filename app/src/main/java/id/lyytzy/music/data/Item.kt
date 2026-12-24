package com.januplatforms.noctera.data

import org.json.JSONArray
import org.json.JSONObject

/** Satu entitas katalog: lagu, album, artis, atau playlist (setara objek hasil `normalize` di api.js). */
data class Item(
    val type: String = "song",
    val id: String = "",
    val videoId: String = "",
    val title: String = "",
    val artist: String = "",
    val artistId: String = "",
    val album: String = "",
    val albumId: String = "",
    val art: String = "",
    val thumbnail: String = "",
    val link: String = "",
    val duration: Int = 0,
    val date: String = "",
    val description: String = "",
    val genre: String = "",
    val views: Long = 0,
    val subscribers: Long = 0,
    val verified: Boolean = false,
    val count: Int = 0,
    val tags: List<String> = emptyList(),
) {
    /** Kunci unik; sama dengan `library.key` di versi web. */
    val key: String get() = "$type:${id.ifEmpty { "$title|$artist" }}"

    /** ID video YouTube yang valid (11 karakter) atau string kosong. */
    val vid: String get() = extractVideoId(videoId.ifEmpty { id })

    fun toJson(): JSONObject = JSONObject().apply {
        put("type", type); put("id", id); put("videoId", videoId); put("title", title)
        put("artist", artist); put("artistId", artistId); put("album", album); put("albumId", albumId)
        put("art", art); put("thumbnail", thumbnail); put("link", link); put("duration", duration)
        put("date", date); put("description", description); put("genre", genre)
        put("views", views); put("subscribers", subscribers); put("verified", verified)
        put("count", count); put("tags", JSONArray(tags))
    }

    companion object {
        private val ID = Regex("^[A-Za-z0-9_-]{11}$")
        private val WATCH = Regex("[?&]v=([A-Za-z0-9_-]{11})")
        private val SHORT = Regex("youtu\\.be/([A-Za-z0-9_-]{11})")

        fun extractVideoId(raw: String): String {
            val s = raw.trim()
            if (ID.matches(s)) return s
            WATCH.find(s)?.let { return it.groupValues[1] }
            SHORT.find(s)?.let { return it.groupValues[1] }
            return ""
        }

        fun fromJson(o: JSONObject): Item = Item(
            type = o.optString("type", "song"), id = o.optString("id"), videoId = o.optString("videoId"),
            title = o.optString("title"), artist = o.optString("artist"), artistId = o.optString("artistId"),
            album = o.optString("album"), albumId = o.optString("albumId"), art = o.optString("art"),
            thumbnail = o.optString("thumbnail"), link = o.optString("link"), duration = o.optInt("duration"),
            date = o.optString("date"), description = o.optString("description"), genre = o.optString("genre"),
            views = o.optLong("views"), subscribers = o.optLong("subscribers"), verified = o.optBoolean("verified"),
            count = o.optInt("count"),
            tags = o.optJSONArray("tags")?.let { a -> (0 until a.length()).map { a.optString(it) } } ?: emptyList(),
        )
    }
}

data class Playlist(val id: String, val name: String, val tracks: List<Item>)
