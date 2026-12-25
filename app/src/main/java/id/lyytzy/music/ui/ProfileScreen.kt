package com.januplatforms.noctera.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateIntAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.januplatforms.noctera.data.Auth
import com.januplatforms.noctera.data.AvatarImage
import com.januplatforms.noctera.data.Library
import com.januplatforms.noctera.data.Settings
import com.januplatforms.noctera.data.Sync
import com.januplatforms.noctera.player.Player
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Aksi foto profil yang dipakai halaman Profil dan Pengaturan â†’ Akun. */
class AvatarActions(val busy: Boolean, val pick: () -> Unit, val remove: () -> Unit)

@Composable
fun rememberAvatarActions(): AvatarActions {
    val a = LocalActions.current
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }

    fun run(failMsg: String, okMsg: String, block: suspend () -> Unit) {
        if (busy) return
        busy = true
        scope.launch {
            try {
                block(); a.toast(okMsg)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                a.toast(e.message ?: failMsg)
            } finally {
                busy = false
            }
        }
    }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) run("Gagal menyimpan foto.", "Foto profil diperbarui") {
            val bytes = withContext(Dispatchers.IO) { AvatarImage.prepare(ctx, uri) } ?: error("Gambar tidak bisa dibaca, coba foto lain.")
            Auth.uploadAvatar(bytes)
        }
    }
    return AvatarActions(
        busy,
        pick = { if (!busy) picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
        remove = { run("Gagal menghapus foto.", "Foto profil dihapus") { Auth.removeAvatar() } },
    )
}

/** Konfirmasi keluar, dipakai di Profil dan Pengaturan. */
fun Actions.confirmSignOut() = confirm(
    "Keluar dari akun?",
    "Datamu aman di server. Masuk lagi dengan username dan password untuk memulihkannya di HP mana pun.",
    "Keluar",
) { Player.pause(); Auth.signOut() }

@Composable
fun ProfileScreen() {
    val a = LocalActions.current
    val session by Auth.session.collectAsState()
    val sync by Sync.state.collectAsState()
    val lib by Library.data.collectAsState()
    val avatar = rememberAvatarActions()
    val s = session ?: return

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = bottomInset())) {
        // ---------- Header ----------
        Row(
            Modifier.fillMaxWidth().padding(horizontal = PadX).padding(top = 8.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                "Profil",
                Modifier.weight(1f),
                fontSize = 30.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = (-0.8).sp,
            )
            IconBtn(Ico.Sliders, "Pengaturan", size = 44.dp, glass = true) { a.navigate("settings") }
        }

        // ---------- Hero ----------
        Box(
            Modifier.fillMaxWidth().drawBehind {
                drawRect(Brush.radialGradient(listOf(hl(.15f), Color.Transparent), center = Offset(size.width / 2, size.height * .3f), radius = size.width * .85f))
            }.padding(top = 10.dp, bottom = 4.dp),
        ) {
            Column(Modifier.fillMaxWidth().padding(horizontal = PadX), horizontalAlignment = Alignment.CenterHorizontally) {
                AvatarHero(avatar)
                Text(
                    "@${s.username}", Modifier.padding(top = 16.dp).staggerIn(1),
                    fontSize = 26.sp, fontWeight = FontWeight.Bold, letterSpacing = (-.7).sp, textAlign = TextAlign.Center,
                )
                Box(Modifier.staggerIn(2)) { SyncPill(sync) }
            }
        }

        // ---------- Statistik ----------
        Row(Modifier.padding(horizontal = PadX).padding(top = 22.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            StatTile(lib.song.size, "Favorit", Ico.Heart, 3, Modifier.weight(1f)) { a.navigate("favorites") }
            StatTile(lib.custom.size, "Playlist", Ico.Playlist, 4, Modifier.weight(1f)) { a.navigate("library/playlists") }
            StatTile(lib.recent.size, "Riwayat", Ico.Recent, 5, Modifier.weight(1f)) { a.navigate("recent") }
        }
        Text(
            "${lib.album.size} album · ${lib.artist.size} artis tersimpan",
            Modifier.fillMaxWidth().padding(top = 12.dp).staggerIn(6), color = Muted, fontSize = 13.sp, textAlign = TextAlign.Center,
        )

        // ---------- Akun ----------
        SettingsGroup("Akun", index = 6) {
            SettingsRow(Ico.Sliders, "Pengaturan", "Pemutaran, tampilan, data, dan lainnya") { a.navigate("settings") }
            SettingsDivider()
            SettingsRow(Ico.Camera, "Ganti foto profil", "Pilih dari galeri", onClick = avatar.pick)
            if (s.avatarVersion > 0) {
                SettingsDivider()
                SettingsRow(Ico.Trash, "Hapus foto profil", onClick = avatar.remove)
            }
            SettingsDivider()
            SettingsRow(Ico.SyncIc, "Sinkronkan sekarang", "Kirim dan ambil data terbaru dari akun") {
                Sync.syncNow(); a.toast("Menyinkronkan…")
            }
            SettingsDivider()
            SettingsRow(Ico.Logout, "Keluar", tint = Danger) { a.confirmSignOut() }
        }

        // ---------- Terakhir diputar ----------
        if (lib.recent.isNotEmpty()) {
            Box(Modifier.staggerIn(7)) { SectionHeader("Terakhir diputar") { a.navigate("recent") } }
            Rail(lib.recent.take(12))
        }
    }
}

@Composable
private fun AvatarHero(avatar: AvatarActions) {
    val rm by Settings.reduceMotion.collectAsState()
    val pop = remember { Animatable(if (Settings.reduceMotion.value) 1f else .6f) }
    LaunchedEffect(Unit) { pop.animateTo(1f, spring(dampingRatio = .55f, stiffness = Spring.StiffnessLow)) }
    val t = rememberInfiniteTransition(label = "ring")
    val angle by t.animateFloat(0f, 360f, infiniteRepeatable(tween(9000, easing = LinearEasing)), label = "ang")

    Box(
        Modifier.size(144.dp).graphicsLayer { scaleX = pop.value; scaleY = pop.value; alpha = pop.value.coerceIn(0f, 1f) },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier.fillMaxSize().drawBehind {
                val ring = Brush.sweepGradient(listOf(hl(0f), hl(.85f), hl(0f), hl(.25f), hl(0f)))
                rotate(if (rm) 0f else angle) {
                    drawCircle(ring, radius = size.minDimension / 2 - 2.dp.toPx(), style = Stroke(3.dp.toPx()))
                }
            },
        )
        UserAvatar(120.dp, Modifier.pressable(.96f, .96f, onClick = avatar.pick))
        if (avatar.busy) Box(Modifier.size(120.dp).clip(CircleShape).background(Color(0x99000000)), contentAlignment = Alignment.Center) {
            CircularProgressIndicator(Modifier.size(30.dp), color = Color.White, strokeWidth = 2.5.dp)
        }
        Box(
            Modifier.align(Alignment.BottomEnd).padding(10.dp).size(38.dp)
                .pressable(.85f, .85f, onClick = avatar.pick)
                .clip(CircleShape).background(Brush.verticalGradient(listOf(Fg, Fg2))),
            contentAlignment = Alignment.Center,
        ) { Icon(Ico.Camera, "Ganti foto profil", Modifier.size(19.dp), tint = Ink) }
    }
}

@Composable
private fun SyncPill(state: Sync.State) {
    val t = rememberInfiniteTransition(label = "dot")
    val pulse by t.animateFloat(1f, .25f, infiniteRepeatable(tween(700), RepeatMode.Reverse), label = "pulse")
    val shape = RoundedCornerShape(99.dp)
    Row(
        Modifier.padding(top = 12.dp).liquid(shape).padding(horizontal = 15.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier.size(8.dp).graphicsLayer { alpha = if (state == Sync.State.Syncing) pulse else 1f }
                .clip(CircleShape).background(if (state == Sync.State.Offline) Muted else Hi),
        )
        Spacer(Modifier.width(9.dp))
        Crossfade(state, label = "syncLabel") {
            Text(
                when (it) {
                    Sync.State.Idle -> "Tersinkron dengan akun"
                    Sync.State.Syncing -> "Menyinkronkan…"
                    Sync.State.Offline -> "Menunggu koneksi"
                },
                color = Text2, fontSize = 13.sp,
            )
        }
    }
}

@Composable
private fun StatTile(value: Int, label: String, icon: ImageVector, index: Int, modifier: Modifier, onClick: () -> Unit) {
    // Angka berhitung naik dari 0 saat halaman dibuka (dilewati bila "Kurangi gerakan" aktif).
    var target by remember { mutableIntStateOf(if (Settings.reduceMotion.value) value else 0) }
    LaunchedEffect(value) { target = value }
    val n by animateIntAsState(target, tween(if (Settings.reduceMotion.value) 0 else 900, easing = FastOutSlowInEasing), label = "count")
    val shape = RoundedCornerShape(22.dp)
    Column(
        modifier.staggerIn(index).pressable(.96f, .96f, onClick = onClick).liquid(shape).padding(vertical = 16.dp, horizontal = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(icon, null, Modifier.size(20.dp), tint = Text2)
        Text("$n", Modifier.padding(top = 8.dp), fontSize = 26.sp, fontWeight = FontWeight.Bold, letterSpacing = (-.6).sp)
        Text(label, color = Text2, fontSize = 12.5.sp)
    }
}
