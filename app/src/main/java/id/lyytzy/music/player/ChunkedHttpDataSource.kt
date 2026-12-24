package com.januplatforms.noctera.player

import android.net.Uri
import androidx.media3.common.C
import androidx.media3.common.PlaybackException
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.BaseDataSource
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DataSourceException
import androidx.media3.datasource.DataSpec
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import java.io.IOException
import java.io.InputStream

/**
 * Membaca URL googlevideo dalam permintaan range terbatas (default <= 1 MiB). YouTube menolak
 * atau men-throttle permintaan range tanpa batas pada beberapa klien. Ukuran file harus diketahui.
 */
@UnstableApi
class ChunkedHttpDataSource(
    private val client: OkHttpClient,
    private val url: String,
    private val headers: Map<String, String>,
    private val size: Long,
    private val chunkBytes: Int,
) : BaseDataSource(true) {
    private var uri: Uri? = null
    private var pos = 0L
    private var end = 0L
    private var chunkEnd = 0L
    private var response: Response? = null
    private var stream: InputStream? = null
    private var opened = false

    override fun open(dataSpec: DataSpec): Long {
        uri = dataSpec.uri
        transferInitializing(dataSpec)
        pos = dataSpec.position
        if (pos >= size) throw DataSourceException(PlaybackException.ERROR_CODE_IO_READ_POSITION_OUT_OF_RANGE)
        end = if (dataSpec.length == C.LENGTH_UNSET.toLong()) size else minOf(size, pos + dataSpec.length)
        chunkEnd = pos
        opened = true
        transferStarted(dataSpec)
        return end - pos
    }

    private fun openChunk() {
        closeStream()
        chunkEnd = minOf(end, pos + chunkBytes)
        val req = Request.Builder().url(url).apply {
            headers.forEach { (k, v) -> if (!k.equals("Range", true)) header(k, v) }
            header("Range", "bytes=$pos-${chunkEnd - 1}")
        }.build()
        val res = client.newCall(req).execute()
        if (!res.isSuccessful) {
            val code = res.code
            res.close()
            throw IOException("HTTP $code saat membuka aliran audio")
        }
        response = res
        stream = res.body?.byteStream() ?: throw IOException("Respons kosong")
    }

    override fun read(buffer: ByteArray, offset: Int, length: Int): Int {
        if (length == 0) return 0
        if (pos >= end) return C.RESULT_END_OF_INPUT
        if (stream == null || pos >= chunkEnd) openChunk()
        val n = stream!!.read(buffer, offset, minOf(length.toLong(), chunkEnd - pos).toInt())
        if (n == -1) {
            closeStream()
            throw IOException("Aliran audio terputus sebelum akhir potongan")
        }
        pos += n
        bytesTransferred(n)
        return n
    }

    override fun getUri(): Uri? = uri

    private fun closeStream() {
        runCatching { stream?.close() }
        runCatching { response?.close() }
        stream = null; response = null
    }

    override fun close() {
        closeStream()
        uri = null
        if (opened) { opened = false; transferEnded() }
    }

    class Factory(
        private val client: OkHttpClient, private val url: String, private val headers: Map<String, String>,
        private val size: Long, private val chunkBytes: Int,
    ) : DataSource.Factory {
        override fun createDataSource(): DataSource = ChunkedHttpDataSource(client, url, headers, size, chunkBytes)
    }
}
