package id.lyytzy.music.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import id.lyytzy.music.data.Api
import id.lyytzy.music.data.Item
import id.lyytzy.music.data.Library
import id.lyytzy.music.player.Player
import androidx.compose.foundation.shape.CircleShape
import kotlinx.coroutines.launch
import java.util.Calendar

/** Kata kunci penyusun beranda (katalog tidak punya endpoint "trending"). */
private object Seeds {
    const val hero = "the weeknd"; const val songs = "top hits"; const val albums = "taylor swift"
    const val artists = "coldplay"; const val playlists = "chill"
}

val Moods = listOf("Pop", "Indonesia", "Hip-Hop", "R&B", "Jazz", "Rock", "K-Pop", "Klasik", "Lo-fi", "Dangdut")

private fun greeting(): String {
    val h = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
    return when { h < 11 -> "Selamat pagi"; h < 15 -> "Selamat siang"; h < 18 -> "Selamat sore"; else -> "Selamat malam" }
}

// ---------- Beranda ----------
@Composable
fun HomeScreen() {
    val a = LocalActions.current
    val lib by Library.data.collectAsState()
    LazyColumn(Modifier.fillMaxSize(), contentPadding = bottomPad()) {
        item { PageHead(greeting()) }
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp), contentPadding = PaddingValues(horizontal = PadX)) {
                items(listOf("Discover" to "discover", "Albums" to "albums", "Artists" to "artists", "Playlists" to "playlists", "Diagnostik API" to "diagnostik")) { (l, r) ->
                    Chip(l, false) { a.navigate(r) }
                }
            }
            Spacer(Modifier.height(16.dp))
        }
        item { Load(Seeds.hero, { SkeletonHero() }, { Api.search(Seeds.hero, "song", 12) }) { Hero(it) } }
        if (lib.recent.isNotEmpty()) {
            item { SectionHeader("Recently Played") { a.navigate("recent") }; Rail(lib.recent.take(12)) }
        }
        item {
            SectionHeader("Lagu pilihan")
            Load(Seeds.songs, { SkeletonRows() }, { Api.search(Seeds.songs, "song", 10) }) { TrackList(it) }
        }
        item {
            SectionHeader("Album") { a.navigate("albums") }
            Load(Seeds.albums, loader = { Api.search(Seeds.albums, "album", 12) }) { CardGrid(it.take(6)) }
        }
        item {
            SectionHeader("Artis") { a.navigate("artists") }
            Load(Seeds.artists, loader = { Api.search(Seeds.artists, "artist", 10) }) { Rail(it) }
        }
        item {
            SectionHeader("Playlist") { a.navigate("playlists") }
            Load(Seeds.playlists, loader = { Api.search(Seeds.playlists, "playlist", 10) }) { Mosaic(it) }
        }
    }
}

@Composable
private fun Hero(items: List<Item>) {
    val a = LocalActions.current
    val t = items.firstOrNull() ?: return
    val shape = RoundedCornerShape(30.dp)
    Box(
        Modifier.padding(horizontal = PadX).fillMaxWidth().staggerIn(1).clip(shape)
            .background(Brush.linearGradient(0f to (if (Pal.light) Color(0xFFFFFFFF) else Color(0xFF1D1D1D)), .7f to (if (Pal.light) Color(0xFFE9E9EE) else Color(0xFF0B0B0B)), start = Offset.Zero, end = Offset(900f, 700f)))
            .border(1.dp, Line, shape)
            .drawBehind {
                drawRect(Brush.radialGradient(listOf(if (Pal.light) Color(0x99FFFFFF) else Color(0x47FFFFFF), Color.Transparent), center = Offset(size.width * .5f, size.height * .28f), radius = size.width * .55f))
            },
    ) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 28.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Art(t, 600, Modifier.fillMaxWidth(.72f).widthIn(max = 250.dp).aspectRatio(1f).pressable(.97f, .97f) { a.playList(items, 0) }, RoundedCornerShape(22.dp))
            Spacer(Modifier.height(22.dp))
            Text(
                t.title, textAlign = TextAlign.Center, maxLines = 3, overflow = TextOverflow.Ellipsis,
                style = TextStyle(
                    brush = Brush.linearGradient(listOf(Fg, if (Pal.light) Color(0xFF6A6A72) else Color(0xFF9A9A9A)), start = Offset.Zero, end = Offset(300f, 500f)),
                    fontSize = 32.sp, lineHeight = 34.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = (-1.1).sp,
                ),
            )
            Text(t.artist, Modifier.padding(top = 8.dp), color = if (Pal.light) Text2 else Color(0xFFD0D0D0), fontSize = 17.sp, fontWeight = FontWeight.Light, textAlign = TextAlign.Center)
            if (t.description.isNotEmpty()) Text(
                t.description, Modifier.padding(top = 12.dp), color = Text2, maxLines = 3, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center,
            )
            Row(Modifier.padding(top = 20.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                LyButton("Putar", icon = Ico.Play) { a.playList(items, 0) }
                LyButton("Explore", icon = Ico.Explore, ghost = true) {
                    if (t.albumId.isNotEmpty()) a.navigate(Routes.detail("album", t.albumId)) else a.navigate(Routes.explore("Pop"))
                }
            }
        }
    }
}

// ---------- Explore & Discover ----------
@Composable
fun ExploreScreen(mood: String) {
    val a = LocalActions.current
    LazyColumn(Modifier.fillMaxSize(), contentPadding = bottomPad()) {
        item { PageHead("Explore", "Pilih suasana atau genre.") }
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp), contentPadding = PaddingValues(horizontal = PadX)) {
                items(Moods) { m -> Chip(m, m == mood) { a.navigate(Routes.explore(m)) } }
            }
        }
        item {
            Spacer(Modifier.height(18.dp))
            Load("s$mood", { SkeletonHero() }, { Api.search(mood, "song", 24) }) { songs -> ExploreSongs(mood, songs) }
        }
        item {
            SectionHeader("Album $mood") { a.navigate("albums") }
            Load("a$mood", loader = { Api.search(mood, "album", 12) }) { Rail(it) }
        }
        item {
            SectionHeader("Artis $mood") { a.navigate("artists") }
            Load("r$mood", loader = { Api.search(mood, "artist", 12) }) { Rail(it) }
        }
        item {
            SectionHeader("Playlist $mood") { a.navigate("playlists") }
            Load("p$mood", loader = { Api.search(mood, "playlist", 7) }) { Mosaic(it) }
        }
    }
}

/** Bagian lagu Explore: kartu unggulan besar, lalu lagu lain dalam kolom yang digeser ke samping. */
@Composable
private fun ExploreSongs(mood: String, songs: List<Item>) {
    val a = LocalActions.current
    val first = songs.firstOrNull() ?: return
    val shape = RoundedCornerShape(26.dp)
    Box(
        Modifier.padding(horizontal = PadX).fillMaxWidth().aspectRatio(1.3f).staggerIn(0).clip(shape)
            .pressable(.98f, .98f) { a.playList(songs, 0) },
    ) {
        Art(first, 600, Modifier.fillMaxSize(), shape)
        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(.3f to Color.Transparent, 1f to Color(0xEB000000))))
        Text(
            mood.uppercase(), fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.6.sp,
            modifier = Modifier.align(Alignment.TopStart).padding(14.dp).liquid(RoundedCornerShape(99.dp)).padding(horizontal = 12.dp, vertical = 6.dp),
        )
        Column(Modifier.align(Alignment.BottomStart).padding(start = 18.dp, bottom = 16.dp, end = 86.dp)) {
            Text(first.title, fontSize = 24.sp, lineHeight = 27.sp, fontWeight = FontWeight.Bold, letterSpacing = (-.5).sp, maxLines = 2, overflow = TextOverflow.Ellipsis, color = Color.White)
            Text(first.artist, color = Color(0xFFDDDDDD), maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Box(
            Modifier.align(Alignment.BottomEnd).padding(16.dp).size(52.dp).clip(CircleShape).background(Color.White),
            contentAlignment = Alignment.Center,
        ) { Icon(Ico.Play, "Putar", Modifier.size(24.dp), tint = Color(0xFF0A0A0A)) }
    }

    val rest = songs.drop(1)
    if (rest.isNotEmpty()) {
        SectionHeader("Lagu $mood")
        val pages = rest.chunked(4)
        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp), contentPadding = PaddingValues(horizontal = PadX - 8.dp)) {
            items(pages.size) { pi ->
                Column(Modifier.width(310.dp)) {
                    pages[pi].forEachIndexed { n, song ->
                        val idx = pi * 4 + n + 1
                        TrackRow(song, current = Player.state.collectAsState().value.current?.key == song.key, index = pi * 2 + n,
                            onClick = { a.playList(songs, idx) }, onMore = { a.menu(song, null) })
                    }
                }
            }
        }
    }
}

@Composable
fun DiscoverScreen() = LazyColumn(Modifier.fillMaxSize(), contentPadding = bottomPad()) {
    item { PageHead("Discover", "Playlist, artis, dan album untuk dijelajahi.") }
    item { SectionHeader("Playlist akustik"); Load("d1", loader = { Api.search("acoustic", "playlist", 10) }) { Mosaic(it) } }
    item { SectionHeader("Artis indie"); Load("d2", loader = { Api.search("indie", "artist", 12) }) { Rail(it) } }
    item { SectionHeader("Album jazz"); Load("d3", loader = { Api.search("jazz", "album", 12) }) { CardGrid(it) } }
}

@Composable
fun CollectionScreen(title: String, type: String, seeds: List<String>) = LazyColumn(Modifier.fillMaxSize(), contentPadding = bottomPad()) {
    item { PageHead(title) }
    seeds.forEach { seed ->
        item {
            SectionHeader("Hasil untuk “$seed”")
            Load("$type$seed", { SkeletonRail() }, { Api.search(seed, type, 18) }) {
                if (type == "playlist" && seed == seeds.first()) Mosaic(it) else CardGrid(it, if (type == "artist") 3 else 2)
            }
        }
    }
}

// ---------- Library ----------
@Composable
fun LibraryScreen(tab: String) {
    val a = LocalActions.current
    val lib by Library.data.collectAsState()
    val tabs = listOf("playlists" to "Playlist saya", "albums" to "Album", "artists" to "Artis", "saved" to "Playlist tersimpan")
    LazyColumn(Modifier.fillMaxSize(), contentPadding = bottomPad()) {
        item { PageHead("Your Library", "Tersimpan di akunmu dan ikut ke perangkat mana pun.") }
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp), contentPadding = PaddingValues(horizontal = PadX)) {
                items(tabs) { (k, l) -> Chip(l, k == tab) { a.navigate("library/$k") } }
                item { Chip("Lagu favorit", false) { a.navigate("favorites") } }
                item { Chip("Terakhir diputar", false) { a.navigate("recent") } }
            }
            Spacer(Modifier.height(16.dp))
        }
        when (tab) {
            "albums" -> item { if (lib.album.isEmpty()) StateBox("Belum ada album", "Simpan album dari halamannya.") else CardGrid(lib.album) }
            "artists" -> item { if (lib.artist.isEmpty()) StateBox("Belum ada artis", "Simpan artis dari halamannya.") else CardGrid(lib.artist) }
            "saved" -> item { if (lib.playlist.isEmpty()) StateBox("Belum ada playlist tersimpan", "Simpan playlist dari halamannya.") else CardGrid(lib.playlist) }
            else -> {
                item {
                    LyButton("Buat playlist", Modifier.padding(horizontal = PadX), icon = Ico.Plus) { a.askName("Playlist baru", "Buat playlist", "") { Library.createPlaylist(it) } }
                    Spacer(Modifier.height(16.dp))
                }
                if (lib.custom.isEmpty()) item { StateBox("Belum ada playlist", "Buat playlist, lalu tambahkan lagu lewat menu tiga titik.") }
                else items(lib.custom.chunked(2)) { row ->
                    Row(Modifier.padding(horizontal = PadX).padding(bottom = 22.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                        row.forEach { p ->
                            val cover = p.tracks.firstOrNull()
                            Column(Modifier.weight(1f).pressable { a.navigate(Routes.mine(p.id)) }) {
                                if (cover != null) Art(cover, 300, Modifier.fillMaxWidth().aspectRatio(1f))
                                else Box(Modifier.fillMaxWidth().aspectRatio(1f).clip(RoundedCornerShape(16.dp)).background(Surface2).border(1.dp, Line, RoundedCornerShape(16.dp)))
                                Text(p.name, Modifier.padding(top = 11.dp), maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.Medium)
                                Text("${p.tracks.size} lagu", color = Text2, fontSize = 13.5.sp)
                            }
                        }
                        if (row.size == 1) Spacer(Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

@Composable
fun SongListScreen(title: String, list: List<Item>, emptyTitle: String, emptyMsg: String) {
    val a = LocalActions.current
    LazyColumn(Modifier.fillMaxSize(), contentPadding = bottomPad()) {
        item { PageHead(title) }
        if (list.isEmpty()) item { StateBox(emptyTitle, emptyMsg, "Cari lagu") { a.openSearch() } }
        else {
            item {
                PlayAllButton { a.playList(list, 0) }
                TrackList(list)
            }
        }
    }
}

@Composable
fun PlayAllButton(label: String = "Putar semua", onClick: () -> Unit) {
    LyButton(label, Modifier.padding(horizontal = PadX, vertical = 8.dp), icon = Ico.Play, onClick = onClick)
}

@Composable
fun FavoritesScreen() { val lib by Library.data.collectAsState(); SongListScreen("Favorites", lib.song, "Belum ada favorit", "Tandai lagu lewat menu tiga titik atau ikon hati di pemutar.") }

@Composable
fun RecentScreen() { val lib by Library.data.collectAsState(); SongListScreen("Recently Played", lib.recent, "Belum ada riwayat", "Lagu yang Anda putar muncul di sini.") }

@Composable
fun MineScreen(id: String) {
    val a = LocalActions.current
    val lib by Library.data.collectAsState()
    val p = lib.custom.firstOrNull { it.id == id }
    if (p == null) { PageHead("Playlist tidak ditemukan"); return }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = bottomPad()) {
        item { PageHead(p.name, "${p.tracks.size} lagu") }
        item {
            Row(Modifier.padding(horizontal = PadX), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                if (p.tracks.isNotEmpty()) LyButton("Putar", icon = Ico.Play) { a.playList(p.tracks, 0) }
                LyButton("Ganti nama", ghost = true) { a.askName("Ganti nama", "Simpan nama", p.name) { Library.renamePlaylist(p.id, it) } }
                LyButton("Hapus", ghost = true) {
                    a.confirm("Hapus playlist?", "“${p.name}” akan dihapus dari akunmu.", "Hapus playlist") { Library.deletePlaylist(p.id); a.back() }
                }
            }
            Spacer(Modifier.height(12.dp))
        }
        if (p.tracks.isEmpty()) item { StateBox("Playlist masih kosong", "Cari lagu, buka menu tiga titik, lalu pilih “Tambah ke playlist”.", "Cari lagu") { a.openSearch() } }
        else item { TrackList(p.tracks, playlistId = p.id) }
    }
}

// ---------- Diagnostik ----------
@Composable
fun DiagnosticsScreen() {
    val a = LocalActions.current
    val scope = rememberCoroutineScope()
    val clip = LocalClipboardManager.current
    var ep by remember { mutableStateOf("search") }
    var entity by remember { mutableStateOf("song") }
    var value by remember { mutableStateOf("the weeknd") }
    var output by remember { mutableStateOf("Belum ada respons.") }
    var busy by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = LocalBottomInset.current + 24.dp)) {
        PageHead("Diagnostik API", "Lihat JSON asli dari server. Salin hasilnya bila ada data yang tidak tampil.")
        val playCalls by id.lyytzy.music.player.Player.playDuringCallsFlow.collectAsState()
        Row(Modifier.fillMaxWidth().padding(horizontal = PadX).padding(bottom = 16.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Tetap putar saat telepon", fontWeight = FontWeight.Medium)
                Text("Abaikan audio focus: lagu tetap bunyi di atas suara telepon.", color = Text2, fontSize = 13.sp)
            }
            Switch(playCalls, { id.lyytzy.music.player.Player.setPlayDuringCalls(it) })
        }
        Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = PadX), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("search", "song", "album", "artist", "playlist").forEach { Chip(it, it == ep) { ep = it } }
        }
        if (ep == "search") Row(Modifier.horizontalScroll(rememberScrollState()).padding(16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("song", "album", "artist", "playlist").forEach { Chip("entity: $it", it == entity) { entity = it } }
        }
        OutlinedTextField(
            value, { value = it }, Modifier.fillMaxWidth().padding(horizontal = PadX), singleLine = true,
            label = { Text("Kata kunci atau ID") },
        )
        Row(Modifier.padding(16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            LyButton("Ambil respons", enabled = !busy && value.isNotBlank(), onClick = {
                busy = true; output = "Memuat…"
                scope.launch {
                    output = try { Api.inspect(ep, value.trim(), entity).let { (base, json) -> "$base\n\n$json" } }
                    catch (e: kotlinx.coroutines.CancellationException) { throw e }
                    catch (e: Exception) { e.message ?: "Gagal" }
                    busy = false
                }
            })
            LyButton("Salin", ghost = true) { clip.setText(AnnotatedString(output)); a.toast("JSON disalin") }
        }
        val lastErr by id.lyytzy.music.player.Player.lastError.collectAsState()
        if (lastErr.isNotEmpty()) {
            Text("Galat pemutaran terakhir", Modifier.padding(horizontal = PadX), fontWeight = FontWeight.SemiBold)
            SelectionContainer {
                Text(
                    lastErr, Modifier.padding(16.dp).fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(Surface1).padding(12.dp),
                    fontFamily = FontFamily.Monospace, fontSize = 12.sp, color = Text2,
                )
            }
            LyButton("Salin galat", Modifier.padding(horizontal = PadX), ghost = true) { clip.setText(AnnotatedString(lastErr)); a.toast("Galat disalin") }
            Spacer(Modifier.height(16.dp))
        }
        SelectionContainer {
            Text(
                output, Modifier.padding(horizontal = PadX).fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(Surface1).padding(12.dp),
                fontFamily = FontFamily.Monospace, fontSize = 12.sp, color = Text2,
            )
        }
    }
}
