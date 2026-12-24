package com.januplatforms.noctera.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.januplatforms.noctera.data.Item
import com.januplatforms.noctera.data.LyricLine
import com.januplatforms.noctera.data.Lyrics
import com.januplatforms.noctera.data.LyricsResult
import com.januplatforms.noctera.player.Player
import kotlinx.coroutines.CancellationException

private val Dim = Color(0xFF5E5E66)

/**
 * Layar lirik layar penuh: piringan berputar dengan cincin progres, lirik yang terisi kata demi kata
 * mengikuti nyanyian, baris aktif membesar di tengah, dan kontrol putar di bawah.
 */
@Composable
fun LyricsScreen(onClose: () -> Unit) {
    val s by Player.state.collectAsState()
    val p by Player.progress.collectAsState()
    val t = s.current ?: run { onClose(); return }
    val tint = rememberArtTint(t)
    var result by remember { mutableStateOf<Result<LyricsResult>?>(null) }
    var attempt by remember { mutableIntStateOf(0) }
    LaunchedEffect(t.key, attempt) {
        result = null
        result = try { Result.success(Lyrics.load(t, p.duration.toInt())) }
        catch (e: CancellationException) { throw e }
        catch (e: Exception) { Result.failure(e) }
    }
    val dur = if (p.duration > 0) p.duration else t.duration.toFloat()
    val frac = if (dur > 0) (p.position / dur).coerceIn(0f, 1f) else 0f

    Column(
        Modifier.fillMaxSize().background(Color(0xFF09090B)).aurora(tint, s.playing)
            .background(Brush.verticalGradient(0f to Color(0x33050507), 1f to Color(0xE6050507)))
            .statusBarsPadding().navigationBarsPadding(),
    ) {
        // Kepala
        Row(Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 14.dp).staggerIn(0), verticalAlignment = Alignment.CenterVertically) {
            Disc(t, s.playing, frac, tint, 74.dp)
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text("LIRIK", fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 2.sp, color = tint)
                Text(t.title, fontSize = 19.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(t.artist, fontSize = 14.sp, color = DText2, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            IconBtn(Ico.Down, "Tutup lirik", glass = true, onClick = onClose)
        }

        Box(Modifier.weight(1f).fillMaxWidth()) {
            val r = result
            when {
                r == null -> Column(Modifier.align(Alignment.Center), horizontalAlignment = Alignment.CenterHorizontally) {
                    CircularProgressIndicator(color = Color.White, strokeWidth = 2.dp, modifier = Modifier.size(26.dp))
                    Text("Mencari lirik…", Modifier.padding(top = 12.dp), color = DText2)
                }
                r.isFailure -> Box(Modifier.align(Alignment.Center)) {
                    StateBox("Lirik gagal dimuat", "Periksa koneksi lalu coba lagi.", "Coba lagi") { attempt++ }
                }
                r.getOrThrow().lines.isEmpty() -> Box(Modifier.align(Alignment.Center)) {
                    StateBox("Lirik belum tersedia", "LRCLIB tidak menemukan lirik yang cocok untuk lagu ini.")
                }
                else -> LyricsList(r.getOrThrow(), tint)
            }
            // Pudar di tepi atas dan bawah
            Box(Modifier.align(Alignment.TopCenter).fillMaxWidth().height(40.dp).background(Brush.verticalGradient(listOf(Color(0xFF09090B), Color.Transparent))))
            Box(Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(40.dp).background(Brush.verticalGradient(listOf(Color.Transparent, Color(0xFF09090B)))))
        }

        // Kontrol
        var drag by remember { mutableStateOf<Float?>(null) }
        Column(Modifier.padding(horizontal = 18.dp).padding(bottom = 14.dp).staggerIn(2)) {
            val colors = SliderDefaults.colors(thumbColor = Color.White, activeTrackColor = Color.White, inactiveTrackColor = Color(0x38FFFFFF))
            Slider(
                value = drag ?: frac, onValueChange = { drag = it },
                onValueChangeFinished = { drag?.let { Player.seekTo(it * dur) }; drag = null },
                enabled = dur > 0, colors = colors,
                thumb = { Box(Modifier.size(14.dp).shadow(6.dp, CircleShape, spotColor = Color.White).background(Color.White, CircleShape)) },
                track = { st ->
                    SliderDefaults.Track(st, Modifier.height(5.dp), colors = colors, enabled = dur > 0, thumbTrackGapSize = 0.dp, trackInsideCornerSize = 0.dp, drawStopIndicator = null)
                },
            )
            Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp)) {
                Text(fmtTime(drag?.let { it * dur } ?: p.position), fontSize = 12.sp, color = DText2)
                Spacer(Modifier.weight(1f))
                Text(fmtTime(dur), fontSize = 12.sp, color = DText2)
            }
            Row(Modifier.fillMaxWidth().padding(top = 6.dp), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                IconBtn(Ico.Prev, "Sebelumnya", size = 52.dp, iconSize = 26.dp) { Player.prev() }
                Spacer(Modifier.width(22.dp))
                Box(
                    Modifier.size(64.dp).shadow(16.dp, CircleShape, ambientColor = tint, spotColor = tint.copy(alpha = .6f)).clip(CircleShape).background(Color.White)
                        .pressable(.92f, .92f) { Player.toggle() },
                    contentAlignment = Alignment.Center,
                ) {
                    if (s.loading && !s.playing) CircularProgressIndicator(Modifier.size(26.dp), color = DInk, strokeWidth = 3.dp)
                    else Icon(if (s.playing) Ico.Pause else Ico.Play, if (s.playing) "Jeda" else "Putar", Modifier.size(28.dp), tint = DInk)
                }
                Spacer(Modifier.width(22.dp))
                IconBtn(Ico.Next, "Berikutnya", size = 52.dp, iconSize = 26.dp) { Player.next() }
            }
        }
    }
}

/** Piringan: cover bulat berputar dengan alur halus, lubang tengah, dan cincin progres lagu. */
@Composable
private fun Disc(t: Item, playing: Boolean, frac: Float, tint: Color, size: Dp) {
    val animFrac by animateFloatAsState(frac, tween(300), label = "discFrac")
    Box(Modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val w = 3.5.dp.toPx()
            val inset = w / 2
            val arc = Size(this.size.width - w, this.size.height - w)
            drawArc(Color(0x26FFFFFF), 0f, 360f, false, Offset(inset, inset), arc, style = Stroke(w))
            drawArc(tint, -90f, 360f * animFrac, false, Offset(inset, inset), arc, style = Stroke(w, cap = StrokeCap.Round))
        }
        Box(Modifier.padding(8.dp).fillMaxSize().spinning(playing, 10f), contentAlignment = Alignment.Center) {
            Art(t, 160, Modifier.fillMaxSize(), CircleShape)
            Canvas(Modifier.fillMaxSize()) {
                val c = Offset(this.size.width / 2, this.size.height / 2)
                listOf(.42f, .3f).forEach { drawCircle(Color(0x22000000), this.size.minDimension * it, c, style = Stroke(1.dp.toPx())) }
                drawCircle(Color(0xFF09090B), 6.dp.toPx(), c)
                drawCircle(Color(0x40FFFFFF), 6.dp.toPx(), c, style = Stroke(1.dp.toPx()))
            }
        }
    }
}

@Composable
private fun LyricsList(lyr: LyricsResult, tint: Color) {
    val lines = lyr.lines
    val progress by Player.progress.collectAsState()
    val active by remember(lyr) {
        derivedStateOf {
            if (!lyr.synced) -1 else lines.indexOfLast { (it.time ?: 0f) <= progress.position + .15f }
        }
    }
    val list = rememberLazyListState()
    // Baris aktif dijaga sekitar sepertiga layar dari atas, bergerak halus.
    LaunchedEffect(active) {
        if (active >= 0) {
            val offset = (list.layoutInfo.viewportSize.height * .3f).toInt()
            list.animateScrollToItem(active, -offset)
        }
    }
    val pad = 160.dp
    LazyColumn(Modifier.fillMaxSize(), state = list, contentPadding = PaddingValues(start = 22.dp, end = 22.dp, top = 20.dp, bottom = pad + 120.dp)) {
        itemsIndexed(lines) { n, line ->
            LyricRow(line, n, active, lines.getOrNull(n + 1)?.time, lyr.synced, tint)
        }
        item { Text("Lirik oleh LRCLIB", Modifier.padding(top = 28.dp).fillMaxWidth(), color = DMuted, fontSize = 11.sp, textAlign = TextAlign.Center) }
    }
}

@Composable
private fun LyricRow(line: LyricLine, n: Int, active: Int, nextTime: Float?, synced: Boolean, tint: Color) {
    val isActive = synced && n == active
    val dist = if (!synced || active < 0) 0 else kotlin.math.abs(n - active)
    val alpha by animateFloatAsState(
        when { !synced -> .9f; dist == 0 -> 1f; dist == 1 -> .55f; dist == 2 -> .38f; else -> .24f },
        tween(400), label = "lyA",
    )
    val scale by animateFloatAsState(if (!synced || isActive) 1f else .88f, spring(dampingRatio = .7f, stiffness = Spring.StiffnessMediumLow), label = "lyS")
    val glow by animateFloatAsState(if (isActive) 1f else 0f, tween(500), label = "lyG")
    val seekable = synced && line.time != null

    Box(
        Modifier.fillMaxWidth().padding(vertical = 7.dp)
            .graphicsLayer { this.alpha = alpha; scaleX = scale; scaleY = scale; transformOrigin = TransformOrigin(0f, .5f) }
            .clip(RoundedCornerShape(18.dp))
            .then(if (seekable) Modifier.pressable(.98f, .98f) { line.time?.let { Player.seekTo(it) } } else Modifier),
    ) {
        if (glow > 0f) Box(
            Modifier.matchParentSize().graphicsLayer { this.alpha = glow }
                .background(Brush.horizontalGradient(listOf(tint.copy(alpha = .14f), Color.Transparent))),
        )
        val fontSize = if (synced) 28.sp else 19.sp
        if (isActive) ActiveLine(line, nextTime, fontSize, tint)
        else Text(
            line.text, Modifier.padding(horizontal = 6.dp, vertical = 4.dp),
            color = if (!synced) Color(0xFFE6E6E6) else if (n < active) Color(0xFFB4B4BA) else Dim,
            fontSize = fontSize, lineHeight = if (synced) 34.sp else 27.sp, fontWeight = if (synced) FontWeight.Bold else FontWeight.Medium,
            letterSpacing = (-.5).sp,
        )
    }
}

/** Baris yang sedang dinyanyikan: kata terisi putih satu per satu sesuai waktu, kata aktif menyala warna cover. */
@Composable
private fun ActiveLine(line: LyricLine, nextTime: Float?, fontSize: androidx.compose.ui.unit.TextUnit, tint: Color) {
    val progress by Player.progress.collectAsState()
    val playing by Player.state.collectAsState()
    // Posisi dihaluskan per frame (progress dari pemutar hanya diperbarui berkala).
    var smooth by remember { mutableFloatStateOf(progress.position) }
    LaunchedEffect(progress.position, playing.playing) {
        smooth = progress.position
        if (!playing.playing) return@LaunchedEffect
        val base = progress.position
        val start = withFrameNanos { it }
        while (true) withFrameNanos { now -> smooth = base + (now - start) / 1_000_000_000f }
    }
    val start = line.time ?: 0f
    val span = ((nextTime ?: (start + 4f)) - start).coerceIn(.6f, 9f) * .9f
    val words = remember(line.text) { line.text.split(' ').filter { it.isNotEmpty() } }
    val weights = remember(words) { words.map { it.length + 1f } }
    val total = weights.sum().coerceAtLeast(1f)
    val annotated = buildAnnotatedString {
        var acc = 0f
        words.forEachIndexed { k, w ->
            val ws = acc / total * span; val we = (acc + weights[k]) / total * span
            acc += weights[k]
            val f = ((smooth - start - ws) / (we - ws).coerceAtLeast(.05f)).coerceIn(0f, 1f)
            val current = f > 0f && f < 1f
            val c = if (current) lerp(Dim, lerp(tint, Color.White, .6f), f) else lerp(Dim, Color.White, f)
            withStyle(SpanStyle(color = c)) { append(w) }
            if (k < words.lastIndex) append(" ")
        }
    }
    Text(
        annotated, Modifier.padding(horizontal = 6.dp, vertical = 4.dp),
        fontSize = fontSize, lineHeight = 34.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = (-.5).sp,
    )
}
