package com.januplatforms.noctera.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import org.json.JSONTokener
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

data class LyricLine(val time: Float?, val text: String)
data class LyricsResult(val lines: List<LyricLine>, val synced: Boolean)

/** Lirik dari LRCLIB (https://lrclib.net), termasuk lirik tersinkronisasi. */
object Lyrics {
    private val client = OkHttpClient.Builder().callTimeout(12, TimeUnit.SECONDS).build()
    private fun enc(s: String) = URLEncoder.encode(s, "UTF-8")
    private val LRC = Regex("^\\[(\\d+):(\\d+(?:\\.\\d+)?)]\\s?(.*)$")

    private fun fetch(url: String): Pair<Int, String> {
        val req = Request.Builder().url(url).header("Accept", "application/json").build()
        client.newCall(req).execute().use { return it.code to (it.body?.string().orEmpty()) }
    }

    private fun parseSynced(text: String): List<LyricLine> = text.lines().mapNotNull { row ->
        val m = LRC.find(row.trim()) ?: return@mapNotNull null
        val t = m.groupValues[1].toFloat() * 60f + m.groupValues[2].toFloat()
        LyricLine(t, m.groupValues[3].trim().ifEmpty { "♪" })
    }

    suspend fun load(t: Item, durationSec: Int): LyricsResult = withContext(Dispatchers.IO) {
        val base = "artist_name=${enc(t.artist)}&track_name=${enc(t.title)}"
        var q = base
        val dur = if (t.duration > 0) t.duration else durationSec
        if (dur > 0) q += "&duration=$dur"
        if (t.album.isNotEmpty()) q += "&album_name=${enc(t.album)}"

        var (code, body) = fetch("https://lrclib.net/api/get?$q")
        var obj: JSONObject? = null
        if (code == 404) {
            val (c2, b2) = fetch("https://lrclib.net/api/search?$base")
            if (c2 in 200..299) {
                val rows = JSONTokener(b2).nextValue() as? JSONArray
                if (rows != null) {
                    val all = (0 until rows.length()).mapNotNull { rows.optJSONObject(it) }
                    obj = all.firstOrNull { it.optString("syncedLyrics").let { s -> s.isNotEmpty() && s != "null" } } ?: all.firstOrNull()
                }
            } else if (c2 != 404) error("LRCLIB merespons HTTP $c2.")
        } else if (code in 200..299) {
            obj = JSONTokener(body).nextValue() as? JSONObject
        } else error("LRCLIB merespons HTTP $code.")

        val synced = obj?.optString("syncedLyrics").orEmpty().takeIf { it != "null" }.orEmpty()
        val syncedLines = parseSynced(synced)
        if (syncedLines.isNotEmpty()) return@withContext LyricsResult(syncedLines, true)
        val plain = obj?.optString("plainLyrics").orEmpty().takeIf { it != "null" }.orEmpty()
        LyricsResult(plain.lines().map { it.trim() }.filter { it.isNotEmpty() }.map { LyricLine(null, it) }, false)
    }
}
