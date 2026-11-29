package id.lyytzy.music.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.border
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.TextStyle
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
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

private val White = Color.White

// ---------- Mini player ----------
@Composable
fun MiniPlayer(onExpand: () -> Unit) {
    val s by Player.state.collectAsState()
    val p by Player.progress.collectAsState()
    var last by remember { mutableStateOf<Item?>(null) }
    s.current?.let { last = it }
    val density = androidx.compose.ui.platform.LocalDensity.current
    AnimatedVisibility(
        s.current != null,
        enter = slideInVertically(spring(dampingRatio = .65f, stiffness = Spring.StiffnessMediumLow)) { with(density) { 28.dp.roundToPx() } } + fadeIn() + scaleIn(initialScale = .96f),
        exit = slideOutVertically { with(density) { 28.dp.roundToPx() } } + fadeOut(),
    ) {
        val t = last ?: return@AnimatedVisibility
        val shape = RoundedCornerShape(50)
        Box(Modifier.fillMaxWidth().padding(bottom = 8.dp).liquid(shape, Color(0x26FFFFFF)).pressable(.98f, .98f, onClick = onExpand)) {
            Row(Modifier.padding(start = 8.dp, end = 10.dp, top = 8.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Art(t, 160, Modifier.size(50.dp).spinning(s.playing), CircleShape)
                Spacer(Modifier.width(13.dp))
                Column(Modifier.weight(1f)) {
                    Text(t.title, maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.SemiBold)
                    Text(
                        if (s.failed) s.message.ifEmpty { "Gagal diputar" } else if (s.loading) "Memuat…" else t.artist,
                        maxLines = 1, overflow = TextOverflow.Ellipsis, color = Color(0xFFEDEDED), fontSize = 13.sp,
                    )
                }
                Box(Modifier.size(44.dp).pressable(.85f, .85f) { Player.toggle() }, contentAlignment = Alignment.Center) {
                    if (s.loading && !s.playing) CircularProgressIndicator(Modifier.size(22.dp), color = White, strokeWidth = 2.dp)
                    else Icon(if (s.playing) Ico.Pause else Ico.Play, if (s.playing) "Jeda" else "Putar", Modifier.size(24.dp))
                }
                IconBtn(Ico.Next, "Berikutnya", size = 44.dp, iconSize = 24.dp) { Player.next() }
            }
            val frac = if (p.duration > 0) (p.position / p.duration).coerceIn(0f, 1f) else 0f
            Box(
                Modifier.align(Alignment.BottomStart).padding(horizontal = 30.dp).fillMaxWidth().height(2.dp)
                    .graphicsLayer { scaleX = frac; transformOrigin = TransformOrigin(0f, .5f) }.background(White),
            )
        }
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
        Modifier.fillMaxSize().background(Color(0xFF09090B)).aurora(tint, s.playing)
            .background(Brush.verticalGradient(.15f to Color.Transparent, .65f to Color(0x5C050507), 1f to Color(0xD9050507)))
            .statusBarsPadding().navigationBarsPadding().padding(horizontal = 18.dp),
    ) {
        // Kepala: perkecil | konteks | bagikan
        Row(Modifier.fillMaxWidth().padding(top = 14.dp).staggerIn(0), verticalAlignment = Alignment.CenterVertically) {
            IconBtn(Ico.Down, "Perkecil", onClick = onClose)
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Box(Modifier.width(44.dp).height(5.dp).clip(CircleShape).background(Color(0x4DFFFFFF)))
                Text("SEDANG DIPUTAR", fontSize = 9.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.6.sp, color = Text2)
                Text("LYYT’ZY Music", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = tint)
            }
            IconBtn(Ico.Share, "Bagikan lagu") { a.share(t) }
        }

        // Panggung cover: mengecil saat jeda, melayang pelan saat memutar.
        val scale by animateFloatAsState(if (s.playing) 1f else .9f, spring(dampingRatio = .62f, stiffness = Spring.StiffnessMediumLow), label = "artScale")
        val float = rememberInfiniteTransition(label = "float")
        val fy by float.animateFloat(0f, 1f, infiniteRepeatable(tween(3000, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "fy")
        Box(Modifier.weight(1f).fillMaxWidth().padding(vertical = 14.dp), contentAlignment = Alignment.Center) {
            val artShape = RoundedCornerShape(22.dp)
            Art(
                t, 900,
                Modifier.widthIn(max = 500.dp).fillMaxWidth().aspectRatio(1f)
                    .graphicsLayer {
                        val f = if (s.playing) fy else 0f
                        translationY = -9.dp.toPx() * f
                        rotationZ = (-.35f + .7f * f) * (if (s.playing) 1f else 0f)
                        val sc = scale * (1f + .012f * f)
                        scaleX = sc; scaleY = sc
                    }
                    .shadow(36.dp, artShape, ambientColor = tint, spotColor = tint.copy(alpha = .7f)),
                artShape,
            )
        }

        // Judul + favorit
        Row(Modifier.fillMaxWidth().staggerIn(1), verticalAlignment = Alignment.CenterVertically) {
            AnimatedContent(
                t, Modifier.weight(1f), contentKey = { it.key },
                transitionSpec = { (fadeIn(tween(300)) + slideInVertically(spring(dampingRatio = .7f)) { it / 3 }) togetherWith fadeOut(tween(120)) },
                label = "meta",
            ) { tt ->
                Column {
                    Text(tt.title, fontSize = 26.sp, lineHeight = 31.sp, fontWeight = FontWeight.SemiBold, letterSpacing = (-.4).sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    Text(
                        tt.artist, color = Color(0xFFEDEDED), fontSize = 17.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(top = 2.dp).then(
                            if (tt.artistId.isNotEmpty()) Modifier.pressable(.96f, .96f) { onClose(); a.navigate(Routes.detail("artist", tt.artistId)) } else Modifier,
                        ),
                    )
                }
            }
            IconBtn(Ico.More, "Opsi lagu", glass = true, size = 40.dp, modifier = Modifier.padding(end = 6.dp)) { a.menu(t, null) }
            val pop by animateFloatAsState(if (fav) 1f else 0f, spring(dampingRatio = .35f, stiffness = Spring.StiffnessMedium), label = "pop")
            IconBtn(
                if (fav) Ico.HeartFill else Ico.Heart, "Favorit", Modifier.graphicsLayer { val k = 1f + .25f * pop; scaleX = k; scaleY = k },
                tint = if (fav) White else Text2,
            ) { a.toast(if (Library.toggle(t)) "Ditambahkan ke Favorites" else "Dihapus dari Favorites") }
        }
        if (s.failed || s.loading) {
            Text(
                if (s.failed) s.message.ifEmpty { "Audio gagal dimuat." } else "Memuat audio…",
                color = Text2, fontSize = 13.sp, modifier = Modifier.padding(top = 4.dp),
            )
        }
        val badges = listOf(t.album, t.genre, if (t.duration > 0) fmtTime(t.duration) else "").filter { it.isNotEmpty() }
        if (badges.isNotEmpty()) FlowRow(Modifier.padding(top = 10.dp).staggerIn(2), horizontalArrangement = Arrangement.spacedBy(5.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            badges.forEach { b ->
                Text(
                    b, fontSize = 10.sp, color = tint, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.clip(RoundedCornerShape(99.dp)).background(tint.copy(alpha = .08f)).border(1.dp, tint.copy(alpha = .25f), RoundedCornerShape(99.dp)).padding(horizontal = 8.dp, vertical = 4.dp),
                )
            }
        }

        // Progres
        Column(Modifier.padding(top = 6.dp).staggerIn(3)) {
            val sliderColors = SliderDefaults.colors(thumbColor = White, activeTrackColor = White, inactiveTrackColor = Color(0x38FFFFFF))
            Slider(
                value = drag ?: frac, onValueChange = { drag = it },
                onValueChangeFinished = { drag?.let { Player.seekTo(it * dur) }; drag = null },
                enabled = dur > 0, colors = sliderColors,
                thumb = { Box(Modifier.size(14.dp).shadow(6.dp, CircleShape, spotColor = Color.White).background(White, CircleShape)) },
                track = { st ->
                    SliderDefaults.Track(
                        st, Modifier.height(5.dp), colors = sliderColors, enabled = dur > 0,
                        thumbTrackGapSize = 0.dp, trackInsideCornerSize = 0.dp, drawStopIndicator = null,
                    )
                },
            )
            Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp)) {
                Text(fmtTime(drag?.let { it * dur } ?: p.position), fontSize = 12.sp, color = Text2, style = TextStyle(fontFeatureSettings = "tnum"))
                Spacer(Modifier.weight(1f))
                Text(fmtTime(dur), fontSize = 12.sp, color = Text2, style = TextStyle(fontFeatureSettings = "tnum"))
            }
        }

        // Kontrol
        Row(Modifier.fillMaxWidth().padding(vertical = 8.dp).staggerIn(4), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(50.dp).clip(CircleShape).background(if (s.shuffle) Color(0x1FFFFFFF) else Color.Transparent).pressable(.85f, .85f) { Player.toggleShuffle() },
                contentAlignment = Alignment.Center,
            ) { Icon(Ico.Shuffle, "Acak", Modifier.size(25.dp), tint = if (s.shuffle) White else Text2) }
            IconBtn(Ico.Prev, "Sebelumnya", size = 50.dp, iconSize = 25.dp) { Player.prev() }
            Box(
                Modifier.size(72.dp).shadow(18.dp, CircleShape, ambientColor = tint, spotColor = tint.copy(alpha = .6f)).clip(CircleShape).background(White)
                    .pressable(.92f, .92f) { Player.toggle() },
                contentAlignment = Alignment.Center,
            ) {
                if (s.loading && !s.playing) CircularProgressIndicator(Modifier.size(30.dp), color = Ink, strokeWidth = 3.dp)
                else Icon(if (s.playing) Ico.Pause else Ico.Play, if (s.playing) "Jeda" else "Putar", Modifier.size(30.dp), tint = Ink)
            }
            IconBtn(Ico.Next, "Berikutnya", size = 50.dp, iconSize = 25.dp) { Player.next() }
            Box(
                Modifier.size(50.dp).clip(CircleShape).background(if (s.repeat != Repeat.OFF) Color(0x1FFFFFFF) else Color.Transparent).pressable(.85f, .85f) { Player.cycleRepeat() },
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    Ico.Repeat, "Ulangi: ${when (s.repeat) { Repeat.OFF -> "mati"; Repeat.ALL -> "semua"; Repeat.ONE -> "satu lagu" }}",
                    Modifier.size(25.dp), tint = if (s.repeat != Repeat.OFF) White else Text2,
                )
                if (s.repeat == Repeat.ONE) Text("1", Modifier.align(Alignment.TopEnd).padding(top = 6.dp, end = 8.dp), fontSize = 10.sp, fontWeight = FontWeight.Bold)
            }
        }

        // Kaki: waktu tidur (kiri) | lirik (tengah) | antrean (kanan)
        var showSleep by remember { mutableStateOf(false) }
        val sleepEnd by Player.sleepEnd.collectAsState()
        var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
        LaunchedEffect(sleepEnd) { while (sleepEnd > 0) { now = System.currentTimeMillis(); delay(15_000) } }
        val left = ((sleepEnd - now) / 60_000L + 1).coerceAtLeast(1)
        Row(Modifier.fillMaxWidth().padding(bottom = 12.dp).staggerIn(5), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            LyButton(if (sleepEnd > 0) "$left mnt" else "Tidur", icon = Ico.Moon, ghost = true, hPad = 16.dp, gap = 6.dp) { showSleep = true }
            LyButton("Lirik", icon = Ico.Lyrics, ghost = true, hPad = 16.dp, gap = 6.dp, onClick = onLyrics)
            LyButton("Antrean", icon = Ico.Queue, ghost = true, hPad = 16.dp, gap = 6.dp, onClick = onQueue)
        }
        if (showSleep) SleepSheet(sleepEnd > 0) { showSleep = false }
    }
}

// ---------- Waktu tidur ----------
@Composable
private fun SleepSheet(active: Boolean, onDismiss: () -> Unit) {
    val a = LocalActions.current
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = Color(0xFF161616)) {
        Text("Waktu tidur", Modifier.padding(horizontal = 20.dp, vertical = 8.dp), fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
        Text("Pemutaran dijeda otomatis setelah waktu yang dipilih.", Modifier.padding(horizontal = 20.dp), color = Text2, fontSize = 13.sp)
        Spacer(Modifier.height(8.dp))
        listOf(15, 30, 45, 60, 90, 120).forEach { m ->
            Row(
                Modifier.fillMaxWidth().pressable(.98f, .98f) {
                    Player.setSleep(m); a.toast("Waktu tidur: $m menit"); onDismiss()
                }.padding(horizontal = 24.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) { Icon(Ico.Moon, null, Modifier.size(20.dp), tint = Text2); Spacer(Modifier.width(16.dp)); Text(if (m >= 60 && m % 60 == 0) "${m / 60} jam" else "$m menit") }
        }
        if (active) Row(
            Modifier.fillMaxWidth().pressable(.98f, .98f) { Player.setSleep(0); a.toast("Waktu tidur dimatikan"); onDismiss() }.padding(horizontal = 24.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) { Icon(Ico.Close, null, Modifier.size(20.dp), tint = Text2); Spacer(Modifier.width(16.dp)); Text("Matikan waktu tidur") }
        Spacer(Modifier.height(24.dp))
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
                        val on = !lyr.synced || n == active
                        val c by animateColorAsState(if (on) White else Color(0xFF777777), tween(350), label = "lyc")
                        val dx by animateDpAsState(if (lyr.synced && n == active) 5.dp else 0.dp, spring(dampingRatio = .62f, stiffness = Spring.StiffnessMediumLow), label = "lyx")
                        Text(
                            line.text,
                            Modifier.fillMaxWidth().offset(x = dx).clip(RoundedCornerShape(16.dp))
                                .then(if (lyr.synced) Modifier.clickable { line.time?.let { Player.seekTo(it) } } else Modifier)
                                .padding(horizontal = 4.dp, vertical = 8.dp),
                            fontSize = if (lyr.synced) 22.sp else 17.sp, fontWeight = FontWeight.SemiBold, letterSpacing = (-.3).sp,
                            color = c, textAlign = TextAlign.Start,
                        )
                    }
                    item { Text("Lirik oleh LRCLIB", Modifier.padding(top = 16.dp), color = Muted, style = MaterialTheme.typography.bodySmall) }
                }
            }
        }
        Spacer(Modifier.height(24.dp))
    }
}
