package com.januplatforms.noctera.ui

import android.net.Uri
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.januplatforms.noctera.data.Item
import com.januplatforms.noctera.player.Player
import kotlinx.coroutines.CancellationException
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Jarak tepi halaman (--gap di web untuk lebar ponsel). */
val PadX = 18.dp

// ---------- Format ----------
fun fmtTime(sec: Float): String {
    if (!sec.isFinite() || sec < 0) return "0:00"
    val s = sec.toInt()
    return "%d:%02d".format(s / 60, s % 60)
}

fun fmtTime(sec: Int) = fmtTime(sec.toFloat())

fun fmtNumber(n: Long): String = when {
    n >= 1_000_000_000 -> "%.1f M".format(Locale("id"), n / 1e9)
    n >= 1_000_000 -> "%.1f jt".format(Locale("id"), n / 1e6)
    n >= 10_000 -> "%.1f rb".format(Locale("id"), n / 1e3)
    else -> "%,d".format(Locale("id"), n)
}

fun fmtDate(s: String): String = runCatching {
    LocalDate.parse(s.take(10)).format(DateTimeFormatter.ofPattern("d MMMM yyyy", Locale("id")))
}.getOrDefault(s)

object Routes {
    fun detail(type: String, id: String) = "detail/$type/${Uri.encode(id)}"
    fun detail(item: Item) = detail(item.type, item.id)
    fun explore(mood: String) = "explore/${Uri.encode(mood)}"
    fun mine(id: String) = "mine/${Uri.encode(id)}"
}

// ---------- Artwork ----------
/** Urutan URL cover: terbaik dulu, fallback bila ukuran tidak tersedia (maxres tidak selalu ada). */
fun artCandidates(src: String, size: Int, videoId: String): List<String> {
    // Cover album persegi dari YouTube Music: pakai langsung, ubah ukurannya saja.
    if (src.contains("googleusercontent") || src.contains("ggpht")) {
        val px = if (size <= 180) 226 else if (size < 600) 544 else 1200
        return listOf(src.replace(Regex("=w\\d+-h\\d+.*$"), "=w$px-h$px"))
    }
    val id = videoId.ifEmpty { Regex("/vi(?:_webp)?/([A-Za-z0-9_-]{11})").find(src)?.groupValues?.get(1).orEmpty() }
    if (id.isNotEmpty()) {
        val names = when {
            size <= 180 -> listOf("mqdefault.jpg", "hqdefault.jpg")
            size < 600 -> listOf("sddefault.jpg", "hq720.jpg", "hqdefault.jpg")
            else -> listOf("maxresdefault.jpg", "hq720.jpg", "sddefault.jpg", "hqdefault.jpg")
        }
        return (names.map { "https://i.ytimg.com/vi/$id/$it" } + src).filter { it.isNotEmpty() }.distinct()
    }
    return if (src.isEmpty()) emptyList() else listOf(src)
}

private val ArtPlaceholder = Brush.radialGradient(
    0f to Color(0xFF4A4A4A), .55f to Color(0xFF1B1B1B), 1f to Color(0xFF0E0E0E),
    center = Offset(160f, 90f), radius = 700f,
)

@Composable
fun Art(
    item: Item, size: Int, modifier: Modifier = Modifier,
    shape: Shape = if (item.type == "artist") CircleShape else RoundedCornerShape(16.dp),
) = Art(item.art, item.vid, size, modifier, shape)

/** Cover dengan latar radial, muncul perlahan (fade 250 ms), dan garis tepi tipis seperti `.art` di web. */
@Composable
fun Art(src: String, videoId: String, size: Int, modifier: Modifier = Modifier, shape: Shape = RoundedCornerShape(16.dp)) {
    val ctx = LocalContext.current
    val candidates = remember(src, videoId, size) { artCandidates(src, size, videoId) }
    var idx by remember(candidates) { mutableIntStateOf(0) }
    Box(modifier.clip(shape).background(ArtPlaceholder).border(1.dp, Line, shape)) {
        if (idx < candidates.size) {
            AsyncImage(
                model = remember(candidates[idx]) { ImageRequest.Builder(ctx).data(candidates[idx]).crossfade(250).build() },
                contentDescription = null, contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(), onError = { idx++ },
            )
        }
    }
}

// ---------- Tombol & ikon ----------
@Composable
fun Ic(icon: ImageVector, modifier: Modifier = Modifier, size: Dp = 20.dp, tint: Color = LocalContentColorCompat()) {
    Icon(icon, null, modifier.size(size), tint = tint)
}

@Composable
private fun LocalContentColorCompat(): Color = androidx.compose.material3.LocalContentColor.current

/** Tombol utama putih (.btn) atau kaca (.btn--ghost). */
@Composable
fun LyButton(
    label: String, modifier: Modifier = Modifier, icon: ImageVector? = null, ghost: Boolean = false,
    enabled: Boolean = true, hPad: Dp = 22.dp, gap: Dp = 9.dp, onClick: () -> Unit,
) {
    val shape = RoundedCornerShape(99.dp)
    val fg = if (ghost) Fg else Ink
    Row(
        modifier.heightIn(min = 44.dp)
            .then(if (ghost) Modifier.liquid(shape) else Modifier.clip(shape).background(Brush.verticalGradient(listOf(Fg, Fg2))))
            .pressable(enabled = enabled, onClick = onClick)
            .padding(horizontal = hPad),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(gap, Alignment.CenterHorizontally),
    ) {
        if (icon != null) Ic(icon, size = 17.dp, tint = fg)
        Text(label, color = if (enabled) fg else fg.copy(alpha = .5f), fontWeight = FontWeight.SemiBold, maxLines = 1)
    }
}

/** Tombol ikon bulat (.icon-btn); [glass] menambah latar kaca (.glass-btn). */
@Composable
fun IconBtn(
    icon: ImageVector, desc: String, modifier: Modifier = Modifier, size: Dp = 40.dp, iconSize: Dp = 20.dp,
    tint: Color = LocalContentColor.current, glass: Boolean = false, onClick: () -> Unit,
) {
    Box(
        modifier.size(size).then(if (glass) Modifier.clip(CircleShape).background(Glass).border(1.dp, Line, CircleShape) else Modifier)
            .pressable(scaleX = .85f, scaleY = .85f, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { Icon(icon, desc, Modifier.size(iconSize), tint = tint) }
}

// ---------- Baris & kartu ----------
@Composable
fun TrackRow(item: Item, current: Boolean, number: Int? = null, index: Int = 0, onClick: () -> Unit, onMore: () -> Unit) {
    val playing = Player.state.collectAsState().value.playing
    val shape = RoundedCornerShape(14.dp)
    Row(
        Modifier.fillMaxWidth().staggerIn(index, "t${item.key}").clip(shape)
            .then(
                if (current) Modifier.background(Brush.horizontalGradient(listOf(hl(.13f), hl(.02f)))) else Modifier,
            ),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            Modifier.weight(1f).pressable(.98f, .98f, onClick = onClick).padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (number != null) Text("$number", Modifier.width(30.dp), color = Muted, textAlign = TextAlign.Center, style = TextStyle(fontFeatureSettings = "tnum"))
            else Art(item.art, item.vid, 160, Modifier.size(48.dp), RoundedCornerShape(10.dp))
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(item.title, maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.Medium)
                Text(item.artist, maxLines = 1, overflow = TextOverflow.Ellipsis, color = Text2, fontSize = 13.sp)
            }
            Spacer(Modifier.width(8.dp))
            if (current) { EqBars(playing); Spacer(Modifier.width(8.dp)) }
            if (item.duration > 0) Text(fmtTime(item.duration), color = Text2, fontSize = 13.sp, style = TextStyle(fontFeatureSettings = "tnum"))
        }
        IconBtn(Ico.More, "Opsi untuk ${item.title}", tint = Fg, onClick = onMore)
    }
}

@Composable
fun ItemCard(item: Item, modifier: Modifier = Modifier.width(138.dp), index: Int = 0, onClick: () -> Unit, onMore: (() -> Unit)? = null) {
    val artist = item.type == "artist"
    Column(modifier.staggerIn(index, "c${item.type}${item.key}")) {
        Box(Modifier.fillMaxWidth().aspectRatio(1f).pressable(onClick = onClick)) {
            Art(item, 300, Modifier.fillMaxSize())
            if (onMore != null && !artist) {
                Box(
                    Modifier.align(Alignment.TopEnd).padding(6.dp).size(34.dp).clip(CircleShape).background(Color(0xD90E0E0E))
                        .pressable(scaleX = .85f, scaleY = .85f, onClick = onMore),
                    contentAlignment = Alignment.Center,
                ) { Icon(Ico.More, "Opsi untuk ${item.title}", Modifier.size(20.dp), tint = Color.White) }
            }
        }
        val align = if (artist) TextAlign.Center else TextAlign.Start
        Text(
            item.title, Modifier.fillMaxWidth().padding(top = 11.dp), maxLines = 1, overflow = TextOverflow.Ellipsis,
            fontWeight = FontWeight.Medium, textAlign = align,
        )
        Text(
            item.artist.ifEmpty { mapOf("album" to "Album", "artist" to "Artis", "playlist" to "Playlist")[item.type] ?: "Lagu" },
            Modifier.fillMaxWidth(), maxLines = 1, overflow = TextOverflow.Ellipsis, color = Text2, fontSize = 13.5.sp, textAlign = align,
        )
    }
}

@Composable
fun Rail(items: List<Item>, cardWidth: Dp = 138.dp) {
    val a = LocalActions.current
    LazyRow(horizontalArrangement = Arrangement.spacedBy(14.dp), contentPadding = PaddingValues(start = PadX, end = PadX, top = 8.dp, bottom = 12.dp)) {
        items(items.size) { n ->
            val i = items[n]
            ItemCard(i, Modifier.width(cardWidth), n, onClick = { a.openItem(i) }, onMore = { a.menu(i, null) })
        }
    }
}

/** Grid kartu: 2 kolom (3 untuk artis), jarak 22/14 seperti .grid di web mobile. */
@Composable
fun CardGrid(items: List<Item>, columns: Int = 2) {
    val a = LocalActions.current
    Column(Modifier.padding(horizontal = PadX), verticalArrangement = Arrangement.spacedBy(22.dp)) {
        items.chunked(columns).forEachIndexed { r, row ->
            Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                row.forEachIndexed { c, i -> ItemCard(i, Modifier.weight(1f), r * columns + c, onClick = { a.openItem(i) }, onMore = { a.menu(i, null) }) }
                repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

/** Mosaik playlist (.mosaic): ubin 160dp, ubin ke-4 selebar baris. */
@Composable
fun Mosaic(items: List<Item>) {
    val a = LocalActions.current
    val list = items.take(7)
    // Urutan seperti grid "dense": [0,1] [2,4] [3 penuh] [5,6]
    val rows: List<List<Int>> = listOf(listOf(0, 1), listOf(2, 4), listOf(3), listOf(5, 6))
    Column(Modifier.padding(horizontal = PadX), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        var k = 0
        rows.forEach { r ->
            val cells = r.filter { it < list.size }
            if (cells.isNotEmpty()) Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                cells.forEach { idx ->
                    val i = list[idx]
                    Tile(i, Modifier.weight(1f).height(160.dp).staggerIn(k++, "m${i.key}"), onClick = { a.openItem(i) })
                }
                if (cells.size == 1 && r.size == 2) Spacer(Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun Tile(i: Item, modifier: Modifier, onClick: () -> Unit) {
    val shape = RoundedCornerShape(16.dp)
    Box(modifier.clip(shape).pressable(onClick = onClick)) {
        Art(i, 300, Modifier.fillMaxSize(), shape)
        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(.35f to Color.Transparent, 1f to Color(0xE0000000))))
        Column(Modifier.align(Alignment.BottomStart).padding(start = 16.dp, end = 16.dp, bottom = 12.dp)) {
            Text(i.title, maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.Medium, color = Color.White)
            Text(i.artist.ifEmpty { "Playlist" }, maxLines = 1, overflow = TextOverflow.Ellipsis, color = Color(0xFFCCCCCC), fontSize = 13.5.sp)
        }
    }
}

@Composable
fun TrackList(items: List<Item>, numbered: Boolean = false, playlistId: String? = null) {
    val a = LocalActions.current
    val cur = Player.state.collectAsState().value.current
    Column(Modifier.padding(horizontal = PadX - 8.dp)) {
        items.forEachIndexed { n, s ->
            TrackRow(s, current = cur?.key == s.key, number = if (numbered) n + 1 else null, index = n,
                onClick = { a.playList(items, n) }, onMore = { a.menu(s, playlistId) })
        }
    }
}

/** Judul bagian (.block__head) dengan jarak atas 34dp. */
@Composable
fun SectionHeader(title: String, onAll: (() -> Unit)? = null) {
    Row(Modifier.fillMaxWidth().padding(horizontal = PadX).padding(top = 34.dp, bottom = 16.dp), verticalAlignment = Alignment.Bottom) {
        Text(title, Modifier.weight(1f), fontSize = 20.sp, fontWeight = FontWeight.SemiBold, letterSpacing = (-.3).sp)
        if (onAll != null) Text("Lihat semua", Modifier.pressable(onClick = onAll).padding(start = 12.dp), color = Text2, fontSize = 14.sp)
    }
}

@Composable
fun PageHead(title: String, note: String = "") {
    Column(Modifier.padding(horizontal = PadX).padding(top = 12.dp, bottom = 18.dp).staggerIn(0)) {
        Text(title, fontSize = 30.sp, lineHeight = 32.sp, fontWeight = FontWeight.Bold, letterSpacing = (-.9).sp)
        if (note.isNotEmpty()) Text(note, color = Text2, modifier = Modifier.padding(top = 6.dp))
    }
}

/** Kotak status (.state): garis putus-putus, sudut besar. */
@Composable
fun StateBox(title: String, message: String, actionLabel: String? = null, onAction: (() -> Unit)? = null) {
    val shape = RoundedCornerShape(28.dp)
    Column(
        Modifier.fillMaxWidth().padding(horizontal = PadX).clip(shape).background(Surface)
            .drawBehind {
                drawRoundRect(
                    Line, size = Size(size.width, size.height), cornerRadius = androidx.compose.ui.geometry.CornerRadius(28.dp.toPx()),
                    style = Stroke(1.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f))),
                )
            }
            .padding(horizontal = 22.dp, vertical = 36.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(title, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center)
        Text(message, color = Text2, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 6.dp))
        if (actionLabel != null && onAction != null) {
            Spacer(Modifier.height(18.dp))
            LyButton(actionLabel, onClick = onAction)
        }
    }
}

/** Chip filter (.chip): terpilih = putih solid. */
@Composable
fun Chip(label: String, selected: Boolean, onClick: () -> Unit) {
    val bg by animateColorAsState(if (selected) Hi else Surface, label = "chipBg")
    val fg by animateColorAsState(if (selected) Ink else Fg, label = "chipFg")
    val shape = RoundedCornerShape(99.dp)
    Text(
        label, color = fg, fontSize = 14.sp, fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal, maxLines = 1,
        modifier = Modifier.clip(shape).background(bg).border(1.dp, Line, shape)
            .pressable(.92f, .92f, onClick = onClick).padding(horizontal = 17.dp, vertical = 8.dp),
    )
}

// ---------- Skeleton & loader ----------
@Composable
fun SkeletonRail() {
    Row(Modifier.padding(horizontal = PadX), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        repeat(3) { Box(Modifier.width(138.dp).aspectRatio(3f / 4f).skeleton()) }
    }
}

@Composable
fun SkeletonRows(n: Int = 5) {
    Column(Modifier.padding(horizontal = PadX), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        repeat(n) { Box(Modifier.fillMaxWidth().height(62.dp).skeleton()) }
    }
}

@Composable
fun SkeletonHero() {
    Box(Modifier.padding(horizontal = PadX).fillMaxWidth().height(300.dp).skeleton(RoundedCornerShape(36.dp)))
}

/** Muat data async dengan skeleton, galat, dan tombol coba lagi. */
@Composable
fun <T> Load(
    key: Any?,
    skeleton: @Composable () -> Unit = { SkeletonRail() },
    loader: suspend () -> T,
    content: @Composable (T) -> Unit,
) {
    var attempt by remember { mutableIntStateOf(0) }
    var result by remember(key, attempt) { mutableStateOf<Result<T>?>(null) }
    LaunchedEffect(key, attempt) {
        result = try { Result.success(loader()) } catch (e: CancellationException) { throw e } catch (e: Exception) { Result.failure(e) }
    }
    val r = result
    when {
        r == null -> skeleton()
        r.isSuccess -> content(r.getOrThrow())
        else -> StateBox("Gagal memuat", r.exceptionOrNull()?.message.orEmpty(), "Coba lagi") { attempt++ }
    }
}
