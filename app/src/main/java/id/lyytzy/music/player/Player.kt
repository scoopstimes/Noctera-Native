package com.januplatforms.noctera.player

import android.content.Context
import android.content.SharedPreferences
import android.net.Uri
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player as M3Player
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.common.MimeTypes
import androidx.media3.exoplayer.hls.HlsMediaSource
import androidx.media3.exoplayer.source.MediaSource
import androidx.media3.exoplayer.source.ProgressiveMediaSource
import com.januplatforms.noctera.data.Api
import com.januplatforms.noctera.data.Stream
import okhttp3.OkHttpClient
import com.januplatforms.noctera.data.Item
import com.januplatforms.noctera.data.Library
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import kotlin.random.Random

enum class Repeat { OFF, ALL, ONE }

data class PState(
    val queue: List<Item> = emptyList(),
    val index: Int = -1,
    val shuffle: Boolean = false,
    val repeat: Repeat = Repeat.OFF,
    val playing: Boolean = false,
    val loading: Boolean = false,
    val failed: Boolean = false,
    val message: String = "",
) {
    val current: Item? get() = queue.getOrNull(index)
}

/** Posisi dipisah dari PState agar pembaruan tiap 0,5 detik tidak merekomposisi seluruh aplikasi. */
data class Progress(val position: Float = 0f, val duration: Float = 0f)

/**
 * Pengendali pemutaran berbasis Media3 ExoPlayer.
 * ExoPlayer memutar satu lagu; antrean, shuffle, repeat, dan sesi dikelola di sini
 * (URL audio YouTube kedaluwarsa, jadi di-resolve saat lagu dimuat, bukan saat antre).
 */
object Player {
    private const val UA = "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0 Mobile Safari/537.36"

    private lateinit var prefs: SharedPreferences
    private lateinit var app: Context
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private val _state = MutableStateFlow(PState())
    val state: StateFlow<PState> = _state.asStateFlow()
    private val _progress = MutableStateFlow(Progress())
    val progress: StateFlow<Progress> = _progress.asStateFlow()
    private val _toasts = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val toasts: SharedFlow<String> = _toasts.asSharedFlow()

    private var exo0: ExoPlayer? = null
    val exoPlayer: ExoPlayer get() = exo0 ?: error("Player.init belum dipanggil")
    private val exo get() = exoPlayer

    private val mediaAttrs = AudioAttributes.Builder().setUsage(C.USAGE_MEDIA).setContentType(C.AUDIO_CONTENT_TYPE_MUSIC).build()

    private val _playDuringCalls = MutableStateFlow(true)
    /** true = abaikan audio focus: lagu tetap berbunyi saat telepon/aplikasi lain memakai audio. */
    val playDuringCallsFlow: StateFlow<Boolean> = _playDuringCalls.asStateFlow()
    private val playDuringCalls get() = _playDuringCalls.value

    fun applyPauseOnUnplug(on: Boolean) { exo0?.setHandleAudioBecomingNoisy(on) }

    fun setPlayDuringCalls(on: Boolean) {
        _playDuringCalls.value = on
        prefs.edit().putBoolean("playDuringCalls", on).apply()
        exo0?.setAudioAttributes(mediaAttrs, !on)
    }

    private val _sleepEnd = MutableStateFlow(0L)
    /** Waktu (epoch ms) pemutaran akan dijeda oleh waktu tidur; 0 = tidak aktif. */
    val sleepEnd: StateFlow<Long> = _sleepEnd.asStateFlow()
    private var sleepJob: Job? = null

    /** Atur waktu tidur: jeda otomatis setelah [minutes] menit; 0 mematikan. */
    fun setSleep(minutes: Int) {
        sleepJob?.cancel()
        if (minutes <= 0) { _sleepEnd.value = 0L; return }
        val ms = minutes * 60_000L
        _sleepEnd.value = System.currentTimeMillis() + ms
        sleepJob = scope.launch {
            delay(ms)
            exo0?.pause()
            _sleepEnd.value = 0L
            _toasts.tryEmit("Waktu tidur selesai, pemutaran dijeda")
        }
    }

    private var job: Job? = null
    private var retried = false
    private var lastCounted = ""

    fun init(context: Context) {
        if (exo0 != null) return
        app = context.applicationContext
        prefs = app.getSharedPreferences("lyytzy", Context.MODE_PRIVATE)
        _playDuringCalls.value = prefs.getBoolean("playDuringCalls", true)
        val http = DefaultHttpDataSource.Factory().setUserAgent(UA).setAllowCrossProtocolRedirects(true)
        exo0 = ExoPlayer.Builder(app)
            .setMediaSourceFactory(DefaultMediaSourceFactory(DefaultDataSource.Factory(app, http)))
            .setAudioAttributes(mediaAttrs, !playDuringCalls)
            .setHandleAudioBecomingNoisy(com.januplatforms.noctera.data.Settings.pauseOnUnplug.value)
            .setWakeMode(C.WAKE_MODE_NETWORK)
            .build().also { it.addListener(listener) }
        restore()
        if (_state.value.current != null) load(false)
        scope.launch {
            while (true) {
                delay(500)
                val e = exo0 ?: continue
                val t = _state.value.current ?: continue
                if (e.playbackState == M3Player.STATE_IDLE) continue
                val d = if (e.duration != C.TIME_UNSET) e.duration / 1000f else t.duration.toFloat()
                _progress.value = Progress(e.currentPosition / 1000f, d)
            }
        }
    }

    private val listener = object : M3Player.Listener {
        override fun onIsPlayingChanged(isPlaying: Boolean) {
            _state.update { it.copy(playing = isPlaying, failed = if (isPlaying) false else it.failed) }
            if (isPlaying) _state.value.current?.let { t -> if (lastCounted != t.key) { lastCounted = t.key; Library.played(t) } }
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            when (playbackState) {
                M3Player.STATE_BUFFERING -> _state.update { it.copy(loading = true) }
                M3Player.STATE_READY -> _state.update { it.copy(loading = false) }
                M3Player.STATE_ENDED -> { _state.update { it.copy(playing = false) }; onEnded() }
                else -> {}
            }
        }

        override fun onPlayerError(error: PlaybackException) {
            // URL audio bisa kedaluwarsa atau server menolak: coba sekali lagi dengan URL baru.
            if (!retried) { retried = true; load(true, fresh = true); return }
            fail("Audio gagal diputar (${error.errorCodeName}). Coba lagu lain atau periksa koneksi.")
        }
    }

    private val _lastError = MutableStateFlow("")
    /** Galat pemutaran terakhir secara lengkap (dilihat di Diagnostik). */
    val lastError: StateFlow<String> = _lastError.asStateFlow()

    private fun fail(msg: String) {
        _lastError.value = msg
        val short = msg.lineSequence().firstOrNull { it.isNotBlank() }.orEmpty().take(140)
        _state.update { it.copy(failed = true, loading = false, playing = false, message = short) }
        _toasts.tryEmit("$short — detail ada di Diagnostik")
    }

    // ---------- Pemutaran ----------
    private fun load(autoplay: Boolean, fresh: Boolean = false) {
        val t = _state.value.current ?: return
        job?.cancel()
        if (!fresh) retried = false
        exo.pause()
        _progress.value = Progress(0f, t.duration.toFloat())
        _state.update { it.copy(failed = false, playing = false, loading = true, message = "") }
        persist()
        job = scope.launch {
            try {
                val s = Api.stream(t.vid.ifEmpty { t.id }, fresh)
                val track = merge(t, s.info)
                replace(t.key, track)
                val art = track.art.takeIf { it.isNotEmpty() && "ytimg.com" !in it }
                    ?: if (track.vid.isNotEmpty()) "https://i.ytimg.com/vi/${track.vid}/hqdefault.jpg" else track.art
                val md = MediaMetadata.Builder()
                    .setTitle(track.title).setArtist(track.artist)
                    .setAlbumTitle(track.album.ifEmpty { null })
                    .apply { if (art.isNotEmpty()) setArtworkUri(Uri.parse(art)) }
                    .build()
                exo.setMediaSource(buildSource(s, MediaItem.Builder().setUri(s.url).setMediaId(track.key).setMediaMetadata(md)))
                exo.prepare()
                exo.playWhenReady = autoplay
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                fail(e.message ?: "Gagal memuat lagu.")
            }
        }
    }

    private val okHttp by lazy { OkHttpClient() }

    private fun buildSource(s: Stream, item: MediaItem.Builder): MediaSource {
        val hls = s.mimeType?.contains("mpegurl", ignoreCase = true) == true || s.url.contains(".m3u8")
        val ua = s.headers.keys.any { it.equals("User-Agent", true) }
        fun http() = DefaultHttpDataSource.Factory().apply { if (!ua) setUserAgent(UA) }
            .setAllowCrossProtocolRedirects(true).setDefaultRequestProperties(s.headers)
        return when {
            hls -> HlsMediaSource.Factory(http()).createMediaSource(item.setMimeType(MimeTypes.APPLICATION_M3U8).build())
            s.contentLength != null && s.contentLength > 0 && s.url.startsWith("https://") ->
                ProgressiveMediaSource.Factory(ChunkedHttpDataSource.Factory(okHttp, s.url, s.headers, s.contentLength, s.chunkBytes))
                    .createMediaSource(item.build())
            else -> ProgressiveMediaSource.Factory(http()).createMediaSource(item.build())
        }
    }

    /** Isi data yang kosong dengan hasil /streams tanpa menimpa data pencarian. */
    private fun merge(base: Item, extra: Item): Item {
        fun s(a: String, b: String) = a.ifEmpty { b }
        return base.copy(
            videoId = s(base.videoId, extra.videoId), title = s(base.title, extra.title), artist = s(base.artist, extra.artist),
            artistId = s(base.artistId, extra.artistId), album = s(base.album, extra.album), albumId = s(base.albumId, extra.albumId),
            art = s(base.art, extra.art), link = s(base.link, extra.link), date = s(base.date, extra.date),
            description = s(base.description, extra.description), genre = s(base.genre, extra.genre),
            duration = if (base.duration > 0) base.duration else extra.duration,
            views = if (base.views > 0) base.views else extra.views,
            verified = base.verified || extra.verified,
            tags = base.tags.ifEmpty { extra.tags },
        )
    }

    private fun replace(key: String, item: Item) {
        _state.update { s ->
            val i = s.queue.indexOfFirst { it.key == key }
            if (i < 0) s else s.copy(queue = s.queue.toMutableList().also { it[i] = item })
        }
        persist()
    }

    fun playList(list: List<Item>, index: Int) {
        if (list.getOrNull(index) == null) return
        _state.update { it.copy(queue = list, index = index) }
        load(true)
    }

    fun toggle() {
        val s = _state.value
        if (s.current == null) return
        if (s.loading && exo.mediaItemCount == 0 && !s.failed) return
        if (s.failed || exo.mediaItemCount == 0 || exo.playbackState == M3Player.STATE_IDLE) { load(true); return }
        if (exo.playWhenReady && exo.playbackState != M3Player.STATE_ENDED) exo.pause() else exo.play()
    }

    fun pause() { exo0?.pause() }
    fun play() { if (exo0?.playWhenReady != true) toggle() }

    fun seekTo(seconds: Float) {
        exo0?.seekTo((seconds.coerceAtLeast(0f) * 1000).toLong())
        _progress.update { it.copy(position = seconds) }
    }

    fun next() = step(1)
    fun prev() = step(-1)

    private fun step(dir: Int, auto: Boolean = false) {
        val s = _state.value
        if (s.queue.isEmpty()) return
        if (dir < 0 && _progress.value.position > 3f) { seekTo(0f); return }
        var n = s.index + dir
        if (s.shuffle && s.queue.size > 1) {
            do { n = Random.nextInt(s.queue.size) } while (n == s.index)
        } else if (n >= s.queue.size) {
            if (auto && s.repeat == Repeat.OFF) return
            n = 0
        } else if (n < 0) n = s.queue.size - 1
        _state.update { it.copy(index = n) }
        load(true)
    }

    private fun onEnded() {
        val s = _state.value
        when {
            s.repeat == Repeat.ONE -> { seekTo(0f); exo.play() }
            s.shuffle && s.repeat == Repeat.OFF && s.queue.size < 2 -> {}
            else -> step(1, auto = true)
        }
    }

    // ---------- Antrean ----------
    fun enqueue(song: Item, next: Boolean) {
        val s = _state.value
        if (s.queue.isEmpty()) {
            _state.update { it.copy(queue = listOf(song), index = 0) }
            load(false)
        } else {
            val at = if (next) s.index + 1 else s.queue.size
            _state.update { it.copy(queue = it.queue.toMutableList().also { q -> q.add(at, song) }) }
            persist()
        }
        _toasts.tryEmit(if (next) "Diputar berikutnya" else "Ditambahkan ke antrean")
    }

    fun jump(n: Int) {
        if (n !in _state.value.queue.indices) return
        _state.update { it.copy(index = n) }
        load(true)
    }

    fun remove(n: Int) {
        val s = _state.value
        if (n !in s.queue.indices) return
        val q = s.queue.toMutableList().also { it.removeAt(n) }
        when {
            n < s.index -> _state.update { it.copy(queue = q, index = it.index - 1) }
            n == s.index -> {
                if (q.isEmpty()) {
                    job?.cancel(); exo.stop(); exo.clearMediaItems()
                    _state.update { it.copy(queue = q, index = -1, playing = false, loading = false) }
                } else {
                    val wasPlaying = exo.playWhenReady
                    _state.update { it.copy(queue = q, index = minOf(it.index, q.size - 1)) }
                    load(wasPlaying)
                }
            }
            else -> _state.update { it.copy(queue = q) }
        }
        persist()
    }

    fun cycleRepeat() {
        _state.update { it.copy(repeat = when (it.repeat) { Repeat.OFF -> Repeat.ALL; Repeat.ALL -> Repeat.ONE; Repeat.ONE -> Repeat.OFF }) }
        persist()
    }

    fun toggleShuffle() { _state.update { it.copy(shuffle = !it.shuffle) }; persist() }

    // ---------- Sesi ----------
    private fun persist() {
        if (!::prefs.isInitialized) return
        val s = _state.value
        val o = JSONObject().put("queue", JSONArray().also { a -> s.queue.forEach { a.put(it.toJson()) } })
            .put("index", s.index).put("shuffle", s.shuffle).put("repeat", s.repeat.name.lowercase())
        prefs.edit().putString("lyytzy.player.v1", o.toString()).apply()
    }

    private fun restore() {
        runCatching {
            val o = JSONObject(prefs.getString("lyytzy.player.v1", null) ?: return)
            val a = o.optJSONArray("queue") ?: JSONArray()
            val q = (0 until a.length()).mapNotNull { a.optJSONObject(it)?.let(Item::fromJson) }
            val idx = o.optInt("index", -1).takeIf { it in q.indices } ?: if (q.isEmpty()) -1 else 0
            _state.value = PState(
                queue = q, index = idx, shuffle = o.optBoolean("shuffle"),
                repeat = runCatching { Repeat.valueOf(o.optString("repeat", "off").uppercase()) }.getOrDefault(Repeat.OFF),
            )
        }
    }
}
