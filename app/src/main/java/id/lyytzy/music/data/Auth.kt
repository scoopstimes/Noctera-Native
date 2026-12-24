package com.januplatforms.noctera.data

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.time.Instant
import java.util.concurrent.TimeUnit

data class Session(
    val accessToken: String,
    val refreshToken: String,
    /** Detik epoch kapan accessToken kedaluwarsa. */
    val expiresAt: Long,
    val userId: String,
    val username: String,
    val avatarVersion: Long,
)

/** [unauthorized] = token ditolak; [network] = gagal tersambung (bukan penolakan server). */
class AuthException(message: String, val unauthorized: Boolean = false, val network: Boolean = false) : Exception(message)

/**
 * Akun pengguna lewat Supabase (REST langsung, tanpa SDK): daftar, masuk, foto profil (Storage), dan library (tabel `libraries`).
 * Username dipetakan ke email `<username>@lyytzy.app`; username asli disimpan di user_metadata.
 */
object Auth {
    private lateinit var prefs: SharedPreferences
    private val http = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS).readTimeout(30, TimeUnit.SECONDS).writeTimeout(30, TimeUnit.SECONDS).build()
    private val JSON = "application/json; charset=utf-8".toMediaType()
    private val mainScope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private val refreshMutex = Mutex()

    private val _session = MutableStateFlow<Session?>(null)
    val session: StateFlow<Session?> = _session.asStateFlow()

    /** true setelah daftar, selama layar "foto profil (opsional)" belum diselesaikan. */
    private val _avatarStep = MutableStateFlow(false)
    val avatarStep: StateFlow<Boolean> = _avatarStep.asStateFlow()

    /** Pesan untuk layar masuk (mis. sesi berakhir). */
    private val _notice = MutableStateFlow<String?>(null)
    val notice: StateFlow<String?> = _notice.asStateFlow()

    fun init(context: Context) {
        if (::prefs.isInitialized) return
        prefs = context.applicationContext.getSharedPreferences("lyytzy.auth", Context.MODE_PRIVATE)
        val at = prefs.getString("access", null)
        val rt = prefs.getString("refresh", null)
        val id = prefs.getString("userId", null)
        if (at != null && rt != null && id != null) {
            _session.value = Session(
                at, rt, prefs.getLong("expiresAt", 0), id,
                prefs.getString("username", "").orEmpty(), prefs.getLong("avatarVersion", 0),
            )
            _avatarStep.value = prefs.getBoolean("avatarStep", false)
        }
        Library.bind(_session.value?.userId)
    }

    /** URL foto profil (butuh header Authorization: Bearer accessToken). */
    fun avatarUrl(s: Session) = "${base()}/storage/v1/object/authenticated/avatars/${s.userId}.jpg?v=${s.avatarVersion}"

    private fun base() = Config.SUPABASE_URL.trimEnd('/')
    private fun email(username: String) = "${username.trim().lowercase()}@${Config.EMAIL_DOMAIN}"
    private fun now() = System.currentTimeMillis() / 1000

    // ---------- HTTP ----------
    private fun friendly(code: Int, text: String): String {
        val j = runCatching { JSONObject(text) }.getOrNull()
        val raw = listOf("msg", "message", "error_description", "error").firstNotNullOfOrNull { j?.optString(it)?.takeIf { s -> s.isNotBlank() } }.orEmpty()
        val l = (raw + " " + j?.optString("error_code").orEmpty()).lowercase()
        return when {
            "already registered" in l || "user_already_exists" in l || "already been registered" in l -> "Username sudah dipakai, pilih yang lain."
            "invalid login credentials" in l || "invalid_credentials" in l -> "Username atau password salah."
            "email not confirmed" in l || "email_not_confirmed" in l -> "Pendaftaran belum aktif: matikan “Confirm email” di Supabase (Authentication → Sign In / Providers → Email)."
            "signups not allowed" in l || "signup_disabled" in l -> "Pendaftaran dinonaktifkan di Supabase (Authentication → Sign In / Providers)."
            "different from the old" in l || "same_password" in l -> "Password baru harus berbeda dari yang lama."
            "rate limit" in l || code == 429 -> "Terlalu banyak percobaan. Coba lagi beberapa menit lagi."
            "weak_password" in l || "password should be" in l -> "Password terlalu lemah, gunakan minimal 6 karakter."
            "invalid api key" in l || "apikey" in l -> "Kunci Supabase salah. Periksa Config.SUPABASE_ANON_KEY."
            raw.isNotBlank() -> raw
            else -> "Server bermasalah (kode $code)."
        }
    }

    private suspend fun raw(
        path: String, method: String, body: RequestBody? = null, bearer: String? = null, headers: Map<String, String> = emptyMap(),
    ): String = withContext(Dispatchers.IO) {
        if (Config.SUPABASE_URL.contains("GANTI-DENGAN") || Config.SUPABASE_ANON_KEY.contains("GANTI-DENGAN"))
            throw AuthException("Supabase belum diatur. Isi SUPABASE_URL dan SUPABASE_ANON_KEY di data/Config.kt lalu build ulang.")
        try {
            val rb = Request.Builder().url(base() + path).header("apikey", Config.SUPABASE_ANON_KEY)
            // Kunci publishable (sb_publishable_...) bukan JWT: hanya dikirim lewat header apikey. Authorization hanya untuk token pengguna.
            if (bearer != null) rb.header("Authorization", "Bearer $bearer")
            headers.forEach { (k, v) -> rb.header(k, v) }
            rb.method(method, body)
            http.newCall(rb.build()).execute().use { res ->
                val text = res.body?.string().orEmpty()
                if (!res.isSuccessful) {
                    val expired = bearer != null && (res.code == 401 || text.contains("JWT expired", true) || text.contains("exp claim", true))
                    throw AuthException(friendly(res.code, text), unauthorized = expired)
                }
                text
            }
        } catch (e: IOException) {
            throw AuthException("Tidak bisa terhubung ke server. Periksa koneksi internetmu.", network = true)
        } catch (e: IllegalArgumentException) {
            throw AuthException("Alamat Supabase tidak valid. Periksa Config.SUPABASE_URL.")
        }
    }

    private fun json(vararg kv: Pair<String, Any?>): RequestBody =
        JSONObject().also { o -> kv.forEach { (k, v) -> o.put(k, v) } }.toString().toRequestBody(JSON)

    private fun parseSession(text: String, fallbackName: String? = null): Session {
        val o = JSONObject(text)
        val at = o.optString("access_token")
        if (at.isEmpty()) throw AuthException("Pendaftaran belum aktif: matikan “Confirm email” di Supabase (Authentication → Sign In / Providers → Email).")
        val u = o.getJSONObject("user")
        val meta = u.optJSONObject("user_metadata")
        val exp = if (o.has("expires_at")) o.optLong("expires_at") else now() + o.optLong("expires_in", 3600)
        return Session(
            at, o.getString("refresh_token"), exp, u.getString("id"),
            meta?.optString("username").orEmpty().ifBlank { fallbackName ?: u.optString("email").substringBefore('@') },
            meta?.optLong("avatar_version") ?: 0,
        )
    }

    private fun store(s: Session) {
        prefs.edit().putString("access", s.accessToken).putString("refresh", s.refreshToken).putLong("expiresAt", s.expiresAt)
            .putString("userId", s.userId).putString("username", s.username).putLong("avatarVersion", s.avatarVersion).apply()
    }

    // ---------- Token ----------
    private suspend fun refreshSession(old: Session): Session = refreshMutex.withLock {
        val cur = _session.value ?: throw AuthException("Belum masuk.", unauthorized = true)
        if (cur.accessToken != old.accessToken) return cur   // sudah disegarkan oleh permintaan lain
        try {
            val text = raw("/auth/v1/token?grant_type=refresh_token", "POST", json("refresh_token" to cur.refreshToken))
            val n = parseSession(text, cur.username)
            store(n); _session.value = n
            n
        } catch (e: AuthException) {
            if (!e.network && e.message?.startsWith("Supabase belum") != true) expire()
            throw AuthException(e.message ?: "Sesi berakhir.", unauthorized = !e.network, network = e.network)
        }
    }

    /** Jalankan permintaan bertoken: segarkan token bila hampir habis, dan sekali lagi bila ditolak. */
    private suspend fun <T> guard(block: suspend (Session) -> T): T {
        var s = _session.value ?: throw AuthException("Belum masuk.", unauthorized = true)
        if (s.expiresAt - now() < 60) s = refreshSession(s)
        return try {
            block(s)
        } catch (e: AuthException) {
            if (!e.unauthorized) throw e
            block(refreshSession(s))
        }
    }

    // ---------- Daftar / masuk ----------
    suspend fun register(username: String, password: String) {
        val text = raw("/auth/v1/signup", "POST", json("email" to email(username), "password" to password, "data" to JSONObject().put("username", username.trim())))
        adopt(parseSession(text, username.trim()), newAccount = true)
    }

    suspend fun login(username: String, password: String) {
        val text = raw("/auth/v1/token?grant_type=password", "POST", json("email" to email(username), "password" to password))
        adopt(parseSession(text, username.trim()), newAccount = false)
    }

    private fun adopt(s: Session, newAccount: Boolean) {
        // Library lokal milik akun ini; data lama (sebelum ada akun) ikut terbawa dan diunggah.
        val seeded = Library.bind(s.userId, adoptGuest = true)
        store(s)
        prefs.edit().putBoolean("avatarStep", newAccount).apply()
        _notice.value = null
        _avatarStep.value = newAccount
        _session.value = s
        Sync.onLogin(s.userId, seeded)
    }

    // ---------- Profil ----------
    private fun applyUser(text: String) {
        val cur = _session.value ?: return
        val u = JSONObject(text)
        val meta = u.optJSONObject("user_metadata")
        val n = cur.copy(
            username = meta?.optString("username").orEmpty().ifBlank { cur.username },
            avatarVersion = meta?.optLong("avatar_version") ?: 0,
        )
        store(n); _session.value = n
    }

    private suspend fun setAvatarVersion(v: Long) {
        val text = guard { s -> raw("/auth/v1/user", "PUT", json("data" to JSONObject().put("avatar_version", v)), s.accessToken) }
        applyUser(text)
    }

    suspend fun uploadAvatar(jpeg: ByteArray) {
        guard { s ->
            raw("/storage/v1/object/avatars/${s.userId}.jpg", "POST", jpeg.toRequestBody("image/jpeg".toMediaType()), s.accessToken, mapOf("x-upsert" to "true"))
        }
        setAvatarVersion(System.currentTimeMillis())
    }

    suspend fun removeAvatar() {
        try {
            guard { s -> raw("/storage/v1/object/avatars/${s.userId}.jpg", "DELETE", null, s.accessToken) }
        } catch (e: AuthException) {
            if (e.network || e.unauthorized) throw e   // selain itu (mis. file memang tidak ada) lanjut
        }
        setAvatarVersion(0)
    }

    /** Segarkan profil dari server; gagal diam-diam bila offline. */
    suspend fun refresh() {
        try {
            applyUser(guard { s -> raw("/auth/v1/user", "GET", null, s.accessToken) })
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // offline atau server tidak tersedia: abaikan, dicoba lagi nanti
        }
    }

    /** Ganti password akun yang sedang masuk. */
    suspend fun changePassword(newPassword: String) {
        guard { s -> raw("/auth/v1/user", "PUT", json("password" to newPassword), s.accessToken) }
    }

    fun finishAvatarStep() {
        prefs.edit().putBoolean("avatarStep", false).apply()
        _avatarStep.value = false
    }

    // ---------- Library di Supabase ----------
    /** @return isi library di server, atau null bila akun belum punya. */
    suspend fun getLibrary(): JSONObject? {
        val text = guard { s -> raw("/rest/v1/libraries?select=data&user_id=eq.${s.userId}", "GET", null, s.accessToken) }
        return JSONArray(text).optJSONObject(0)?.optJSONObject("data")
    }

    suspend fun putLibrary(lib: JSONObject) {
        guard { s ->
            raw(
                "/rest/v1/libraries?on_conflict=user_id", "POST",
                json("user_id" to s.userId, "data" to lib, "updated_at" to Instant.now().toString()),
                s.accessToken, mapOf("Prefer" to "resolution=merge-duplicates,return=minimal"),
            )
        }
    }

    // ---------- Keluar ----------
    private fun clearSession() {
        prefs.edit().remove("access").remove("refresh").remove("expiresAt").remove("userId").remove("username")
            .remove("avatarVersion").remove("avatarStep").apply()
        _avatarStep.value = false
        _session.value = null
        Sync.stop()
        Library.bind(null)
    }

    /** Sesi tidak berlaku lagi: keluar, tapi data lokal yang belum terkirim tetap disimpan. */
    private fun expire() {
        _notice.value = "Sesi berakhir, silakan masuk lagi."
        clearSession()
    }

    /** Kirim perubahan terakhir, lalu keluar. Data lokal dihapus dari perangkat bila sudah tersinkron. */
    fun signOut() {
        val s = _session.value ?: return
        mainScope.launch {
            Sync.flush()
            val clean = !Sync.isDirty(s.userId)
            clearSession()
            if (clean) { Library.forget(s.userId); Sync.forget(s.userId) }
            // Cabut token di server untuk perangkat ini saja (scope=local), diam-diam.
            runCatching { raw("/auth/v1/logout?scope=local", "POST", null, s.accessToken) }
        }
    }
}
