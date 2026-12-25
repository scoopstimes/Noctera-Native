package com.januplatforms.noctera.ui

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
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.drawable.toBitmap
import coil.imageLoader
import coil.request.ImageRequest
import coil.request.SuccessResult
import com.januplatforms.noctera.data.Item
import com.januplatforms.noctera.data.Library
import com.januplatforms.noctera.player.Player
import com.januplatforms.noctera.player.Repeat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

private val White = Color.White
private val PlayInk = Color(0xFF0A0A0D)

// ---------- Mini player (Apple Music floating capsule) ----------
@Composable
fun MiniPlayer(onExpand: () -> Unit) {
    val s by Player.state.collectAsState()
    val p by Player.progress.collectAsState()
    var last by remember { mutableStateOf<Item?>(null) }
    s.current?.let { last = it }
    val density = LocalDensity.current

    AnimatedVisibility(
        visible = s.current != null,
        enter = slideInVertically(spring(dampingRatio = .72f, stiffness = Spring.StiffnessMediumLow)) {
            with(density) { 24.dp.roundToPx() }
        } + fadeIn() + scaleIn(initialScale = .97f),
        exit = slideOutVertically { with(density) { 24.dp.roundToPx() } } + fadeOut(),
    ) {
        val t = last ?: return@AnimatedVisibility
        val tint = rememberArtTint(t)
        val shape = RoundedCornerShape(22.dp)

        Box(
            Modifier
                .fillMaxWidth()
                .padding(bottom = 8.dp)
                .liquid(shape)
                .pressable(.985f, .985f, onClick = onExpand),
        ) {
            Row(
                Modifier.padding(start = 10.dp, end = 10.dp, top = 9.dp, bottom = 11.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    Modifier
                        .size(48.dp)
                        .shadow(8.dp, RoundedCornerShape(11.dp), ambientColor = Color.Black, spotColor = tint.copy(alpha = .45f))
                        .border(0.75.dp, Color(0x28FFFFFF), RoundedCornerShape(11.dp)),
                ) {
                    Art(t, 160, Modifier.fillMaxSize(), RoundedCornerShape(11.dp))
                }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            t.title,
                            Modifier.weight(1f, fill = false),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            fontSize = 14.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            letterSpacing = (-.2).sp,
                        )
                        if (s.playing) {
                            Spacer(Modifier.width(7.dp))
                            EqBars(playing = true, color = if (Pal.light) Fg else tint)
                        }
                    }
                    Text(
                        when {
                            s.failed -> s.message.ifEmpty { "Gagal diputar" }
                            s.loading -> "Memuat…"
                            else -> t.artist
                        },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        color = Text2,
                        fontSize = 12.5.sp,
                    )
                }
                Spacer(Modifier.width(6.dp))
                Box(
                    Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(if (Pal.light) Color(0x14000000) else Color(0x1EFFFFFF))
                        .pressable(.86f, .86f) { Player.toggle() },
                    contentAlignment = Alignment.Center,
                ) {
                    if (s.loading && !s.playing) {
                        CircularProgressIndicator(Modifier.size(18.dp), color = Fg, strokeWidth = 2.dp)
                    } else {
                        Icon(
                            if (s.playing) Ico.Pause else Ico.Play,
                            if (s.playing) "Jeda" else "Putar",
                            Modifier.size(22.dp),
                            tint = Fg,
                        )
                    }
                }
                Spacer(Modifier.width(4.dp))
                IconBtn(Ico.Next, "Berikutnya", size = 40.dp, iconSize = 22.dp) { Player.next() }
            }

            val frac = if (p.duration > 0) (p.position / p.duration).coerceIn(0f, 1f) else 0f
            Box(
                Modifier
                    .align(Alignment.BottomStart)
                    .fillMaxWidth()
                    .height(2.5.dp)
                    .background(Fg.copy(alpha = .10f)),
            ) {
                Box(
                    Modifier
                        .fillMaxSize()
                        .graphicsLayer { scaleX = frac; transformOrigin = TransformOrigin(0f, .5f) }
                        .background(Brush.horizontalGradient(listOf(tint.copy(alpha = .9f), Fg.copy(alpha = .95f)))),
                )
            }
        }
    }
}

// ---------- Warna dominan cover ----------
@Composable
fun rememberArtTint(t: Item): Color {
    val ctx = LocalContext.current
    var tint by remember { mutableStateOf(Color(0xFF9EA7B8)) }
    LaunchedEffect(t.key, t.art) {
        val url = artCandidates(t.art, 300, t.vid).firstOrNull() ?: return@LaunchedEffect
        val lifted = withContext(Dispatchers.IO) {
            runCatching {
                val res = ctx.imageLoader.execute(
                    ImageRequest.Builder(ctx).data(url).allowHardware(false).size(28).build(),
                )
                val bmp = ((res as? SuccessResult)?.drawable ?: return@runCatching null).toBitmap(28, 28)
                val px = IntArray(28 * 28).also { bmp.getPixels(it, 0, 28, 0, 0, 28, 28) }
                var r = 0.0
                var g = 0.0
                var b = 0.0
                var total = 0.0
                for (pxColor in px) {
                    val pr = (pxColor shr 16) and 0xFF
                    val pg = (pxColor shr 8) and 0xFF
                    val pb = pxColor and 0xFF
                    val sat = (maxOf(pr, pg, pb) - minOf(pr, pg, pb)) / 255.0
                    val w = .25 + sat * 2.0
                    r += pr * w
                    g += pg * w
                    b += pb * w
                    total += w
                }
                if (total == 0.0) {
                    null
                } else {
                    fun lift(v: Double) = (minOf(235.0, maxOf(105.0, v / total)) * .82 + 48).toInt().coerceIn(0, 255)
                    Color(lift(r), lift(g), lift(b))
                }
            }.getOrNull()
        }
        if (lifted != null) tint = lifted
    }
    return animateColorAsState(tint, label = "tint").value
}

// ---------- Now Playing (Apple Music full-bleed) ----------
@Composable
fun NowPlaying(onClose: () -> Unit, onQueue: () -> Unit, onLyrics: () -> Unit) {
    val a = LocalActions.current
    val s by Player.state.collectAsState()
    val p by Player.progress.collectAsState()
    val lib by Library.data.collectAsState()
    val t = s.current

    LaunchedEffect(t) {
        if (t == null) onClose()
    }
    if (t == null) return

    val tint = rememberArtTint(t)
    val fav = lib.song.any { it.key == t.key }
    var drag by remember { mutableStateOf<Float?>(null) }
    val isScrubbing = drag != null
    val dur = if (p.duration > 0) p.duration else t.duration.toFloat()
    val frac = if (dur > 0) (p.position / dur).coerceIn(0f, 1f) else 0f

    val bgBrush = Brush.verticalGradient(
        0f to tint.copy(alpha = .48f),
        .45f to Color(0xFF131319),
        1f to Color(0xFF08080A),
    )

    Box(
        Modifier
            .fillMaxSize()
            .background(Color(0xFF08080A))
            .background(bgBrush),
    ) {
        Box(
            Modifier
                .fillMaxWidth()
                .height(440.dp)
                .background(
                    Brush.radialGradient(
                        listOf(tint.copy(alpha = .34f), Color.Transparent),
                        radius = 750f,
                    ),
                ),
        )
        Column(
            Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 24.dp),
        ) {
            // Grabber + konteks
            Column(
                Modifier.fillMaxWidth().padding(top = 10.dp, bottom = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(
                    Modifier
                        .width(40.dp)
                        .height(5.dp)
                        .clip(CircleShape)
                        .background(Color(0x5EFFFFFF))
                        .clickable(onClick = onClose),
                )
                Row(
                    Modifier.fillMaxWidth().padding(top = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconBtn(Ico.Down, "Perkecil", onClick = onClose, tint = White)
                    Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            "SEDANG DIPUTAR",
                            fontSize = 9.5.sp,
                            fontWeight = FontWeight.Medium,
                            letterSpacing = 1.6.sp,
                            color = Color(0x88FFFFFF),
                        )
                        Text(
                            t.album.ifEmpty { "NOCTERA" }.uppercase(),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.2.sp,
                            color = Color(0xCCFFFFFF),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    IconBtn(Ico.Share, "Bagikan lagu", tint = White) { a.share(t) }
                }
            }

            // Artwork utama
            val artScale by animateFloatAsState(
                targetValue = if (s.playing) 1f else .85f,
                animationSpec = spring(dampingRatio = .72f, stiffness = Spring.StiffnessMediumLow),
                label = "artScale",
            )
            val floatAnim = rememberInfiniteTransition(label = "float")
            val fy by floatAnim.animateFloat(
                0f, 1f,
                infiniteRepeatable(tween(3400, easing = FastOutSlowInEasing), RepeatMode.Reverse),
                label = "fy",
            )
            Box(
                Modifier.weight(1f).fillMaxWidth().padding(vertical = 16.dp),
                contentAlignment = Alignment.Center,
            ) {
                val artShape = RoundedCornerShape(18.dp)
                Box(
                    Modifier
                        .widthIn(max = 460.dp)
                        .fillMaxWidth()
                        .aspectRatio(1f)
                        .graphicsLayer {
                            val f = if (s.playing) fy else 0f
                            translationY = -5.dp.toPx() * f
                            scaleX = artScale
                            scaleY = artScale
                        }
                        .shadow(32.dp, artShape, ambientColor = Color.Black, spotColor = tint.copy(alpha = .65f))
                        .border(0.75.dp, Color(0x2EFFFFFF), artShape),
                ) {
                    Art(t, 900, Modifier.fillMaxSize(), artShape)
                }
            }

            // Judul, artis, favorit, opsi
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                AnimatedContent(
                    targetState = t,
                    modifier = Modifier.weight(1f),
                    contentKey = { it.key },
                    transitionSpec = {
                        (fadeIn(tween(240)) + slideInVertically(spring(dampingRatio = .8f)) { it / 4 }) togetherWith
                            fadeOut(tween(120))
                    },
                    label = "meta",
                ) { tt ->
                    Column {
                        Text(
                            tt.title,
                            fontSize = 23.sp,
                            lineHeight = 28.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = (-.4).sp,
                            color = White,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            tt.artist,
                            color = Color(0xCCFFFFFF),
                            fontSize = 16.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier
                                .padding(top = 2.dp)
                                .then(
                                    if (tt.artistId.isNotEmpty()) {
                                        Modifier.pressable(.96f, .96f) {
                                            onClose()
                                            a.navigate(Routes.detail("artist", tt.artistId))
                                        }
                                    } else {
                                        Modifier
                                    },
                                ),
                        )
                    }
                }
                val pop by animateFloatAsState(
                    if (fav) 1f else 0f,
                    spring(dampingRatio = .4f, stiffness = Spring.StiffnessMedium),
                    label = "pop",
                )
                Spacer(Modifier.width(8.dp))
                Box(
                    Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(if (fav) Color(0x2EFFFFFF) else Color(0x1AFFFFFF))
                        .border(0.75.dp, Color(0x2CFFFFFF), CircleShape)
                        .graphicsLayer { val k = 1f + .18f * pop; scaleX = k; scaleY = k }
                        .pressable(.88f, .88f) {
                            a.toast(if (Library.toggle(t)) "Ditambahkan ke Favorites" else "Dihapus dari Favorites")
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        if (fav) Ico.HeartFill else Ico.Heart,
                        "Favorit",
                        Modifier.size(18.dp),
                        tint = if (fav) White else Color(0xCCFFFFFF),
                    )
                }
                Spacer(Modifier.width(8.dp))
                Box(
                    Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(Color(0x1AFFFFFF))
                        .border(0.75.dp, Color(0x2CFFFFFF), CircleShape)
                        .pressable(.88f, .88f) { a.menu(t, null) },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Ico.More, "Opsi lagu", Modifier.size(18.dp), tint = White)
                }
            }

            if (s.failed || s.loading) {
                Text(
                    if (s.failed) s.message.ifEmpty { "Audio gagal dimuat." } else "Memuat audio…",
                    color = Color(0xB8FFFFFF),
                    fontSize = 12.5.sp,
                    modifier = Modifier.padding(top = 4.dp),
                )
            }

            // Scrubber minimalis tanpa buletan (Canvas + gesture)
            val trackHeight by animateDpAsState(if (isScrubbing) 5.dp else 3.dp, label = "trackH")
            val activeFrac = (drag ?: frac).coerceIn(0f, 1f)
            val currentFrac by rememberUpdatedState(activeFrac)
            val currentDur by rememberUpdatedState(dur)

            Column(Modifier.padding(top = 16.dp)) {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(28.dp)
                        .pointerInput(dur > 0) {
                            if (dur <= 0) return@pointerInput
                            detectTapGestures { offset ->
                                val nextFrac = (offset.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                                drag = null
                                Player.seekTo(nextFrac * currentDur)
                            }
                        }
                        .pointerInput(dur > 0) {
                            if (dur <= 0) return@pointerInput
                            var scrubFrac = currentFrac
                            detectHorizontalDragGestures(
                                onDragStart = { offset ->
                                    scrubFrac = (offset.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                                    drag = scrubFrac
                                },
                                onHorizontalDrag = { change, _ ->
                                    change.consume()
                                    scrubFrac = (change.position.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                                    drag = scrubFrac
                                },
                                onDragEnd = {
                                    Player.seekTo(scrubFrac * currentDur)
                                    drag = null
                                },
                                onDragCancel = { drag = null },
                            )
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Canvas(Modifier.fillMaxWidth().height(28.dp)) {
                        val h = trackHeight.toPx()
                        val cy = size.height / 2f
                        val r = h / 2f
                        val activeW = size.width * activeFrac

                        drawRoundRect(
                            color = Color(0x33FFFFFF),
                            topLeft = Offset(0f, cy - r),
                            size = Size(size.width, h),
                            cornerRadius = CornerRadius(r, r),
                        )
                        if (activeW > 0f) {
                            drawRoundRect(
                                color = White,
                                topLeft = Offset(0f, cy - r),
                                size = Size(activeW, h),
                                cornerRadius = CornerRadius(r, r),
                            )
                        }
                    }
                }
                Row(Modifier.fillMaxWidth().padding(horizontal = 2.dp)) {
                    Text(
                        fmtTime(activeFrac * dur),
                        fontSize = 11.5.sp,
                        color = Color(0x99FFFFFF),
                        style = TextStyle(fontFeatureSettings = "tnum"),
                    )
                    Spacer(Modifier.weight(1f))
                    Text(
                        "-${fmtTime((dur - activeFrac * dur).coerceAtLeast(0f))}",
                        fontSize = 11.5.sp,
                        color = Color(0x99FFFFFF),
                        style = TextStyle(fontFeatureSettings = "tnum"),
                    )
                }
            }

            // Transport utama (tombol play solid/pekat)
            Row(
                Modifier.fillMaxWidth().padding(vertical = 14.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconBtn(
                    Ico.Shuffle,
                    "Acak",
                    size = 46.dp,
                    iconSize = 24.dp,
                    tint = if (s.shuffle) White else Color(0x88FFFFFF),
                ) { Player.toggleShuffle() }
                IconBtn(Ico.Prev, "Sebelumnya", size = 56.dp, iconSize = 34.dp, tint = White) { Player.prev() }
                Box(
                    Modifier
                        .size(72.dp)
                        .shadow(16.dp, CircleShape, ambientColor = Color.Black, spotColor = tint.copy(alpha = .55f))
                        .clip(CircleShape)
                        .background(White)
                        .pressable(.92f, .92f) { Player.toggle() },
                    contentAlignment = Alignment.Center,
                ) {
                    if (s.loading && !s.playing) {
                        CircularProgressIndicator(Modifier.size(28.dp), color = PlayInk, strokeWidth = 2.8.dp)
                    } else {
                        Icon(
                            if (s.playing) Ico.Pause else Ico.Play,
                            if (s.playing) "Jeda" else "Putar",
                            Modifier.size(36.dp),
                            tint = PlayInk,
                        )
                    }
                }
                IconBtn(Ico.Next, "Berikutnya", size = 56.dp, iconSize = 34.dp, tint = White) { Player.next() }
                Box(Modifier.size(46.dp), contentAlignment = Alignment.Center) {
                    IconBtn(
                        Ico.Repeat,
                        "Ulangi",
                        size = 46.dp,
                        iconSize = 24.dp,
                        tint = if (s.repeat != Repeat.OFF) White else Color(0x88FFFFFF),
                    ) { Player.cycleRepeat() }
                    if (s.repeat == Repeat.ONE) {
                        Text(
                            "1",
                            Modifier.align(Alignment.TopEnd).padding(top = 5.dp, end = 6.dp),
                            fontSize = 9.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = White,
                        )
                    }
                }
            }

            // Bar bawah ala Apple Music: tombol ikon mengambang yang bersih (Lirik | Tidur | Antrean)
            var showSleep by remember { mutableStateOf(false) }
            val sleepEnd by Player.sleepEnd.collectAsState()
            var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
            LaunchedEffect(sleepEnd) {
                while (sleepEnd > 0) {
                    now = System.currentTimeMillis()
                    delay(15_000)
                }
            }
            val left = ((sleepEnd - now) / 60_000L + 1).coerceAtLeast(1)

            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(top = 6.dp, bottom = 14.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                @Composable
                fun AppleAction(
                    icon: ImageVector,
                    desc: String,
                    active: Boolean = false,
                    badge: String? = null,
                    onClick: () -> Unit,
                ) {
                    Row(
                        Modifier
                            .height(42.dp)
                            .clip(CircleShape)
                            .background(if (active) Color(0x30FFFFFF) else Color(0x12FFFFFF))
                            .border(
                                0.75.dp,
                                if (active) Color(0x55FFFFFF) else Color(0x20FFFFFF),
                                CircleShape,
                            )
                            .pressable(.9f, .9f, onClick = onClick)
                            .padding(horizontal = if (badge != null) 14.dp else 13.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                    ) {
                        Icon(
                            icon,
                            desc,
                            Modifier.size(21.dp),
                            tint = if (active) White else Color(0xBBFFFFFF),
                        )
                        if (badge != null) {
                            Spacer(Modifier.width(6.dp))
                            Text(
                                badge,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = White,
                                maxLines = 1,
                            )
                        }
                    }
                }
                AppleAction(Ico.Lyrics, "Lirik", onClick = onLyrics)
                AppleAction(
                    Ico.Moon,
                    "Waktu tidur",
                    active = sleepEnd > 0,
                    badge = if (sleepEnd > 0) "${left}m" else null,
                ) { showSleep = true }
                AppleAction(Ico.Queue, "Antrean", onClick = onQueue)
            }
            if (showSleep) SleepSheet(sleepEnd > 0) { showSleep = false }
        }
    }
}

// ---------- Waktu tidur ----------
@Composable
private fun SleepSheet(active: Boolean, onDismiss: () -> Unit) {
    val a = LocalActions.current
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = Surface1, contentColor = Fg) {
        Text("Waktu tidur", Modifier.padding(horizontal = 20.dp, vertical = 8.dp), fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
        Text("Pemutaran dijeda otomatis setelah waktu yang dipilih.", Modifier.padding(horizontal = 20.dp), color = Text2, fontSize = 13.sp)
        Spacer(Modifier.height(8.dp))
        listOf(15, 30, 45, 60, 90, 120).forEach { m ->
            Row(
                Modifier.fillMaxWidth().pressable(.98f, .98f) {
                    Player.setSleep(m)
                    a.toast("Waktu tidur: $m menit")
                    onDismiss()
                }.padding(horizontal = 24.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Ico.Moon, null, Modifier.size(20.dp), tint = Text2)
                Spacer(Modifier.width(16.dp))
                Text(if (m >= 60 && m % 60 == 0) "${m / 60} jam" else "$m menit")
            }
        }
        if (active) {
            Row(
                Modifier.fillMaxWidth().pressable(.98f, .98f) {
                    Player.setSleep(0)
                    a.toast("Waktu tidur dimatikan")
                    onDismiss()
                }.padding(horizontal = 24.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Ico.Close, null, Modifier.size(20.dp), tint = Text2)
                Spacer(Modifier.width(16.dp))
                Text("Matikan waktu tidur")
            }
        }
        Spacer(Modifier.height(24.dp))
    }
}

// ---------- Antrean ----------
@Composable
fun QueueSheet(onDismiss: () -> Unit) {
    val s by Player.state.collectAsState()
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = Surface1, contentColor = Fg) {
        Text("Antrean", Modifier.padding(horizontal = 20.dp, vertical = 8.dp), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
        if (s.queue.isEmpty()) {
            StateBox("Antrean kosong", "Putar lagu untuk mengisi antrean.")
        } else {
            LazyColumn(
                Modifier.heightIn(max = 560.dp),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                itemsIndexed(s.queue) { n, t ->
                    val current = n == s.index
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(if (current) Fg.copy(alpha = .12f) else Color.Transparent)
                            .clickable { Player.jump(n) }
                            .padding(start = 8.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Art(t, 160, Modifier.size(48.dp), RoundedCornerShape(10.dp))
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(t.title, maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = if (current) FontWeight.Bold else FontWeight.Medium)
                            Text(t.artist, maxLines = 1, overflow = TextOverflow.Ellipsis, color = Text2, style = MaterialTheme.typography.bodySmall)
                        }
                        IconButton(onClick = { Player.remove(n) }) {
                            Icon(Icons.Rounded.Close, "Hapus ${t.title} dari antrean", tint = Text2)
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(24.dp))
    }
}
