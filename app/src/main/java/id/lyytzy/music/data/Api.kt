package com.januplatforms.noctera.data

import kotlinx.coroutines.CancellationException

data class Detail(val info: Item, val tracks: List<Item>)

/** Aliran audio siap putar: URL + header + info untuk membangun MediaSource ExoPlayer. */
data class Stream(
    val url: String,
    val info: Item,
    val headers: Map<String, String> = emptyMap(),
    val contentLength: Long? = null,
    val bitrate: Int? = null,
    val mimeType: String? = null,
    /** Ukuran satu permintaan range (byte) untuk aliran langsung berukuran diketahui. */
    val chunkBytes: Int = 1_048_576,
    val client: String = "",
)

/**
 * Fasad katalog + stream. Sumber utama: InnerTube (`YtMusic`, lewat library innertubex).
 * Bila gagal, otomatis jatuh ke server Piped (`PipedApi`).
 */
object Api {
    private inline fun <T> primaryOrFallback(primary: () -> T, fallback: () -> T): T =
        try {
            primary()
        } catch (e: CancellationException) {
            throw e
        } catch (first: Exception) {
            try {
                fallback()
            } catch (e: CancellationException) {
                throw e
            } catch (second: Exception) {
                throw RuntimeException("${first.message ?: first::class.simpleName}\n\nCadangan Piped: ${second.message?.lineSequence()?.firstOrNull { it.isNotBlank() }.orEmpty()}", second)
            }
        }

    suspend fun search(query: String, type: String = "song", limit: Int = 20): List<Item> =
        primaryOrFallback(
            { YtMusic.search(query, type, limit).also { if (it.isEmpty()) error("Hasil kosong") } },
            { PipedApi.search(query, type, limit) },
        )

    suspend fun detail(type: String, id: String): Detail =
        primaryOrFallback({ YtMusic.detail(type, id) }, { PipedApi.detail(type, id) })

    /** [fresh] = ambil ulang (URL lama kedaluwarsa/ditolak); klien yang gagal dihindari. */
    suspend fun stream(videoId: String, fresh: Boolean = false): Stream =
        primaryOrFallback(
            { YtMusic.stream(videoId, fresh) },
            {
                try {
                    InnerTuneApi.stream(videoId)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    try {
                        PipedApi.stream(videoId, fresh)
                    } catch (p: CancellationException) {
                        throw p
                    } catch (p: Exception) {
                        throw RuntimeException("${e.message}\n\nPiped: ${p.message?.lineSequence()?.firstOrNull { it.isNotBlank() }.orEmpty()}", p)
                    }
                }
            },
        )

    suspend fun inspect(endpoint: String, value: String, entity: String): Pair<String, String> =
        PipedApi.inspect(endpoint, value, entity)
}
