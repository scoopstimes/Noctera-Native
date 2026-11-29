package id.lyytzy.music.ui

import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import id.lyytzy.music.data.Item
import id.lyytzy.music.player.Player
import kotlinx.coroutines.CancellationException
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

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

@Composable
fun Art(
    item: Item, size: Int, modifier: Modifier = Modifier,
    shape: Shape = if (item.type == "artist") CircleShape else RoundedCornerShape(14.dp),
) = Art(item.art, item.vid, size, modifier, shape)

@Composable
fun Art(src: String, videoId: String, size: Int, modifier: Modifier = Modifier, shape: Shape = RoundedCornerShape(14.dp)) {
    val candidates = remember(src, videoId, size) { artCandidates(src, size, videoId) }
    var idx by remember(candidates) { mutableIntStateOf(0) }
    Box(modifier.clip(shape).background(Surface2)) {
        if (idx < candidates.size) {
            AsyncImage(
                model = candidates[idx], contentDescription = null, contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(), onError = { idx++ },
            )
        }
    }
}

// ---------- Baris & kartu ----------
@Composable
fun TrackRow(item: Item, current: Boolean, number: Int? = null, onClick: () -> Unit, onMore: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp))
            .background(if (current) Color(0x1FFFFFFF) else Color.Transparent)
            .clickable(onClick = onClick).padding(start = 8.dp, top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (number != null) Text("$number", Modifier.width(36.dp), color = Text2, textAlign = TextAlign.Center)
        else Art(item.art, item.vid, 160, Modifier.size(52.dp), RoundedCornerShape(10.dp))
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(item.title, maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.Medium)
            Text(item.artist, maxLines = 1, overflow = TextOverflow.Ellipsis, color = Text2, style = MaterialTheme.typography.bodySmall)
        }
        if (item.duration > 0) Text(fmtTime(item.duration), color = Text2, style = MaterialTheme.typography.bodySmall)
        IconButton(onClick = onMore) { Icon(Icons.Rounded.MoreVert, "Opsi untuk ${item.title}", tint = Text2) }
    }
}

@Composable
fun ItemCard(item: Item, modifier: Modifier = Modifier.width(150.dp), onClick: () -> Unit, onMore: (() -> Unit)? = null) {
    Column(modifier.clip(RoundedCornerShape(16.dp)).clickable(onClick = onClick)) {
        Art(item, 300, Modifier.fillMaxWidth().aspectRatio(1f))
        Spacer(Modifier.height(8.dp))
        val center = item.type == "artist"
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(
                    item.title, maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.Medium,
                    textAlign = if (center) TextAlign.Center else TextAlign.Start, modifier = Modifier.fillMaxWidth(),
                )
                Text(
                    item.artist.ifEmpty { mapOf("album" to "Album", "artist" to "Artis", "playlist" to "Playlist")[item.type] ?: "Lagu" },
                    maxLines = 1, overflow = TextOverflow.Ellipsis, color = Text2, style = MaterialTheme.typography.bodySmall,
                    textAlign = if (center) TextAlign.Center else TextAlign.Start, modifier = Modifier.fillMaxWidth(),
                )
            }
            if (onMore != null && !center) {
                IconButton(onClick = onMore, Modifier.size(32.dp)) { Icon(Icons.Rounded.MoreVert, "Opsi", Modifier.size(18.dp), tint = Text2) }
            }
        }
    }
}

@Composable
fun Rail(items: List<Item>, cardWidth: Dp = 150.dp) {
    val a = LocalActions.current
    LazyRow(horizontalArrangement = Arrangement.spacedBy(14.dp), contentPadding = PaddingValues(horizontal = 16.dp)) {
        items(items) { i ->
            ItemCard(i, Modifier.width(cardWidth), onClick = { a.openItem(i) }, onMore = { a.menu(i, null) })
        }
    }
}

/** Grid dua kolom sederhana (aman di dalam LazyColumn). */
@Composable
fun CardGrid(items: List<Item>) {
    val a = LocalActions.current
    Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(18.dp)) {
        items.chunked(2).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                row.forEach { i -> ItemCard(i, Modifier.weight(1f), onClick = { a.openItem(i) }, onMore = { a.menu(i, null) }) }
                if (row.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
}

@Composable
fun TrackList(items: List<Item>, numbered: Boolean = false, playlistId: String? = null) {
    val a = LocalActions.current
    val cur = Player.state.collectAsState().value.current
    Column(Modifier.padding(horizontal = 8.dp)) {
        items.forEachIndexed { n, s ->
            TrackRow(s, current = cur?.key == s.key, number = if (numbered) n + 1 else null,
                onClick = { a.playList(items, n) }, onMore = { a.menu(s, playlistId) })
        }
    }
}

@Composable
fun SectionHeader(title: String, onAll: (() -> Unit)? = null) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(top = 28.dp, bottom = 12.dp), verticalAlignment = Alignment.Bottom) {
        Text(title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
        if (onAll != null) TextButton(onClick = onAll) { Text("Lihat semua", color = Text2) }
    }
}

@Composable
fun PageHead(title: String, note: String = "") {
    Column(Modifier.padding(horizontal = 16.dp, vertical = 16.dp)) {
        Text(title, style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.Bold)
        if (note.isNotEmpty()) Text(note, color = Text2, modifier = Modifier.padding(top = 4.dp))
    }
}

@Composable
fun StateBox(title: String, message: String, actionLabel: String? = null, onAction: (() -> Unit)? = null) {
    Column(Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 32.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(title, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.titleMedium)
        Text(message, color = Text2, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 6.dp), style = MaterialTheme.typography.bodySmall)
        if (actionLabel != null && onAction != null) {
            Spacer(Modifier.height(14.dp))
            OutlinedButton(onClick = onAction) { Text(actionLabel) }
        }
    }
}

@Composable
fun Chip(label: String, selected: Boolean, onClick: () -> Unit) {
    FilterChip(
        selected = selected, onClick = onClick, label = { Text(label) },
        colors = FilterChipDefaults.filterChipColors(
            selectedContainerColor = Color.White, selectedLabelColor = Color(0xFF0A0A0A),
            containerColor = Surface2, labelColor = Color.White,
        ),
        border = null,
    )
}

// ---------- Skeleton & loader ----------
@Composable
fun SkeletonRail() {
    Row(Modifier.padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        repeat(3) { Box(Modifier.size(150.dp).clip(RoundedCornerShape(14.dp)).background(Surface2)) }
    }
}

@Composable
fun SkeletonRows(n: Int = 5) {
    Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        repeat(n) { Box(Modifier.fillMaxWidth().height(52.dp).clip(RoundedCornerShape(12.dp)).background(Surface2)) }
    }
}

@Composable
fun SkeletonHero() {
    Box(Modifier.padding(horizontal = 16.dp).fillMaxWidth().height(220.dp).clip(RoundedCornerShape(24.dp)).background(Surface2))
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
