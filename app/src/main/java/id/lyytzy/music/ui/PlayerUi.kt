package id.lyytzy.music.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.drawable.toBitmap
import coil.imageLoader
import coil.request.ImageRequest
import coil.request.SuccessResult
import id.lyytzy.music.data.Item
import id.lyytzy.music.data.Library
import id.lyytzy.music.data.LyricsResult
import id.lyytzy.music.data.Lyrics
import id.lyytzy.music.player.Player
import id.lyytzy.music.player.Repeat
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private val White = Color.White
private val Ink = Color(0xFF0A0A0A)

// ---------- Mini player ----------
@Composable
fun MiniPlayer(onExpand: () -> Unit) {
    val s by Player.state.collectAsState()
    val p by Player.progress.collectAsState()
    val t = s.current ?: return
    Column(
        Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp)
            .clip(RoundedCornerShape(20.dp)).background(Surface3).clickable(onClick = onExpand),
    ) {
        Row(Modifier.padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Art(t, 160, Modifier.size(46.dp), RoundedCornerShape(10.dp))
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(t.title, maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.Medium)
                Text(
                    if (s.failed) s.message.ifEmpty { "Gagal diputar" } else if (s.loading) "Memuat…" else t.artist,
                    maxLines = 1, overflow = TextOverflow.Ellipsis, color = Text2, style = MaterialTheme.typography.bodySmall,
                )
            }
            IconButton(onClick = { Player.toggle() }) {
                Icon(if (s.playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, if (s.playing) "Jeda" else "Putar", Modifier.size(30.dp))
            }
            IconButton(onClick = { Player.next() }) { Icon(Icons.Rounded.SkipNext, "Berikutnya") }
        }
        LinearProgressIndicator(
            progress = { if (p.duration > 0) (p.position / p.duration).coerceIn(0f, 1f) else 0f },
            modifier = Modifier.fillMaxWidth().height(2.dp), color = White, trackColor = Color.Transparent,
        )
    }
}

// ---------- Warna dominan cover ----------
@Composable
private fun rememberArtTint(t: Item): Color {
    val ctx = LocalContext.current
    var tint by remember { mutableStateOf(Color(0xFFCDD5FF)) }
    LaunchedEffect(t.key, t.art) {
        val url = artCandidates(t.art, 300, t.vid).firstOrNull() ?: return@LaunchedEffect
        val c = withContext(Dispatchers.IO) {
            runCatching {
                val res = ctx.imageLoader.execute(ImageRequest.Builder(ctx).data(url).allowHardware(false).size(28).build())
                val bmp = ((res as? SuccessResult)?.drawable ?: return@runCatching null).toBitmap(28, 28)
                val px = IntArray(28 * 28).also { bmp.getPixels(it, 0, 28, 0, 0, 28, 28) }
                var r = 0.0; var g = 0.0; var b = 0.0; var total = 0.0
                for (c in px) {
                    val pr = (c shr 16) and 0xFF; val pg = (c shr 8) and 0xFF; val pb = c and 0xFF
                    val sat = (maxOf(pr, pg, pb) - minOf(pr, pg, pb)) / 255.0
                    val w = .25 + sat * 2
                    r += pr * w; g += pg * w; b += pb * w; total += w
                }
                if (total == 0.0) null else {
                    fun lift(v: Double) = (minOf(235.0, maxOf(105.0, v / total)) * .82 + 48).toInt().coerceIn(0, 255)
                    Color(lift(r), lift(g), lift(b))
                }
            }.getOrNull()
        }
        if (c != null) tint = c
    }
    return animateColorAsState(tint, label = "tint").value
}

// ---------- Now Playing ----------
@Composable
fun NowPlaying(onClose: () -> Unit, onQueue: () -> Unit, onLyrics: () -> Unit) {
    val a = LocalActions.current
    val s by Player.state.collectAsState()
    val p by Player.progress.collectAsState()
    val lib by Library.data.collectAsState()
    val t = s.current ?: run { onClose(); return }
    val tint = rememberArtTint(t)
    val fav = lib.song.any { it.key == t.key }
    var drag by remember { mutableStateOf<Float?>(null) }
    val dur = if (p.duration > 0) p.duration else t.duration.toFloat()
    val frac = if (dur > 0) (p.position / dur).coerceIn(0f, 1f) else 0f

    Column(
        Modifier.fillMaxSize()
            .background(Bg)
            .background(Brush.verticalGradient(listOf(tint.copy(alpha = .55f), Color(0xFF0B0B0B), Bg)))
            .statusBarsPadding().navigationBarsPadding().padding(horizontal = 24.dp),
    ) {
        Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onClose) { Icon(Icons.Rounded.KeyboardArrowDown, "Perkecil", Modifier.size(30.dp)) }
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                Text("SEDANG DIPUTAR", style = MaterialTheme.typography.labelSmall, color = Text2, letterSpacing = 1.5.sp)
                Text("LYYT’ZY Music", style = MaterialTheme.typography.bodySmall)
            }
            IconButton(onClick = { a.share(t) }) { Icon(Icons.Rounded.Share, "Bagikan lagu") }
        }
        Spacer(Modifier.height(16.dp))
        Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
            Art(t, 900, Modifier.fillMaxWidth().aspectRatio(1f), RoundedCornerShape(24.dp))
        }
        Spacer(Modifier.height(20.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(t.title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text(
                    t.artist, color = Text2, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    modifier = if (t.artistId.isNotEmpty()) Modifier.clickable { onClose(); a.navigate(Routes.detail("artist", t.artistId)) } else Modifier,
                )
            }
            IconButton(onClick = { a.toast(if (Library.toggle(t)) "Ditambahkan ke Favorites" else "Dihapus dari Favorites") }) {
                Icon(if (fav) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder, "Favorit", tint = if (fav) White else Text2)
            }
        }
        if (s.failed || s.loading) {
            Text(
                if (s.failed) s.message.ifEmpty { "Audio gagal dimuat." } else "Memuat audio…",
                color = Text2, style = MaterialTheme.typography.bodySmall,
            )
        }
        Slider(
            value = drag ?: frac, onValueChange = { drag = it },
            onValueChangeFinished = { drag?.let { Player.seekTo(it * dur) }; drag = null },
            enabled = dur > 0,
            colors = SliderDefaults.colors(thumbColor = White, activeTrackColor = White, inactiveTrackColor = Color(0x33FFFFFF)),
        )
        Row(Modifier.fillMaxWidth()) {
            Text(fmtTime(drag?.let { it * dur } ?: p.position), style = MaterialTheme.typography.bodySmall, color = Text2)
            Spacer(Modifier.weight(1f))
            Text(fmtTime(dur), style = MaterialTheme.typography.bodySmall, color = Text2)
        }
        Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { Player.toggleShuffle() }) { Icon(Icons.Rounded.Shuffle, "Acak", tint = if (s.shuffle) White else Muted) }
            IconButton(onClick = { Player.prev() }, Modifier.size(52.dp)) { Icon(Icons.Rounded.SkipPrevious, "Sebelumnya", Modifier.size(36.dp)) }
            FilledIconButton(
                onClick = { Player.toggle() }, Modifier.size(68.dp),
                colors = IconButtonDefaults.filledIconButtonColors(containerColor = White, contentColor = Ink),
            ) {
                if (s.loading && !s.playing) CircularProgressIndicator(Modifier.size(28.dp), color = Ink, strokeWidth = 3.dp)
                else Icon(if (s.playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, if (s.playing) "Jeda" else "Putar", Modifier.size(38.dp))
            }
            IconButton(onClick = { Player.next() }, Modifier.size(52.dp)) { Icon(Icons.Rounded.SkipNext, "Berikutnya", Modifier.size(36.dp)) }
            IconButton(onClick = { Player.cycleRepeat() }) {
                Icon(
                    if (s.repeat == Repeat.ONE) Icons.Rounded.RepeatOne else Icons.Rounded.Repeat,
                    "Ulangi: ${when (s.repeat) { Repeat.OFF -> "mati"; Repeat.ALL -> "semua"; Repeat.ONE -> "satu lagu" }}",
                    tint = if (s.repeat != Repeat.OFF) White else Muted,
                )
            }
        }
        Row(Modifier.fillMaxWidth().padding(bottom = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            OutlinedButton(onClick = onLyrics) { Icon(Icons.Rounded.Subject, null, Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)); Text("Lirik") }
            OutlinedButton(onClick = onQueue) { Icon(Icons.AutoMirrored.Rounded.QueueMusic, null, Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)); Text("Antrean") }
            Spacer(Modifier.weight(1f))
            IconButton(onClick = { a.menu(t, null) }) { Icon(Icons.Rounded.MoreVert, "Opsi lagu") }
            IconButton(onClick = { if (t.id.isNotEmpty()) { onClose(); a.navigate(Routes.detail("song", t.id)) } }) { Icon(Icons.Rounded.Info, "Detail lagu") }
        }
    }
}

// ---------- Antrean ----------
@Composable
fun QueueSheet(onDismiss: () -> Unit) {
    val s by Player.state.collectAsState()
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = Color(0xFF161616)) {
        Text("Antrean", Modifier.padding(horizontal = 20.dp, vertical = 8.dp), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
        if (s.queue.isEmpty()) StateBox("Antrean kosong", "Putar lagu untuk mengisi antrean.")
        else LazyColumn(Modifier.heightIn(max = 560.dp), contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)) {
            itemsIndexed(s.queue) { n, t ->
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp))
                        .background(if (n == s.index) Color(0x1FFFFFFF) else Color.Transparent)
                        .clickable { Player.jump(n) }.padding(start = 8.dp, top = 6.dp, bottom = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Art(t, 160, Modifier.size(48.dp), RoundedCornerShape(10.dp))
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(t.title, maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.Medium)
                        Text(t.artist, maxLines = 1, overflow = TextOverflow.Ellipsis, color = Text2, style = MaterialTheme.typography.bodySmall)
                    }
                    IconButton(onClick = { Player.remove(n) }) { Icon(Icons.Rounded.Close, "Hapus ${t.title} dari antrean", tint = Text2) }
                }
            }
        }
        Spacer(Modifier.height(24.dp))
    }
}

// ---------- Lirik ----------
@Composable
fun LyricsSheet(onDismiss: () -> Unit) {
    val s by Player.state.collectAsState()
    val p by Player.progress.collectAsState()
    val t = s.current
    var result by remember { mutableStateOf<Result<LyricsResult>?>(null) }
    LaunchedEffect(t?.key) {
        result = null
        if (t == null) return@LaunchedEffect
        result = try { Result.success(Lyrics.load(t, p.duration.toInt())) }
        catch (e: CancellationException) { throw e }
        catch (e: Exception) { Result.failure(e) }
    }
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = Color(0xFF161616), sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(Modifier.padding(horizontal = 20.dp)) {
            Text("Lirik", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
            if (t != null) Text("${t.title} — ${t.artist}", color = Text2, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        val r = result
        when {
            r == null -> Column(Modifier.fillMaxWidth().padding(32.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                CircularProgressIndicator(color = White, strokeWidth = 2.dp, modifier = Modifier.size(24.dp))
                Text("Mencari lirik…", Modifier.padding(top = 12.dp), color = Text2)
            }
            r.isFailure -> StateBox("Lirik gagal dimuat", "Periksa koneksi lalu coba buka lirik kembali.")
            r.getOrThrow().lines.isEmpty() -> StateBox("Lirik belum tersedia", "LRCLIB tidak menemukan lirik yang cocok untuk lagu ini.")
            else -> {
                val lyr = r.getOrThrow()
                val active = if (lyr.synced) lyr.lines.indexOfLast { (it.time ?: 0f) <= p.position + .12f }.coerceAtLeast(0) else -1
                val list = rememberLazyListState()
                LaunchedEffect(active) { if (active >= 0) list.animateScrollToItem((active - 2).coerceAtLeast(0)) }
                LazyColumn(Modifier.heightIn(max = 560.dp), state = list, contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp)) {
                    itemsIndexed(lyr.lines) { n, line ->
                        Text(
                            line.text,
                            Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp))
                                .then(if (lyr.synced) Modifier.clickable { line.time?.let { Player.seekTo(it) } } else Modifier)
                                .padding(vertical = 8.dp),
                            fontSize = if (lyr.synced) 22.sp else 17.sp, fontWeight = FontWeight.SemiBold,
                            color = if (!lyr.synced || n == active) White else Muted,
                            textAlign = TextAlign.Start,
                        )
                    }
                    item { Text("Lirik oleh LRCLIB", Modifier.padding(top = 16.dp), color = Muted, style = MaterialTheme.typography.bodySmall) }
                }
            }
        }
        Spacer(Modifier.height(24.dp))
    }
}
