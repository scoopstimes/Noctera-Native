package com.januplatforms.noctera.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import org.json.JSONTokener
import java.net.URLEncoder
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import kotlin.coroutines.coroutineContext


/**
 * Adapter katalog YouTube Music lewat server publik yang kompatibel dengan Piped.
 * Juga menyediakan URL audio (audioStreams) untuk ExoPlayer lewat [stream].
 * Server dirotasi otomatis saat salah satunya gagal.
 */
object PipedApi {
    private val FALLBACKS = listOf(
        "https://pipedapi.ducks.party",
        "https://api.piped.private.coffee",
        "https://pipedapi.adminforge.de",
        "https://pipedapi.leptons.xyz",
    )

    /** Isi untuk memakai instans Piped sendiri (diutamakan sebelum fallback). */
    var customBase: String = ""
        set(value) { field = value.trim().trimEnd('/') ; if (field.isNotEmpty()) preferred = field }

    private const val TTL = 3 * 60 * 1000L
    private val client = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(12, TimeUnit.SECONDS)
        .callTimeout(15, TimeUnit.SECONDS)
        .build()
    private val cache = ConcurrentHashMap<String, Pair<Long, String>>()

    @Volatile var preferred: String = FALLBACKS[0]
        private set

    val bases: List<String> get() = (listOf(customBase) + FALLBACKS).filter { it.isNotEmpty() }.distinct()
    private fun ordered(): List<String> = (listOf(preferred) + bases).distinct()

    private fun enc(s: String) = URLEncoder.encode(s, "UTF-8")

    // ---------- HTTP ----------
    private suspend fun requestFrom(base: String, path: String): String = withContext(Dispatchers.IO) {
        val req = Request.Builder().url(base + path).header("Accept", "application/json").build()
        client.newCall(req).execute().use { res ->
            if (!res.isSuccessful) throw RuntimeException("HTTP ${res.code}")
            val body = res.body?.string().orEmpty()
            val parsed = runCatching { JSONTokener(body).nextValue() }.getOrNull()
            if (parsed is JSONObject) {
                val err = parsed.optString("error")
                if (err.isNotEmpty() && err != "null") throw RuntimeException(parsed.optString("message", err))
            }
            body
        }
    }

    private suspend fun get(path: String, fresh: Boolean = false): String {
        if (!fresh) cache[path]?.let { (at, data) -> if (System.currentTimeMillis() - at < TTL) return data }
        val failures = mutableListOf<String>()
        for (base in ordered()) {
            coroutineContext.ensureActive()
            try {
                val data = requestFrom(base, path)
                preferred = base
                cache[path] = System.currentTimeMillis() to data
                return data
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                failures += "${base.removePrefix("https://")}: ${e.message ?: "network error"}"
            }
        }
        throw RuntimeException("Semua server katalog gagal dijangkau. Periksa koneksi internet.\n${failures.joinToString("\n")}")
    }

    // ---------- Normalisasi ----------
    private fun JSONObject.first(vararg keys: String): String {
        for (k in keys) {
            val v = opt(k)
            if (v is String || v is Number) {
                val s = v.toString().trim()
                if (s.isNotEmpty()) return s
            }
        }
        return ""
    }

    private fun JSONObject.num(vararg keys: String): Long {
        for (k in keys) {
            val v = opt(k)
            if (v is Number && v.toLong() != 0L) return v.toLong()
            if (v is String) v.toLongOrNull()?.takeIf { it != 0L }?.let { return it }
        }
        return 0
    }

    private fun secondsOf(o: JSONObject, vararg keys: String): Int {
        for (k in keys) {
            val v = o.opt(k)
            val n: Double = when {
                v is Number -> v.toDouble()
                v is String && Regex("^\\d+(:\\d{1,2}){1,2}$").matches(v) ->
                    v.split(":").fold(0.0) { acc, p -> acc * 60 + p.toDouble() }
                v is String -> v.toDoubleOrNull() ?: 0.0
                else -> 0.0
            }
            if (n > 0) return (if (n > 10000) n / 1000 else n).toInt()
        }
        return 0
    }

    private fun cleanUrl(value: String): String = when {
        value.startsWith("http://") || value.startsWith("https://") -> value
        value.startsWith("//") -> "https:$value"
        value.startsWith("/") -> preferred + value
        else -> ""
    }

    private fun normalize(o: JSONObject?, forced: String? = null): Item? {
        if (o == null) return null
        val videoId = Item.extractVideoId(o.first("videoId", "id", "url"))
        val rawType = o.first("type").lowercase()
        val type = forced ?: when {
            "playlist" in rawType -> "playlist"
            "album" in rawType -> "album"
            "channel" in rawType -> "artist"
            else -> "song"
        }
        val title = o.first("title", "name")
        if (title.isEmpty()) return null
        val artist = o.first("uploaderName", "artist", "author", "subtitle", "uploader")
        val thumbs = o.optJSONArray("thumbnails")
        val lastThumb = thumbs?.optJSONObject(thumbs.length() - 1)?.optString("url").orEmpty()
        val original = cleanUrl(o.first("thumbnail", "thumbnailUrl", "avatarUrl", "art", "cover").ifEmpty { lastThumb })
        // Hasil pencarian hanya membawa thumbnail kecil; simpan URL maxres, komponen UI punya fallback.
        val art = if (videoId.isNotEmpty()) "https://i.ytimg.com/vi/$videoId/maxresdefault.jpg" else original
        val id = o.first("id", "videoId", "channelId", "playlistId", "url").ifEmpty { videoId }
        val tags = o.optJSONArray("tags")?.let { a -> (0 until a.length()).map { a.optString(it) }.filter { it.isNotBlank() }.take(8) } ?: emptyList()
        val videosArr = o.optJSONArray("videos")
        return Item(
            type = type, id = id, videoId = if (type == "song") videoId else "", title = title, artist = artist,
            artistId = o.first("uploaderUrl", "channelId").substringAfterLast('/'),
            album = o.first("album", "albumName"), albumId = o.first("albumId"),
            art = art, thumbnail = original.ifEmpty { art },
            link = if (videoId.isNotEmpty()) "https://www.youtube.com/watch?v=$videoId" else "",
            duration = secondsOf(o, "duration", "durationSeconds", "length"),
            date = o.first("uploadedDate", "releaseDate", "uploadDate"),
            description = o.first("description"), genre = o.first("genre", "category"),
            views = o.num("views", "viewCount"), subscribers = o.num("uploaderSubscribers", "subscriberCount"),
            verified = o.optBoolean("uploaderVerified"),
            count = videosArr?.length() ?: o.num("videos", "trackCount").toInt(),
            tags = tags,
        )
    }

    private fun itemsFrom(json: Any?, forced: String?): List<Item> {
        val rows: JSONArray? = when (json) {
            is JSONArray -> json
            is JSONObject -> listOf("items", "relatedStreams", "videos", "results", "content", "latestVideos")
                .firstNotNullOfOrNull { k -> json.optJSONArray(k) }
            else -> null
        }
        rows ?: return emptyList()
        return (0 until rows.length()).mapNotNull { normalize(rows.optJSONObject(it), forced) }
    }

    // ---------- Endpoint publik ----------
    private val filters = mapOf("song" to "music_songs", "album" to "music_albums", "artist" to "music_artists", "playlist" to "music_playlists")

    suspend fun search(query: String, type: String = "song", limit: Int = 20): List<Item> {
        val q = query.trim()
        if (q.isEmpty()) return emptyList()
        val raw = get("/search?q=${enc(q)}&filter=${filters[type] ?: filters.getValue("song")}")
        return itemsFrom(JSONTokener(raw).nextValue(), type)
            .filter { type != "song" || it.vid.isNotEmpty() }
            .take(limit.coerceAtLeast(1))
    }

    suspend fun detail(type: String, id: String): Detail {
        val route = mapOf("song" to "streams", "playlist" to "playlists", "artist" to "channel", "album" to "playlists")[type]
            ?: error("Jenis detail tidak didukung: $type")
        val raw = get("/$route/${enc(id)}")
        val data = JSONTokener(raw).nextValue() as? JSONObject ?: error("Respons server tidak valid.")
        if (type == "song") {
            val withId = JSONObject(data.toString()).apply { if (first("videoId").isEmpty()) put("videoId", id) }
            val info = normalize(withId, "song") ?: error("Detail lagu tidak ditemukan.")
            return Detail(info, itemsFrom(data.optJSONArray("relatedStreams"), "song"))
        }
        val withId = JSONObject(data.toString()).apply { if (first("id").isEmpty()) put("id", id) }
        val info = normalize(withId, type) ?: Item(type = type, id = id, title = data.first("name", "title"), artist = data.first("uploader"))
        val tracks = itemsFrom(
            data.optJSONArray("relatedStreams") ?: data.optJSONArray("videos") ?: data.optJSONArray("latestVideos"), "song",
        )
        return Detail(info, tracks)
    }

    /** Pilih aliran audio terbaik (AAC/MP4 bila ada, bitrate tertinggi, trek asli bukan dubbing). */
    suspend fun stream(videoId: String, fresh: Boolean = false): Stream {
        val raw = get("/streams/${enc(videoId)}", fresh)
        val data = JSONTokener(raw).nextValue() as? JSONObject ?: error("Respons server tidak valid.")
        val arr = data.optJSONArray("audioStreams") ?: error("Server tidak mengembalikan aliran audio untuk lagu ini.")
        val all = (0 until arr.length()).mapNotNull { arr.optJSONObject(it) }
            .filter { !it.optBoolean("videoOnly") && it.optString("url").startsWith("http") }
        val original = all.filter { o -> o.optString("audioTrackType").let { it.isEmpty() || it == "null" || it.equals("ORIGINAL", true) } }
            .ifEmpty { all }
        val best = original.filter { it.optString("mimeType").contains("mp4") }.maxByOrNull { it.optInt("bitrate") }
            ?: original.maxByOrNull { it.optInt("bitrate") }
            ?: error("Tidak ada aliran audio yang bisa diputar.")
        val withId = JSONObject(data.toString()).apply { if (first("videoId").isEmpty()) put("videoId", videoId) }
        val info = normalize(withId, "song") ?: Item(type = "song", id = videoId, videoId = videoId, title = data.first("title"))
        return Stream(best.getString("url"), info)
    }

    /** Untuk halaman Diagnostik: kembalikan server aktif + JSON mentah. */
    suspend fun inspect(endpoint: String, value: String, entity: String): Pair<String, String> {
        val path = if (endpoint == "search") "/search?q=${enc(value)}&filter=${filters[entity] ?: filters.getValue("song")}"
        else "/${mapOf("song" to "streams", "playlist" to "playlists", "artist" to "channel", "album" to "playlists")[endpoint] ?: endpoint}/${enc(value)}"
        val raw = get(path)
        val pretty = when (val v = JSONTokener(raw).nextValue()) {
            is JSONObject -> v.toString(2)
            is JSONArray -> v.toString(2)
            else -> raw
        }
        return preferred to pretty
    }
}
