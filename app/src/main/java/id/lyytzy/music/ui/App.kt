package com.januplatforms.noctera.ui

import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.border
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.sp
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.core.view.WindowCompat
import android.app.Activity
import android.content.ContextWrapper
import kotlin.math.abs
import com.januplatforms.noctera.R
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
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
import com.januplatforms.noctera.data.Item
import com.januplatforms.noctera.data.Library
import com.januplatforms.noctera.player.Player
import kotlinx.coroutines.launch

private class MenuTarget(val item: Item, val playlistId: String?)
private class NameReq(val title: String, val label: String, val initial: String, val done: (String) -> Unit)
private class ConfirmReq(val title: String, val message: String, val label: String, val run: () -> Unit)

private data class NavTab(val route: String, val match: String, val label: String, val icon: ImageVector)

/** Pintu masuk aplikasi: daftar/masuk dulu, baru layar utama. */
@Composable
fun App() = AuthRoot { MainApp() }

@Composable
private fun MainApp() {
    val ctx = LocalContext.current
    val nav = rememberNavController()
    val scope = rememberCoroutineScope()
    var toastText by remember { mutableStateOf("") }
    var toastOn by remember { mutableStateOf(false) }
    var toastJob by remember { mutableStateOf<Job?>(null) }
    val ps by Player.state.collectAsState()

    var showNP by remember { mutableStateOf(false) }
    var showQueue by remember { mutableStateOf(false) }
    var showLyrics by remember { mutableStateOf(false) }
    var menu by remember { mutableStateOf<MenuTarget?>(null) }
    var pickFor by remember { mutableStateOf<Item?>(null) }
    var nameReq by remember { mutableStateOf<NameReq?>(null) }
    var confirmReq by remember { mutableStateOf<ConfirmReq?>(null) }

    fun toast(msg: String) {
        toastText = msg; toastOn = true
        toastJob?.cancel()
        toastJob = scope.launch { delay(2800); toastOn = false }
    }
    LaunchedEffect(Unit) { Player.toasts.collect { toast(it) } }

    fun go(route: String) {
        showNP = false
        StaggerSeen.keys.clear()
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
            NavTab("home", "home", "Home", Ico.Home),
            NavTab("explore/Pop", "explore", "Explore", Ico.Explore),
            NavTab("search", "search", "Search", Ico.Search),
            NavTab("library/playlists", "library", "Library", Ico.Library),
        )
    }
    val entry by nav.currentBackStackEntryAsState()
    val route = entry?.destination?.route.orEmpty()
    val selected = when {
        route.startsWith("favorites") || route.startsWith("recent") || route.startsWith("mine") -> "library"
        else -> tabs.firstOrNull { route.startsWith(it.match) }?.match
    }

    BackHandler(showNP) { showNP = false }
    BackHandler(showLyrics) { showLyrics = false }

    // Ikon status bar mengikuti tema; di atas layar pemutar (selalu gelap) tetap putih.
    val lightTheme = Pal.light
    val overDark = (showNP || showLyrics) && ps.current != null
    SideEffect {
        var c = ctx
        while (c is ContextWrapper && c !is Activity) c = c.baseContext
        val w = (c as? Activity)?.window ?: return@SideEffect
        val ctl = WindowCompat.getInsetsController(w, w.decorView)
        ctl.isAppearanceLightStatusBars = lightTheme && !overDark
        ctl.isAppearanceLightNavigationBars = lightTheme && !overDark
    }

    val density = LocalDensity.current
    val reduceMotion by com.januplatforms.noctera.data.Settings.reduceMotion.collectAsState()
    var barsHeight by remember { mutableStateOf(0.dp) }
    // Bar nav menyusut saat daftar digulir ke bawah, melebar lagi saat digulir ke atas.
    var scrollCollapsed by remember { mutableStateOf(false) }
    val scrollConn = remember {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (abs(available.y) > abs(available.x)) {
                    if (available.y < -6f) scrollCollapsed = true
                    else if (available.y > 6f) scrollCollapsed = false
                }
                return Offset.Zero
            }
        }
    }
    LaunchedEffect(selected) { scrollCollapsed = false }
    val subPage = route.startsWith("detail") || route.startsWith("mine") || route.startsWith("settings") || route in setOf("profile", "discover", "albums", "artists", "playlists", "favorites", "recent", "diagnostik")

    CompositionLocalProvider(LocalActions provides actions, LocalContentColor provides Fg, LocalBottomInset provides barsHeight) {
        Box(Modifier.fillMaxSize().ambient()) {
            Column(Modifier.fillMaxSize().statusBarsPadding()) {
                TopBar(showBack = subPage, showSearch = !route.startsWith("search"), onBack = { nav.popBackStack() }, onHome = { go("home") }, onSearch = { go("search") }, onProfile = { go("profile") })
                NavHost(
                    nav, startDestination = "home", modifier = Modifier.weight(1f).nestedScroll(scrollConn),
                    enterTransition = {
                        when {
                            reduceMotion -> fadeIn(tween(0))
                            isSettingsChild(targetState.destination.route) ->
                                slideInHorizontally(spring(dampingRatio = .85f, stiffness = Spring.StiffnessMediumLow)) { it / 5 } + fadeIn(tween(220))
                            else -> fadeIn(tween(300)) + slideInVertically(tween(300)) { with(density) { 10.dp.roundToPx() } }
                        }
                    },
                    exitTransition = {
                        when {
                            reduceMotion -> fadeOut(tween(0))
                            isSettingsChild(targetState.destination.route) -> slideOutHorizontally(tween(260)) { -it / 8 } + fadeOut(tween(180))
                            else -> fadeOut(tween(150))
                        }
                    },
                    popEnterTransition = {
                        when {
                            reduceMotion -> fadeIn(tween(0))
                            isSettingsChild(initialState.destination.route) ->
                                slideInHorizontally(spring(dampingRatio = .85f, stiffness = Spring.StiffnessMediumLow)) { -it / 8 } + fadeIn(tween(220))
                            else -> fadeIn(tween(300)) + slideInVertically(tween(300)) { with(density) { 10.dp.roundToPx() } }
                        }
                    },
                    popExitTransition = {
                        when {
                            reduceMotion -> fadeOut(tween(0))
                            isSettingsChild(initialState.destination.route) -> slideOutHorizontally(tween(240)) { it / 5 } + fadeOut(tween(180))
                            else -> fadeOut(tween(150))
                        }
                    },
                ) {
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
                    composable("profile") { ProfileScreen() }
                    composable("settings") { SettingsScreen(null) }
                    composable("settings/{section}") { SettingsScreen(it.arguments?.getString("section")) }
                }
            }

            // Mini player + tab bar melayang (kaca), seperti di web.
            Column(
                Modifier.align(Alignment.BottomCenter).fillMaxWidth().navigationBarsPadding().padding(horizontal = 10.dp).padding(bottom = 8.dp)
                    .onSizeChanged { barsHeight = with(density) { it.height.toDp() } },
            ) {
                MiniPlayer { showNP = true }
<<<<<<< HEAD
=======
<<<<<<< HEAD
                TabBar(tabs, selected, collapsed = selected == null) { t ->
                    StaggerSeen.keys.clear()
                    nav.navigate(t.route) {
                        popUpTo("home") { saveState = true }
                        launchSingleTop = true; restoreState = true
=======
>>>>>>> 92e7f02 (Tambah profil dan tema)
                // Di halaman non-tab (profil, detail, pengaturan, dst.) bar nav hilang sepenuhnya.
                AnimatedVisibility(
                    selected != null || route.isEmpty(),
                    enter = slideInVertically(tween(420)) { it } + fadeIn(tween(420)),
                    exit = slideOutVertically(tween(420)) { it } + fadeOut(tween(300)),
                ) {
                    TabBar(tabs, selected, collapsed = scrollCollapsed) { t ->
                        if (scrollCollapsed) {
                            scrollCollapsed = false
                            if (t.match == selected) return@TabBar   // cukup melebarkan bar
                        }
                        StaggerSeen.keys.clear()
                        nav.navigate(t.route) {
                            popUpTo("home") { saveState = true }
                            launchSingleTop = true; restoreState = true
                        }
<<<<<<< HEAD
=======
>>>>>>> d114f41 (tema)
>>>>>>> 92e7f02 (Tambah profil dan tema)
                    }
                }
            }

            AnimatedVisibility(
                showNP && ps.current != null, Modifier.fillMaxSize(),
                enter = slideInVertically(spring(dampingRatio = .85f, stiffness = Spring.StiffnessMediumLow)) { it } + fadeIn(tween(200)),
                exit = slideOutVertically(tween(280)) { it } + fadeOut(tween(220)),
            ) {
                CompositionLocalProvider(LocalContentColor provides Color.White) {
                    NowPlaying(onClose = { showNP = false }, onQueue = { showQueue = true }, onLyrics = { showLyrics = true })
                }
            }

            AnimatedVisibility(
                showLyrics && ps.current != null, Modifier.fillMaxSize(),
                enter = slideInVertically(spring(dampingRatio = .85f, stiffness = Spring.StiffnessMediumLow)) { it } + fadeIn(tween(200)),
                exit = slideOutVertically(tween(280)) { it } + fadeOut(tween(220)),
            ) { CompositionLocalProvider(LocalContentColor provides Color.White) { LyricsScreen(onClose = { showLyrics = false }) } }

            // Toast pil terang di atas, turun dengan pegas (.toast di web).
            AnimatedVisibility(
                toastOn, Modifier.align(Alignment.TopCenter).statusBarsPadding().padding(top = 16.dp, start = 16.dp, end = 16.dp),
                enter = slideInVertically(spring(dampingRatio = .6f, stiffness = Spring.StiffnessMediumLow)) { -it * 2 } + scaleIn(initialScale = .9f) + fadeIn(),
                exit = slideOutVertically(tween(250)) { -it * 2 } + fadeOut(tween(200)),
            ) {
                Text(
                    toastText, color = Ink, fontWeight = FontWeight.Medium, fontSize = 14.sp, textAlign = TextAlign.Center,
                    modifier = Modifier.clip(RoundedCornerShape(99.dp)).background(Fg.copy(alpha = .95f)).padding(horizontal = 20.dp, vertical = 11.dp),
                )
            }
            Splash()
        }

        if (showQueue) QueueSheet { showQueue = false }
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

/** Splash animasi saat aplikasi dibuka: logo memantul masuk, cincin berdenyut, nama muncul lalu layar memudar. */
private object SplashState { var done = false }

@Composable
private fun Splash() {
    var visible by remember { mutableStateOf(!SplashState.done) }
    LaunchedEffect(Unit) {
        if (SplashState.done) return@LaunchedEffect
        delay(1900)
        SplashState.done = true
        visible = false
    }
    AnimatedVisibility(visible, Modifier.fillMaxSize(), exit = fadeOut(tween(500)) + scaleOut(tween(500), targetScale = 1.08f)) {
        val logo = remember { androidx.compose.animation.core.Animatable(0f) }
        val text = remember { androidx.compose.animation.core.Animatable(0f) }
        LaunchedEffect(Unit) {
            logo.animateTo(1f, spring(dampingRatio = .5f, stiffness = Spring.StiffnessLow))
        }
        LaunchedEffect(Unit) { delay(450); text.animateTo(1f, tween(700)) }
        val pulse = androidx.compose.animation.core.rememberInfiniteTransition(label = "splashPulse")
        val ring by pulse.animateFloat(0f, 1f, androidx.compose.animation.core.infiniteRepeatable(tween(1400)), label = "ring")
        Box(Modifier.fillMaxSize().background(Bg).ambient(), contentAlignment = Alignment.Center) {
            Box(contentAlignment = Alignment.Center) {
                Box(
                    Modifier.size(150.dp).graphicsLayer { val k = .75f + .6f * ring; scaleX = k; scaleY = k; alpha = (1f - ring) * .35f * logo.value }
                        .border(2.dp, Fg, CircleShape),
                )
                Image(
                    painterResource(R.drawable.ic_logo), null,
                    Modifier.size(112.dp).graphicsLayer { val k = .5f + .5f * logo.value; scaleX = k; scaleY = k; alpha = logo.value.coerceIn(0f, 1f); rotationZ = (1f - logo.value) * -25f },
                )
            }
            Column(
                Modifier.align(Alignment.Center).padding(top = 230.dp).graphicsLayer { alpha = text.value; translationY = (1f - text.value) * 24.dp.toPx() },
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text("LYYT’ZY", fontSize = 30.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = (2 + 4 * (1f - text.value)).sp)
                Text("Music", fontSize = 15.sp, fontWeight = FontWeight.Light, color = Text2, letterSpacing = 4.sp)
            }
        }
    }
}

val LocalBottomInset = compositionLocalOf { 0.dp }

/** Padding bawah daftar: ruang untuk mini player dan tab bar yang melayang. */
private fun isSettingsChild(route: String?) = route?.startsWith("settings/") == true

@Composable
fun bottomPad(extra: androidx.compose.ui.unit.Dp = 24.dp) = PaddingValues(bottom = LocalBottomInset.current + extra)

@Composable
fun bottomInset(extra: androidx.compose.ui.unit.Dp = 24.dp) = LocalBottomInset.current + extra

@Composable
private fun TopBar(showBack: Boolean, showSearch: Boolean, onBack: () -> Unit, onHome: () -> Unit, onSearch: () -> Unit, onProfile: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().background(Brush.verticalGradient(.2f to Bg, 1f to Color.Transparent)).padding(horizontal = PadX).padding(top = 14.dp, bottom = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (showBack) IconBtn(Ico.Back, "Kembali", Modifier.padding(end = 4.dp), onClick = onBack)
        Row(Modifier.weight(1f).pressable(.97f, .97f, onClick = onHome), verticalAlignment = Alignment.CenterVertically) {
            Image(painterResource(R.drawable.ic_logo), null, Modifier.size(40.dp))
            Spacer(Modifier.width(10.dp))
            Column {
                Text("LYYT’ZY", fontSize = 18.sp, fontWeight = FontWeight.ExtraBold, lineHeight = 19.sp)
                Text("Music", fontSize = 13.sp, fontWeight = FontWeight.Light, color = Text2, lineHeight = 13.sp)
            }
        }
        if (showSearch) Box(
            Modifier.size(44.dp).liquid(CircleShape).pressable(.9f, .9f, onClick = onSearch),
            contentAlignment = Alignment.Center,
        ) { Icon(Ico.Search, "Cari", Modifier.size(20.dp), tint = Text2) }
        Spacer(Modifier.width(8.dp))
        UserAvatar(44.dp, Modifier.pressable(.9f, .9f, onClick = onProfile))
    }
}

/**
<<<<<<< HEAD
=======
<<<<<<< HEAD
 * Tab bar kaca dengan pil indikator yang meluncur memakai pegas (.tabbar + .nav__pill).
 * Di halaman non-tab ([collapsed]) bar menyusut dari kanan ke kiri menjadi bulatan berisi tombol Home;
 * sel Home tetap di tempat, hanya sisi kanan yang menyusut dengan pegas lentur.
=======
>>>>>>> 92e7f02 (Tambah profil dan tema)
 * Tab bar kaca berbentuk kapsul dengan pil indikator yang meluncur memakai pegas.
 * Saat [collapsed] bar menyusut pelan dari kanan ke kiri menjadi bulatan berisi tombol Home;
 * sel Home tidak bergerak, hanya sisi kanan yang menyusut dengan pegas lentur.
 * Keempat sel sama lebar dan jaraknya sama (kiri/kanan = padding, antar-sel = rata).
<<<<<<< HEAD
=======
>>>>>>> d114f41 (tema)
>>>>>>> 92e7f02 (Tambah profil dan tema)
 */
@Composable
private fun TabBar(tabs: List<NavTab>, selected: String?, collapsed: Boolean, onSelect: (NavTab) -> Unit) {
    val idx = tabs.indexOfFirst { it.match == selected }
<<<<<<< HEAD
    // 1 = penuh, 0 = bulatan. Pegas lembut & pelan, sedikit memantul supaya terasa lentur.
=======
<<<<<<< HEAD
    // 1 = penuh, 0 = bulatan. Pegas sedikit memantul supaya terasa lentur.
>>>>>>> 92e7f02 (Tambah profil dan tema)
    val p by animateFloatAsState(
        if (collapsed) 0f else 1f,
        spring(dampingRatio = .75f, stiffness = 70f), label = "barP",
    )
<<<<<<< HEAD
    val cellW = 54.dp
=======
    val homeW = 52.dp
=======
    // 1 = penuh, 0 = bulatan. Pegas lembut & pelan, sedikit memantul supaya terasa lentur.
    val p by animateFloatAsState(
        if (collapsed) 0f else 1f,
        spring(dampingRatio = .75f, stiffness = 70f), label = "barP",
    )
    val cellW = 54.dp
>>>>>>> d114f41 (tema)
>>>>>>> 92e7f02 (Tambah profil dan tema)
    val cellH = 52.dp
    val pad = 5.dp
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val fullW = maxWidth
<<<<<<< HEAD
        val circleW = cellW + pad * 2
=======
<<<<<<< HEAD
        val circleW = homeW + pad * 2
>>>>>>> 92e7f02 (Tambah profil dan tema)
        val barW = (circleW + (fullW - circleW) * p).coerceIn(circleW - 6.dp, fullW)
        val shape = RoundedCornerShape(50)
        // Lebar isi selalu penuh; bar hanya "jendela" yang memotong dari kanan.
        val innerW = fullW - pad * 2
<<<<<<< HEAD
        val step = (innerW - cellW) / (tabs.size - 1)
        fun cellX(i: Int) = step * i
=======
        val otherW = (innerW - homeW) / (tabs.size - 1)
        fun cellX(i: Int) = if (i <= 0) 0.dp else homeW + otherW * (i - 1)
        fun cellW(i: Int) = if (i == 0) homeW else otherW
=======
        val circleW = cellW + pad * 2
        val barW = (circleW + (fullW - circleW) * p).coerceIn(circleW - 6.dp, fullW)
        val shape = RoundedCornerShape(50)
        // Lebar isi selalu penuh; bar hanya "jendela" yang memotong dari kanan.
        val innerW = fullW - pad * 2
        val step = (innerW - cellW) / (tabs.size - 1)
        fun cellX(i: Int) = step * i
>>>>>>> d114f41 (tema)
>>>>>>> 92e7f02 (Tambah profil dan tema)

        Box(Modifier.width(barW).liquid(shape)) {
            Box(Modifier.padding(pad).wrapContentWidth(Alignment.Start, unbounded = true).width(innerW).height(cellH)) {
                val spec = spring<androidx.compose.ui.unit.Dp>(dampingRatio = .62f, stiffness = Spring.StiffnessMediumLow)
                val x by animateDpAsState(cellX(idx.coerceAtLeast(0)), spec, label = "pill")
<<<<<<< HEAD
=======
<<<<<<< HEAD
                val w by animateDpAsState(cellW(idx.coerceAtLeast(0)), spec, label = "pillW")
>>>>>>> 92e7f02 (Tambah profil dan tema)
                val alpha by animateFloatAsState(if (idx >= 0) 1f else 0f, label = "pillA")
                Box(
                    Modifier.offset(x = x).width(cellW).height(cellH).graphicsLayer { this.alpha = alpha }
                        .clip(RoundedCornerShape(50))
                        .background(Brush.linearGradient(listOf(hl(.17f), hl(.05f)), start = Offset.Zero, end = Offset.Infinite)),
                )
                tabs.forEachIndexed { n, t ->
<<<<<<< HEAD
                    val color by animateColorAsState(if (n == idx) Fg else Text2, label = "tabC")
=======
                    val color by animateColorAsState(if (n == idx) Color.White else Text2, label = "tabC")
=======
                val alpha by animateFloatAsState(if (idx >= 0) 1f else 0f, label = "pillA")
                Box(
                    Modifier.offset(x = x).width(cellW).height(cellH).graphicsLayer { this.alpha = alpha }
                        .clip(RoundedCornerShape(50))
                        .background(Brush.linearGradient(listOf(hl(.17f), hl(.05f)), start = Offset.Zero, end = Offset.Infinite)),
                )
                tabs.forEachIndexed { n, t ->
                    val color by animateColorAsState(if (n == idx) Fg else Text2, label = "tabC")
>>>>>>> d114f41 (tema)
>>>>>>> 92e7f02 (Tambah profil dan tema)
                    // Sel Home selalu aktif; sel lain hanya bisa diketuk saat bar terbuka.
                    val canTap = n == 0 || !collapsed
                    // Label Home memudar & menutup saat bulat, supaya ikon tepat di tengah.
                    val labelP = if (n == 0) p.coerceIn(0f, 1f) else 1f
                    Column(
<<<<<<< HEAD
                        Modifier.offset(x = cellX(n)).width(cellW).height(cellH)
=======
<<<<<<< HEAD
                        Modifier.offset(x = cellX(n)).width(cellW(n)).height(cellH)
=======
                        Modifier.offset(x = cellX(n)).width(cellW).height(cellH)
>>>>>>> d114f41 (tema)
>>>>>>> 92e7f02 (Tambah profil dan tema)
                            .graphicsLayer { if (n != 0) this.alpha = p.coerceIn(0f, 1f) }
                            .pressable(.9f, .9f, enabled = canTap) { onSelect(t) },
                        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
                    ) {
                        Icon(t.icon, t.label, Modifier.size(20.dp), tint = color)
                        Box(Modifier.height((15 * labelP).dp).graphicsLayer { this.alpha = labelP }, contentAlignment = Alignment.TopCenter) {
                            Text(
                                t.label, fontSize = 11.sp, color = color, maxLines = 1, softWrap = false,
                                modifier = Modifier.wrapContentHeight(align = Alignment.Top, unbounded = true).padding(top = 2.dp),
                            )
                        }
                    }
                }
            }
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
    ModalBottomSheet(onDismissRequest = dismiss, containerColor = Surface1, contentColor = Fg) {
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
