package id.lyytzy.music.data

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
    fun listOf(type: String): List<Item> = when (type) {
        "album" -> album; "artist" -> artist; "playlist" -> playlist; else -> song
    }

    fun withList(type: String, items: List<Item>): LibData = when (type) {
        "album" -> copy(album = items); "artist" -> copy(artist = items)
        "playlist" -> copy(playlist = items); else -> copy(song = items)
    }
}

/** Library pribadi (favorit, riwayat, playlist). Skema JSON sama dengan versi web (`lyytzy.library.v1`). */
object Library {
    private const val KEY = "lyytzy.library.v1"
    private lateinit var prefs: SharedPreferences
    private val _data = MutableStateFlow(LibData())
    val data: StateFlow<LibData> = _data.asStateFlow()

    fun init(context: Context) {
        if (::prefs.isInitialized) return
        prefs = context.applicationContext.getSharedPreferences("lyytzy", Context.MODE_PRIVATE)
        runCatching { _data.value = decode(JSONObject(prefs.getString(KEY, "{}") ?: "{}")) }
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
        if (::prefs.isInitialized) prefs.edit().putString(KEY, encode(_data.value).toString()).apply()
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
