package id.lyytzy.music.ui

import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import id.lyytzy.music.data.Item
import id.lyytzy.music.data.Library
import id.lyytzy.music.player.Player
import kotlinx.coroutines.launch

private class MenuTarget(val item: Item, val playlistId: String?)
private class NameReq(val title: String, val label: String, val initial: String, val done: (String) -> Unit)
private class ConfirmReq(val title: String, val message: String, val label: String, val run: () -> Unit)

private data class NavTab(val route: String, val match: String, val label: String, val icon: ImageVector)

@Composable
fun App() {
    val ctx = LocalContext.current
    val nav = rememberNavController()
    val snack = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val ps by Player.state.collectAsState()

    var showNP by remember { mutableStateOf(false) }
    var showQueue by remember { mutableStateOf(false) }
    var showLyrics by remember { mutableStateOf(false) }
    var menu by remember { mutableStateOf<MenuTarget?>(null) }
    var pickFor by remember { mutableStateOf<Item?>(null) }
    var nameReq by remember { mutableStateOf<NameReq?>(null) }
    var confirmReq by remember { mutableStateOf<ConfirmReq?>(null) }

    fun toast(msg: String) { scope.launch { snack.currentSnackbarData?.dismiss(); snack.showSnackbar(msg) } }
    LaunchedEffect(Unit) { Player.toasts.collect { toast(it) } }

    fun go(route: String) {
        showNP = false
        nav.navigate(route) { launchSingleTop = true }
    }

    val actions = remember {
        Actions(
            navigate = { go(it) },
            back = { nav.popBackStack() },
            playList = { list, i -> Player.playList(list, i); showNP = true },
            openItem = { i ->
                if (i.type == "song") { Player.playList(listOf(i), 0); showNP = true } else go(Routes.detail(i))
            },
            menu = { i, pl -> menu = MenuTarget(i, pl) },
            toast = { toast(it) },
            askName = { t, l, init, done -> nameReq = NameReq(t, l, init, done) },
            confirm = { t, m, l, run -> confirmReq = ConfirmReq(t, m, l, run) },
            share = { i ->
                if (i.link.isEmpty()) toast("Tautan untuk item ini tidak tersedia.")
                else ctx.startActivity(
                    Intent.createChooser(
                        Intent(Intent.ACTION_SEND).setType("text/plain")
                            .putExtra(Intent.EXTRA_SUBJECT, i.title)
                            .putExtra(Intent.EXTRA_TEXT, "${i.title}${if (i.artist.isNotEmpty()) " — ${i.artist}" else ""}\n${i.link}"),
                        "Bagikan",
                    ),
                )
            },
            openSearch = { go("search") },
        )
    }

    val tabs = remember {
        listOf(
            NavTab("home", "home", "Home", Icons.Rounded.Home),
            NavTab("explore/Pop", "explore", "Explore", Icons.Rounded.Explore),
            NavTab("search", "search", "Search", Icons.Rounded.Search),
            NavTab("library/playlists", "library", "Library", Icons.Rounded.LibraryMusic),
        )
    }
    val entry by nav.currentBackStackEntryAsState()
    val route = entry?.destination?.route.orEmpty()
    val selected = when {
        route.startsWith("favorites") || route.startsWith("recent") || route.startsWith("mine") -> "library"
        else -> tabs.firstOrNull { route.startsWith(it.match) }?.match
    }

    BackHandler(showNP) { showNP = false }

    CompositionLocalProvider(LocalActions provides actions, LocalContentColor provides Color.White) {
        Box(Modifier.fillMaxSize().background(Bg)) {
            Scaffold(
                containerColor = Bg,
                snackbarHost = { SnackbarHost(snack, Modifier.padding(bottom = if (ps.current != null) 72.dp else 0.dp)) },
                topBar = {
                    val sub = route.startsWith("detail") || route.startsWith("mine") || route in setOf("discover", "albums", "artists", "playlists", "favorites", "recent", "diagnostik")
                    if (sub) TopAppBar(
                        title = {},
                        navigationIcon = { IconButton(onClick = { nav.popBackStack() }) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Kembali") } },
                        colors = TopAppBarDefaults.topAppBarColors(containerColor = Bg),
                    )
                },
                bottomBar = {
                    Column(Modifier.background(Bg)) {
                        MiniPlayer { showNP = true }
                        NavigationBar(containerColor = Surface1) {
                            tabs.forEach { t ->
                                NavigationBarItem(
                                    selected = selected == t.match,
                                    onClick = {
                                        nav.navigate(t.route) {
                                            popUpTo("home") { saveState = true }
                                            launchSingleTop = true; restoreState = true
                                        }
                                    },
                                    icon = { Icon(t.icon, t.label) }, label = { Text(t.label) },
                                    colors = NavigationBarItemDefaults.colors(
                                        selectedIconColor = Color(0xFF0A0A0A), selectedTextColor = Color.White,
                                        indicatorColor = Color.White, unselectedIconColor = Text2, unselectedTextColor = Text2,
                                    ),
                                )
                            }
                        }
                    }
                },
            ) { pad ->
                NavHost(nav, startDestination = "home", modifier = Modifier.padding(pad)) {
                    composable("home") { HomeScreen() }
                    composable("explore/{mood}", listOf(navArgument("mood") { type = NavType.StringType })) {
                        ExploreScreen(it.arguments?.getString("mood") ?: "Pop")
                    }
                    composable("discover") { DiscoverScreen() }
                    composable("albums") { CollectionScreen("Albums", "album", listOf("taylor swift", "pop")) }
                    composable("artists") { CollectionScreen("Artists", "artist", listOf("coldplay", "indonesia")) }
                    composable("playlists") { CollectionScreen("Playlists", "playlist", listOf("chill", "workout")) }
                    composable("library/{tab}") { LibraryScreen(it.arguments?.getString("tab") ?: "playlists") }
                    composable("favorites") { FavoritesScreen() }
                    composable("recent") { RecentScreen() }
                    composable("mine/{id}") { MineScreen(it.arguments?.getString("id").orEmpty()) }
                    composable("detail/{type}/{id}") {
                        DetailScreen(it.arguments?.getString("type").orEmpty(), it.arguments?.getString("id").orEmpty())
                    }
                    composable("search") { SearchScreen() }
                    composable("diagnostik") { DiagnosticsScreen() }
                }
            }

            AnimatedVisibility(
                showNP && ps.current != null, Modifier.fillMaxSize(),
                enter = slideInVertically { it }, exit = slideOutVertically { it },
            ) {
                NowPlaying(onClose = { showNP = false }, onQueue = { showQueue = true }, onLyrics = { showLyrics = true })
            }
            // Snackbar harus terlihat di atas layar Sedang Diputar.
            if (showNP) SnackbarHost(snack, Modifier.align(Alignment.BottomCenter).navigationBarsPadding())
        }

        if (showQueue) QueueSheet { showQueue = false }
        if (showLyrics) LyricsSheet { showLyrics = false }
        menu?.let { m -> ItemMenu(m, { menu = null }, { pickFor = it }, ::toast) }
        pickFor?.let { song ->
            AddToPlaylistDialog(song, { pickFor = null }, ::toast) { pickFor = null; nameReq = NameReq("Playlist baru", "Buat dan tambahkan", "") { n ->
                Library.addTo(Library.createPlaylist(n).id, song); toast("Ditambahkan ke $n")
            } }
        }
        nameReq?.let { r -> NameDialog(r) { nameReq = null } }
        confirmReq?.let { r ->
            AlertDialog(
                onDismissRequest = { confirmReq = null },
                title = { Text(r.title) }, text = { Text(r.message) },
                confirmButton = { TextButton(onClick = { r.run(); confirmReq = null }) { Text(r.label) } },
                dismissButton = { TextButton(onClick = { confirmReq = null }) { Text("Batal") } },
            )
        }
    }
}

@Composable
private fun MenuRow(icon: ImageVector, label: String, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 24.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) { Icon(icon, null, tint = Text2); Spacer(Modifier.width(16.dp)); Text(label) }
}

@Composable
private fun ItemMenu(m: MenuTarget, dismiss: () -> Unit, addToPlaylist: (Item) -> Unit, toast: (String) -> Unit) {
    val a = LocalActions.current
    val i = m.item
    val lib by Library.data.collectAsState()
    val on = lib.listOf(i.type).any { it.key == i.key }
    ModalBottomSheet(onDismissRequest = dismiss, containerColor = Color(0xFF161616)) {
        Column(Modifier.padding(bottom = 24.dp)) {
            Text(i.title, Modifier.padding(horizontal = 24.dp, vertical = 8.dp), maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.titleMedium)
            fun act(f: () -> Unit): () -> Unit = { dismiss(); f() }
            if (i.type == "song") {
                MenuRow(Icons.Rounded.PlayArrow, "Putar sekarang", act { a.playList(listOf(i), 0) })
                MenuRow(Icons.Rounded.SkipNext, "Putar berikutnya", act { Player.enqueue(i, true) })
                MenuRow(Icons.AutoMirrored.Rounded.QueueMusic, "Tambah ke antrean", act { Player.enqueue(i, false) })
                MenuRow(Icons.AutoMirrored.Rounded.PlaylistAdd, "Tambah ke playlist", act { addToPlaylist(i) })
                if (i.id.isNotEmpty()) MenuRow(Icons.Rounded.Info, "Detail lagu", act { a.navigate(Routes.detail("song", i.id)) })
                if (i.albumId.isNotEmpty()) MenuRow(Icons.Rounded.Album, "Buka album", act { a.navigate(Routes.detail("album", i.albumId)) })
            } else if (i.id.isNotEmpty()) MenuRow(Icons.Rounded.OpenInNew, "Buka halaman", act { a.navigate(Routes.detail(i)) })
            if (i.artistId.isNotEmpty()) MenuRow(Icons.Rounded.Person, "Buka artis", act { a.navigate(Routes.detail("artist", i.artistId)) })
            MenuRow(
                if (on) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                if (i.type == "song") (if (on) "Hapus dari favorit" else "Tambah ke favorit") else (if (on) "Hapus dari Library" else "Simpan ke Library"),
                act { toast(if (Library.toggle(i)) "Disimpan" else "Dihapus") },
            )
            if (m.playlistId != null) MenuRow(Icons.Rounded.Close, "Hapus dari playlist ini", act { Library.removeFrom(m.playlistId, i.key) })
            if (i.link.isNotEmpty()) MenuRow(Icons.Rounded.Share, "Bagikan", act { a.share(i) })
        }
    }
}

@Composable
private fun AddToPlaylistDialog(song: Item, dismiss: () -> Unit, toast: (String) -> Unit, onNew: () -> Unit) {
    val lib by Library.data.collectAsState()
    AlertDialog(
        onDismissRequest = dismiss,
        title = { Text("Tambah ke playlist") },
        text = {
            if (lib.custom.isEmpty()) Text("Belum ada playlist.")
            else LazyColumn(Modifier.heightIn(max = 320.dp)) {
                items(lib.custom) { p ->
                    Text(
                        p.name, Modifier.fillMaxWidth().clickable {
                            toast(if (Library.addTo(p.id, song)) "Ditambahkan ke playlist" else "Lagu sudah ada di playlist"); dismiss()
                        }.padding(vertical = 14.dp),
                    )
                }
            }
        },
        confirmButton = { TextButton(onClick = onNew) { Text("Playlist baru") } },
        dismissButton = { TextButton(onClick = dismiss) { Text("Batal") } },
    )
}

@Composable
private fun NameDialog(r: NameReq, dismiss: () -> Unit) {
    var text by remember { mutableStateOf(r.initial) }
    AlertDialog(
        onDismissRequest = dismiss,
        title = { Text(r.title) },
        text = {
            OutlinedTextField(text, { if (it.length <= 60) text = it }, singleLine = true, label = { Text("Nama playlist") })
        },
        confirmButton = { TextButton(enabled = text.isNotBlank(), onClick = { r.done(text.trim()); dismiss() }) { Text(r.label) } },
        dismissButton = { TextButton(onClick = dismiss) { Text("Batal") } },
    )
}
