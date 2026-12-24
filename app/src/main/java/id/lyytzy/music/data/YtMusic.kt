package com.januplatforms.noctera.data

import com.metrolist.innertubex.InnerTube
import com.metrolist.innertubex.cipher.PlayerConfigRepository
import com.metrolist.innertubex.cipher.RemotePlayerConfigStore
import com.metrolist.innertubex.cipher.YouTubeCipherService
import com.metrolist.innertubex.extraction.AudioQuality
import com.metrolist.innertubex.extraction.ContentHints
import com.metrolist.innertubex.extraction.InnerTubeExtractor
import com.metrolist.innertubex.extraction.StreamResolveException
import com.metrolist.innertubex.extraction.YtConfigParserImpl
import com.metrolist.innertubex.models.YouTubeClient
import com.metrolist.innertubex.models.YouTubeLocale
import io.ktor.client.HttpClient
import io.ktor.client.engine.okhttp.OkHttp
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.statement.bodyAsText
import io.ktor.serialization.kotlinx.json.json
import kotlinx.serialization.json.Json
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale

/**
 * Katalog + stream YouTube Music lewat library innertubex (InnerTube, pemilihan klien otomatis,
 * dekripsi cipher). Parser di sini bersifat generik: mengenali jenis item dari endpoint navigasi,
 * bukan dari teks, sehingga tidak bergantung pada bahasa.
 */
object YtMusic {
    private val http by lazy {
        HttpClient(OkHttp) {
            install(ContentNegotiation) { json(Json { ignoreUnknownKeys = true; isLenient = true }) }
        }
    }
    private val innerTube by lazy { InnerTube(http) }
    private val extractor by lazy {
        val store = RemotePlayerConfigStore(httpClient = http, repository = PlayerConfigRepository.disabled())
        val cipher = YouTubeCipherService(http, store)
        InnerTubeExtractor(
            configParser = YtConfigParserImpl(http, innerTube, store, cipherService = cipher),
            cipherService = cipher,
            innerTube = innerTube,
        )
    }

    private val prepareLock = Mutex()
    private var prepared = false
    private val lastProfile = HashMap<String, String>()

    private suspend fun prepare() {
        prepareLock.withLock {
            if (prepared) return@withLock
            val l = Locale.getDefault()
            if (l.country.isNotEmpty() && l.language.isNotEmpty()) innerTube.locale = YouTubeLocale(gl = l.country, hl = l.language)
            if (innerTube.visitorData.isNullOrBlank()) innerTube.visitorData = innerTube.fetchFreshVisitorData()
            prepared = true
        }
    }

    // ---------- Pencarian ----------
    private val searchParams = mapOf(
        "song" to "EgWKAQIIAWoKEAkQBRAKEAMQBA%3D%3D",
        "album" to "EgWKAQIYAWoKEAkQChAFEAMQBA%3D%3D",
        "artist" to "EgWKAQIgAWoKEAkQChAFEAMQBA%3D%3D",
        "playlist" to "EgeKAQQoADgBagwQDhAKEAMQBRAJEAQ%3D",
    )

    suspend fun search(query: String, type: String = "song", limit: Int = 20): List<Item> {
        val q = query.trim()
        if (q.isEmpty()) return emptyList()
        prepare()
        val json = JSONObject(innerTube.search(YouTubeClient.WEB_REMIX, query = q, params = searchParams[type]).bodyAsText())
        val out = ArrayList<Item>()
        walk(json) { key, node ->
            if (key == "musicResponsiveListItemRenderer") parseResponsive(node, null)?.let(out::add)
        }
        return out.filter { it.type == type }.distinctBy { it.key }.take(limit.coerceAtLeast(1))
    }

    // ---------- Detail ----------
    suspend fun detail(type: String, id: String): Detail {
        prepare()
        if (type == "song") {
            val json = JSONObject(innerTube.next(YouTubeClient.WEB_REMIX, videoId = id).bodyAsText())
            val rows = ArrayList<Item>()
            walk(json) { key, node -> if (key == "playlistPanelVideoRenderer") parsePanel(node)?.let(rows::add) }
            val info = rows.firstOrNull { it.videoId == id } ?: rows.firstOrNull() ?: error("Detail lagu tidak ditemukan.")
            return Detail(info, rows.filter { it.videoId != info.videoId })
        }
        val browseId = when (type) {
            "artist" -> id
            else -> if (id.startsWith("MPRE") || id.startsWith("VL")) id else "VL$id"
        }
        val json = JSONObject(innerTube.browse(YouTubeClient.WEB_REMIX, browseId = browseId).bodyAsText())
        val header = findHeader(json)
        val title = header?.optJSONObject("title").runText()
        val subtitleRuns = (header?.optJSONObject("subtitle") ?: header?.optJSONObject("straplineTextOne"))?.optJSONArray("runs")
        val headerArtist = subtitleRuns.firstRunWithPrefix("UC")?.optString("text").orEmpty()
        val headerArtistId = subtitleRuns.firstRunWithPrefix("UC")?.browseId().orEmpty()
        val art = header?.let { thumbnailOf(it) }.orEmpty()
        val description = header?.optJSONObject("description")?.let { d ->
            d.optJSONObject("musicDescriptionShelfRenderer")?.optJSONObject("description").runText().ifEmpty { d.runText() }
        }.orEmpty()
        val songs = ArrayList<Item>()
        walk(json) { key, node ->
            if (key == "musicResponsiveListItemRenderer") parseResponsive(node, "song")?.let(songs::add)
        }
        val tracks = songs.filter { it.videoId.isNotEmpty() }.distinctBy { it.videoId }.map {
            it.copy(
                artist = it.artist.ifEmpty { headerArtist },
                artistId = it.artistId.ifEmpty { headerArtistId },
                album = it.album.ifEmpty { if (type == "album") title else "" },
                art = it.art.ifEmpty { art },
            )
        }
        val info = Item(
            type = type, id = id, title = title.ifEmpty { id }, artist = if (type == "artist") "" else headerArtist,
            artistId = headerArtistId, art = art, thumbnail = art, description = description, count = tracks.size,
        )
        return Detail(info, tracks)
    }

    // ---------- Stream ----------
    suspend fun stream(videoId: String, fresh: Boolean = false): Stream {
        prepare()
        val hints = ContentHints(wantVideo = false).withStreamCapabilities(
            allowHls = true, allowSabr = false, allowBoundedRange = true, allowProgressive = true,
        )
        val excluded = if (fresh) lastProfile[videoId]?.let { setOf(it) } ?: emptySet() else emptySet()
        val s = try {
            extractor.extract(videoId = videoId, hints = hints, excludedClients = excluded, audioQuality = Settings.audioQuality())
        } catch (e: StreamResolveException) {
            throw RuntimeException(describe(e), e)
        } ?: error("Tidak ada aliran audio yang bisa diputar untuk lagu ini.")
        lastProfile[videoId] = s.profileId
        val chunk = run {
            val limit = s.rangeChunkSizeBytes.coerceIn(1L, 1_048_576L)
            val bps = s.bitrate?.takeIf { it > 0 }?.let { it / 8L }
            minOf(limit, bps?.times(60L) ?: limit).toInt()
        }
        return Stream(
            url = s.audioUrl, info = Item(type = "song", id = videoId, videoId = videoId),
            headers = s.headers, contentLength = s.contentLengthBytes, bitrate = s.bitrate,
            mimeType = s.mimeType, chunkBytes = chunk, client = s.clientName,
        )
    }

    /** Pesan galat lengkap: alasan, rantai penyebab, dan percobaan per klien (untuk Diagnostik). */
    private fun describe(e: StreamResolveException): String {
        val causes = generateSequence(e.cause) { it.cause }.take(4).joinToString("\n") { "  ↳ ${it::class.simpleName}: ${it.message}" }
        val attempts = e.diagnostics?.attempts?.joinToString("\n") { "  • $it" }.orEmpty()
        return buildString {
            append("InnerTube ${e.reason}: ${e.message}")
            if (causes.isNotEmpty()) append("\n").append(causes)
            if (attempts.isNotEmpty()) append("\nPercobaan klien:\n").append(attempts.take(1500))
        }
    }

    // ---------- Parser generik ----------
    private fun walk(node: Any?, visit: (String, JSONObject) -> Unit) {
        when (node) {
            is JSONObject -> {
                val keys = node.keys()
                while (keys.hasNext()) {
                    val k = keys.next()
                    val v = node.opt(k)
                    if (v is JSONObject) visit(k, v)
                    walk(v, visit)
                }
            }
            is JSONArray -> for (i in 0 until node.length()) walk(node.opt(i), visit)
        }
    }

    private fun JSONObject?.runText(): String {
        val runs = this?.optJSONArray("runs") ?: return ""
        return (0 until runs.length()).joinToString("") { runs.optJSONObject(it)?.optString("text").orEmpty() }
    }

    private fun JSONObject.browseId(): String =
        optJSONObject("navigationEndpoint")?.optJSONObject("browseEndpoint")?.optString("browseId").orEmpty()

    private fun JSONArray?.firstRunWithPrefix(prefix: String): JSONObject? {
        this ?: return null
        for (i in 0 until length()) {
            val r = optJSONObject(i) ?: continue
            if (r.browseId().startsWith(prefix)) return r
        }
        return null
    }

    private val DURATION = Regex("^\\d+(:\\d{2}){1,2}$")

    /** Ambil URL thumbnail terbesar, diperbesar untuk URL googleusercontent (=wN-hN). */
    private fun bestThumb(arr: JSONArray?): String {
        val url = arr?.optJSONObject((arr.length() - 1).coerceAtLeast(0))?.optString("url").orEmpty()
        return if (url.contains("googleusercontent") || url.contains("ggpht")) url.replace(Regex("=w\\d+-h\\d+.*$"), "=w544-h544") else url
    }

    private fun thumbnailOf(node: JSONObject): String {
        val t = node.optJSONObject("thumbnail")
        val arr = t?.optJSONObject("musicThumbnailRenderer")?.optJSONObject("thumbnail")?.optJSONArray("thumbnails")
            ?: t?.optJSONObject("croppedSquareThumbnailRenderer")?.optJSONObject("thumbnail")?.optJSONArray("thumbnails")
            ?: t?.optJSONArray("thumbnails")
            ?: node.optJSONObject("foregroundThumbnail")?.optJSONObject("musicThumbnailRenderer")?.optJSONObject("thumbnail")?.optJSONArray("thumbnails")
        return bestThumb(arr)
    }

    private fun findHeader(json: JSONObject): JSONObject? {
        var found: JSONObject? = null
        walk(json) { key, node ->
            if (found == null && key in setOf(
                    "musicResponsiveHeaderRenderer", "musicDetailHeaderRenderer", "musicImmersiveHeaderRenderer", "musicVisualHeaderRenderer",
                )
            ) found = node
        }
        return found
    }

    private fun splitMeta(runs: JSONArray?): Triple<Pair<String, String>, Pair<String, String>, Int> {
        // (artist, artistId), (album, albumId), duration detik
        var artist = ""; var artistId = ""; var album = ""; var albumId = ""; var dur = 0
        val names = ArrayList<String>()
        if (runs != null) for (i in 0 until runs.length()) {
            val r = runs.optJSONObject(i) ?: continue
            val text = r.optString("text")
            val bid = r.browseId()
            when {
                bid.startsWith("MPRE") -> if (album.isEmpty()) { album = text; albumId = bid }
                bid.startsWith("UC") || bid.startsWith("FEmusic_library_privately_owned_artist") ->
                    if (artist.isEmpty()) { artist = text; artistId = bid } else artist += ", $text"
                DURATION.matches(text.trim()) -> dur = text.trim().split(":").fold(0) { a, p -> a * 60 + p.toInt() }
                text.trim() != "•" && text.isNotBlank() -> names += text.trim()
            }
        }
        if (artist.isEmpty()) artist = names.firstOrNull { !it.matches(Regex("^\\d{4}$")) }.orEmpty()
        return Triple(artist to artistId, album to albumId, dur)
    }

    private fun parseResponsive(r: JSONObject, forced: String?): Item? {
        val cols = r.optJSONArray("flexColumns")
        fun colRuns(i: Int): JSONArray? =
            cols?.optJSONObject(i)?.optJSONObject("musicResponsiveListItemFlexColumnRenderer")?.optJSONObject("text")?.optJSONArray("runs")
        val title = colRuns(0)?.optJSONObject(0)?.optString("text").orEmpty().trim()
        if (title.isEmpty()) return null
        val overlay = r.optJSONObject("overlay")?.optJSONObject("musicItemThumbnailOverlayRenderer")
            ?.optJSONObject("content")?.optJSONObject("musicPlayButtonRenderer")?.optJSONObject("playNavigationEndpoint")
        val videoId = r.optJSONObject("playlistItemData")?.optString("videoId").orEmpty()
            .ifEmpty { overlay?.optJSONObject("watchEndpoint")?.optString("videoId").orEmpty() }
        val browseId = r.optJSONObject("navigationEndpoint")?.optJSONObject("browseEndpoint")?.optString("browseId").orEmpty()
            .ifEmpty { colRuns(0)?.optJSONObject(0)?.browseId().orEmpty() }
        val art = thumbnailOf(r)
        val meta = splitMeta(colRuns(1))
        val (artist, artistId) = meta.first
        val (album, albumId) = meta.second

        val type = when {
            videoId.isNotEmpty() -> "song"
            browseId.startsWith("MPRE") -> "album"
            browseId.startsWith("UC") -> "artist"
            browseId.isNotEmpty() || overlay?.optJSONObject("watchPlaylistEndpoint") != null -> "playlist"
            else -> return null
        }
        if (forced != null && type != forced) return null
        return when (type) {
            "song" -> Item(
                type = "song", id = videoId, videoId = videoId, title = title, artist = artist, artistId = artistId,
                album = album, albumId = albumId, art = art, thumbnail = art, duration = meta.third,
                link = "https://music.youtube.com/watch?v=$videoId",
            )
            "playlist" -> {
                val pid = overlay?.optJSONObject("watchPlaylistEndpoint")?.optString("playlistId").orEmpty().ifEmpty { browseId.removePrefix("VL") }
                Item(type = "playlist", id = pid, title = title, artist = artist, art = art, thumbnail = art,
                    link = "https://music.youtube.com/playlist?list=$pid")
            }
            "album" -> Item(type = "album", id = browseId, title = title, artist = artist, artistId = artistId, art = art, thumbnail = art)
            else -> Item(type = "artist", id = browseId, title = title, art = art, thumbnail = art)
        }
    }

    private fun parsePanel(r: JSONObject): Item? {
        val videoId = r.optString("videoId").ifEmpty { return null }
        val title = r.optJSONObject("title").runText().ifEmpty { return null }
        val meta = splitMeta(r.optJSONObject("longBylineText")?.optJSONArray("runs"))
        val dur = r.optJSONObject("lengthText").runText().trim().takeIf { DURATION.matches(it) }
            ?.split(":")?.fold(0) { a, p -> a * 60 + p.toInt() } ?: meta.third
        val art = bestThumb(r.optJSONObject("thumbnail")?.optJSONArray("thumbnails"))
        return Item(
            type = "song", id = videoId, videoId = videoId, title = title,
            artist = meta.first.first, artistId = meta.first.second, album = meta.second.first, albumId = meta.second.second,
            art = art, thumbnail = art, duration = dur, link = "https://music.youtube.com/watch?v=$videoId",
        )
    }
}
