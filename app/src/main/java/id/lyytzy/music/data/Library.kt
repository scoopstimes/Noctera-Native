package com.januplatforms.noctera.data

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import org.json.JSONArray
import org.json.JSONObject

data class LibData(
    val song: List<Item> = emptyList(),      // favorit
    val album: List<Item> = emptyList(),
    val artist: List<Item> = emptyList(),
    val playlist: List<Item> = emptyList(),  // playlist YouTube tersimpan
    val recent: List<Item> = emptyList(),
    val custom: List<Playlist> = emptyList(),
    val searches: List<String> = emptyList(),
) {
    fun isEmpty() = song.isEmpty() && album.isEmpty() && artist.isEmpty() && playlist.isEmpty() &&
        recent.isEmpty() && custom.isEmpty() && searches.isEmpty()

    fun listOf(type: String): List<Item> = when (type) {
        "album" -> album; "artist" -> artist; "playlist" -> playlist; else -> song
    }

    fun withList(type: String, items: List<Item>): LibData = when (type) {
        "album" -> copy(album = items); "artist" -> copy(artist = items)
        "playlist" -> copy(playlist = items); else -> copy(song = items)
    }
}

private fun <T> union(a: List<T>, b: List<T>, key: (T) -> String): List<T> {
    val seen = a.mapTo(HashSet(), key)
    return a + b.filter { seen.add(key(it)) }
}

/** Gabungkan dua library tanpa menghilangkan apa pun: [local] didahulukan, lalu yang hanya ada di [other]. */
private fun merge(local: LibData, other: LibData): LibData {
    val byId = other.custom.associateBy { it.id }
    val custom = local.custom.map { p -> byId[p.id]?.let { o -> p.copy(tracks = union(p.tracks, o.tracks) { it.key }) } ?: p } +
        other.custom.filter { o -> local.custom.none { it.id == o.id } }
    return LibData(
        song = union(local.song, other.song) { it.key }, album = union(local.album, other.album) { it.key },
        artist = union(local.artist, other.artist) { it.key }, playlist = union(local.playlist, other.playlist) { it.key },
        recent = union(local.recent, other.recent) { it.key }.take(40),
        custom = custom,
        searches = union(local.searches, other.searches) { it.lowercase() }.take(8),
    )
}

/**
 * Library pribadi (favorit, riwayat, playlist). Skema JSON sama dengan versi web (`lyytzy.library.v1`).
 * Tersimpan per akun di perangkat (`lyytzy.library.v1.<userId>`) dan disinkronkan ke server oleh [Sync].
 */
object Library {
    private const val KEY = "lyytzy.library.v1"
    private var key = KEY
    private lateinit var prefs: SharedPreferences

    /** Dipanggil setiap ada perubahan dari pengguna (bukan dari sinkronisasi). */
    var onChange: (() -> Unit)? = null
    private val _data = MutableStateFlow(LibData())
    val data: StateFlow<LibData> = _data.asStateFlow()

    fun init(context: Context) {
        if (::prefs.isInitialized) return
        prefs = context.applicationContext.getSharedPreferences("lyytzy", Context.MODE_PRIVATE)
        _data.value = load(key)
    }

    private fun load(k: String): LibData =
        runCatching { decode(JSONObject(prefs.getString(k, "{}") ?: "{}")) }.getOrDefault(LibData())

    /**
     * Pindah ke library milik [userId] (null = belum masuk). Dengan [adoptGuest], data lama dari sebelum ada akun
     * digabung ke library akun lalu dihapus dari slot tamu.
     * @return true bila ada data lama yang ikut terbawa (perlu diunggah).
     */
    fun bind(userId: String?, adoptGuest: Boolean = false): Boolean {
        if (!::prefs.isInitialized) return false
        key = if (userId == null) KEY else "$KEY.$userId"
        var d = load(key)
        var seeded = false
        if (userId != null && adoptGuest) {
            val guest = load(KEY)
            if (!guest.isEmpty()) { d = merge(d, guest); seeded = true }
            prefs.edit().remove(KEY).apply()
        }
        _data.value = d
        if (seeded) persist()
        return seeded
    }

    /** Hapus salinan lokal milik [userId] (saat keluar dan semuanya sudah tersinkron). */
    fun forget(userId: String) { if (::prefs.isInitialized) prefs.edit().remove("$KEY.$userId").apply() }

    fun isEmpty() = _data.value.isEmpty()

    fun snapshot(): JSONObject = encode(_data.value)

    /** Ganti isi dengan data dari server. */
    fun replaceFrom(json: JSONObject) { _data.value = decode(json); persist() }

    /** Gabungkan data dari server ke data lokal. */
    fun mergeFrom(json: JSONObject) { _data.update { merge(it, decode(json)) }; persist() }

    private fun persist() {
        if (::prefs.isInitialized) prefs.edit().putString(key, encode(_data.value).toString()).apply()
    }

    private fun items(o: JSONObject, k: String): List<Item> =
        o.optJSONArray(k)?.let { a -> (0 until a.length()).mapNotNull { a.optJSONObject(it)?.let(Item::fromJson) } } ?: emptyList()

    private fun decode(o: JSONObject) = LibData(
        song = items(o, "song"), album = items(o, "album"), artist = items(o, "artist"),
        playlist = items(o, "playlist"), recent = items(o, "recent"),
        custom = o.optJSONArray("custom")?.let { a ->
            (0 until a.length()).mapNotNull { i ->
                a.optJSONObject(i)?.let { p -> Playlist(p.optString("id"), p.optString("name"), items(p, "tracks")) }
            }
        } ?: emptyList(),
        searches = o.optJSONArray("searches")?.let { a -> (0 until a.length()).map { a.optString(it) } } ?: emptyList(),
    )

    private fun arr(list: List<Item>) = JSONArray().also { a -> list.forEach { a.put(it.toJson()) } }

    private fun encode(d: LibData) = JSONObject().apply {
        put("song", arr(d.song)); put("album", arr(d.album)); put("artist", arr(d.artist))
        put("playlist", arr(d.playlist)); put("recent", arr(d.recent))
        put("custom", JSONArray().also { a ->
            d.custom.forEach { p -> a.put(JSONObject().put("id", p.id).put("name", p.name).put("tracks", arr(p.tracks))) }
        })
        put("searches", JSONArray(d.searches))
    }

    private fun edit(block: (LibData) -> LibData) {
        _data.update(block)
        persist()
        onChange?.invoke()
    }

    fun has(item: Item) = _data.value.listOf(item.type).any { it.key == item.key }

    /** @return true bila item sekarang tersimpan. */
    fun toggle(item: Item): Boolean {
        val on = !has(item)
        edit { d ->
            val cur = d.listOf(item.type)
            d.withList(item.type, if (on) listOf(item) + cur else cur.filter { it.key != item.key })
        }
        return on
    }

    fun played(item: Item) = edit { d -> d.copy(recent = (listOf(item) + d.recent.filter { it.key != item.key }).take(40)) }

    fun searched(query: String) = edit { d ->
        d.copy(searches = (listOf(query) + d.searches.filter { !it.equals(query, ignoreCase = true) }).take(8))
    }

    fun forgetRecent() = edit { it.copy(recent = emptyList()) }

    fun forgetSearches() = edit { it.copy(searches = emptyList()) }

    fun playlist(id: String): Playlist? = _data.value.custom.firstOrNull { it.id == id }

    fun createPlaylist(name: String): Playlist {
        val p = Playlist("my-" + System.currentTimeMillis().toString(36), name.trim().take(60), emptyList())
        edit { it.copy(custom = listOf(p) + it.custom) }
        return p
    }

    private fun updatePlaylist(id: String, f: (Playlist) -> Playlist) =
        edit { d -> d.copy(custom = d.custom.map { if (it.id == id) f(it) else it }) }

    fun renamePlaylist(id: String, name: String) = updatePlaylist(id) { it.copy(name = name.trim().take(60)) }

    fun deletePlaylist(id: String) = edit { d -> d.copy(custom = d.custom.filter { it.id != id }) }

    /** @return false bila lagu sudah ada di playlist. */
    fun addTo(id: String, song: Item): Boolean {
        val p = playlist(id) ?: return false
        if (p.tracks.any { it.key == song.key }) return false
        updatePlaylist(id) { it.copy(tracks = it.tracks + song) }
        return true
    }

    fun removeFrom(id: String, trackKey: String) = updatePlaylist(id) { p -> p.copy(tracks = p.tracks.filter { it.key != trackKey }) }
}
