package com.januplatforms.noctera.data

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Sinkronisasi library akun ke server.
 * - Setiap perubahan lokal ditandai "belum terkirim" lalu diunggah (ditunda 1,5 dtk agar banyak perubahan jadi satu kiriman).
 * - Bila gagal (offline), ditandai tetap belum terkirim dan dicoba lagi tiap 30 dtk / saat app dibuka.
 * - Saat masuk / app dibuka: ambil dari server. Bila ada perubahan lokal belum terkirim, keduanya digabung.
 */
object Sync {
    enum class State { Idle, Syncing, Offline }

    private lateinit var meta: SharedPreferences
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val mutex = Mutex()
    private var pushJob: Job? = null
    @Volatile private var seq = 0L

    private val _state = MutableStateFlow(State.Idle)
    val state: StateFlow<State> = _state.asStateFlow()

    fun init(context: Context) {
        if (::meta.isInitialized) return
        meta = context.applicationContext.getSharedPreferences("lyytzy.sync", Context.MODE_PRIVATE)
        Library.onChange = { markDirty() }
    }

    fun isDirty(userId: String) = meta.getBoolean("dirty.$userId", false)
    private fun setDirty(userId: String, on: Boolean) = meta.edit().putBoolean("dirty.$userId", on).apply()
    fun forget(userId: String) = meta.edit().remove("dirty.$userId").apply()

    private fun markDirty() {
        val uid = Auth.session.value?.userId ?: return
        seq++
        setDirty(uid, true)
        schedulePush(1500)
    }

    private fun schedulePush(delayMs: Long) {
        pushJob?.cancel()
        pushJob = scope.launch { delay(delayMs); push() }
    }

    private suspend fun push(): Boolean = mutex.withLock {
        val s = Auth.session.value ?: return false
        if (!isDirty(s.userId)) { _state.value = State.Idle; return true }
        val mine = seq
        _state.value = State.Syncing
        try {
            Auth.putLibrary(Library.snapshot())
            // Bila ada perubahan baru selama pengiriman, tetap "belum terkirim" (markDirty sudah menjadwalkan ulang).
            if (seq == mine) setDirty(s.userId, false)
            _state.value = State.Idle
            true
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            _state.value = State.Offline
            if (Auth.session.value != null) schedulePush(30_000)
            false
        }
    }

    /** Dipanggil Auth setelah daftar/masuk. [hasLocal] = ada data lokal lama yang harus ikut naik. */
    fun onLogin(userId: String, hasLocal: Boolean) {
        if (hasLocal) setDirty(userId, true)
        scope.launch { pull() }
    }

    /** Dipanggil saat app dibuka / kembali ke depan. */
    fun refresh() {
        if (Auth.session.value == null) return
        scope.launch { Auth.refresh(); pull() }
    }

    /** Sinkronkan sekarang (tombol di Profil). */
    fun syncNow() {
        if (Auth.session.value == null) return
        scope.launch { pull() }
    }

    private suspend fun pull() {
        val s = Auth.session.value ?: return
        _state.value = State.Syncing
        val server = try {
            Auth.getLibrary()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            _state.value = State.Offline
            return
        }
        val needPush = mutex.withLock {
            if (Auth.session.value?.userId != s.userId) return
            val dirty = isDirty(s.userId)
            if (server == null) {
                !Library.isEmpty()                                   // akun baru di server: unggah data lokal
            } else if (dirty) {
                Library.mergeFrom(server); true                      // ada perubahan offline: gabung lalu unggah
            } else {
                Library.replaceFrom(server); false                   // ikuti server
            }
        }
        if (needPush) { setDirty(s.userId, true); push() } else _state.value = State.Idle
    }

    /** Coba kirim perubahan yang tertunda (maks. 8 dtk), dipakai sebelum keluar. */
    suspend fun flush() {
        pushJob?.cancel()
        withTimeoutOrNull(8_000) { push() }
    }

    fun stop() {
        pushJob?.cancel()
        _state.value = State.Idle
    }
}
