package com.januplatforms.noctera.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.util.Locale
import java.util.concurrent.TimeUnit

/**
 * Resolusi stream bergaya InnerTune (z-huang/InnerTune, GPL-3, modul `innertube`):
 * memanggil `youtubei/v1/player` dengan klien IOS lalu TVHTML5 embedded, dan memakai
 * URL langsung dari `adaptiveFormats` (tanpa dekripsi cipher). Dipakai sebagai cadangan
 * bila innertubex gagal.
 */
object InnerTuneApi {
    private val http by lazy {
        OkHttpClient.Builder().connectTimeout(15, TimeUnit.SECONDS).readTimeout(20, TimeUnit.SECONDS).build()
    }

    private class Client(
        val name: String, val version: String, val apiKey: String, val ua: String,
        val osVersion: String? = null, val embed: Boolean = false,
    )

    private val clients = listOf(
        Client("IOS", "19.29.1", "AIzaSyB-63vPrdThhKuerbB2N_l7Kwwcxj6yUAc",
            "com.google.ios.youtube/19.29.1 (iPhone16,2; U; CPU iOS 17_5_1 like Mac OS X;)", "17.5.1.21F90"),
        Client("TVHTML5_SIMPLY_EMBEDDED_PLAYER", "2.0", "AIzaSyDCU8hByM-4DrUqRUYnGn-3llEO78bcxq8",
            "Mozilla/5.0 (PlayStation 4 5.55) AppleWebKit/601.2 (KHTML, like Gecko)", embed = true),
    )

    suspend fun stream(videoId: String): Stream = withContext(Dispatchers.IO) {
        val log = StringBuilder()
        for (c in clients) {
            try {
                val s = tryClient(c, videoId)
                if (s != null) return@withContext s
                log.append("• ${c.name}: tidak ada format audio dengan url\n")
            } catch (e: Exception) {
                log.append("• ${c.name}: ${e.message}\n")
            }
        }
        error("InnerTune: semua klien gagal\n$log".trimEnd())
    }

    private fun tryClient(c: Client, videoId: String): Stream? {
        val loc = Locale.getDefault()
        val client = JSONObject()
            .put("clientName", c.name).put("clientVersion", c.version)
            .put("gl", loc.country.ifBlank { "US" }).put("hl", loc.language.ifBlank { "en" })
        c.osVersion?.let { client.put("osVersion", it) }
        val ctx = JSONObject().put("client", client)
        if (c.embed) ctx.put("thirdParty", JSONObject().put("embedUrl", "https://www.youtube.com/watch?v=$videoId"))
        val body = JSONObject().put("context", ctx).put("videoId", videoId).put("contentCheckOk", true).put("racyCheckOk", true)
        val req = Request.Builder()
            .url("https://music.youtube.com/youtubei/v1/player?key=${c.apiKey}&prettyPrint=false")
            .post(body.toString().toRequestBody("application/json".toMediaType()))
            .header("User-Agent", c.ua)
            .header("Origin", "https://music.youtube.com")
            .header("Referer", "https://music.youtube.com/")
            .build()
        http.newCall(req).execute().use { r ->
            val text = r.body.string()
            if (!r.isSuccessful) error("HTTP ${r.code}")
            val json = JSONObject(text)
            val status = json.optJSONObject("playabilityStatus")
            val st = status?.optString("status").orEmpty()
            if (st != "OK") error("playability $st ${status?.optString("reason").orEmpty()}".trim())
            val formats = json.optJSONObject("streamingData")?.optJSONArray("adaptiveFormats") ?: return null
            var best: JSONObject? = null
            for (i in 0 until formats.length()) {
                val f = formats.optJSONObject(i) ?: continue
                if (!f.optString("mimeType").startsWith("audio/") || f.optString("url").isBlank()) continue
                if (best == null || f.optInt("bitrate") > best.optInt("bitrate")) best = f
            }
            val f = best ?: return null
            val len = f.optString("contentLength").toLongOrNull()
            return Stream(
                url = f.getString("url"), info = Item(type = "song", id = videoId, videoId = videoId),
                headers = mapOf("User-Agent" to c.ua), contentLength = len,
                bitrate = f.optInt("bitrate").takeIf { it > 0 }, mimeType = f.optString("mimeType").substringBefore(';'),
                chunkBytes = 1_048_576, client = "InnerTune/${c.name}",
            )
        }
    }
}
