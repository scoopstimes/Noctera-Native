package com.januplatforms.noctera.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.imageLoader
import com.januplatforms.noctera.R
import com.januplatforms.noctera.data.Auth
import com.januplatforms.noctera.data.Library
import com.januplatforms.noctera.data.Settings
import com.januplatforms.noctera.data.Sync
import com.januplatforms.noctera.player.Player
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private const val IgUrl = "https://instagram.com/januaradhin"
private const val TiktokUrl = "https://tiktok.com/@janumengakuwni"
private const val DonateUrl = "https://januplatforms.netlify.app/donasi"

/** Pengaturan: [section] null = menu utama, selain itu salah satu submenu. */
@Composable
fun SettingsScreen(section: String?) {
    when (section) {
        "akun" -> AccountSettings()
        "pemutaran" -> PlaybackSettings()
        "tampilan" -> AppearanceSettings()
        "data" -> DataSettings()
        "tentang" -> AboutSettings()
        else -> SettingsHome()
    }
}

@Composable
private fun SettingsPage(title: String, note: String, content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottomPad())) {
        PageHead(title, note)
        content()
    }
}

// ---------- Menu utama ----------
@Composable
private fun SettingsHome() {
    val a = LocalActions.current
    val session by Auth.session.collectAsState()
    val sync by Sync.state.collectAsState()
    val calls by Player.playDuringCallsFlow.collectAsState()
    val reduce by Settings.reduceMotion.collectAsState()

    SettingsPage("Pengaturan", "Atur aplikasi sesuai caramu mendengarkan.") {
        session?.let { s ->
            val shape = RoundedCornerShape(26.dp)
            Row(
                Modifier.padding(horizontal = PadX).fillMaxWidth().staggerIn(1).pressable(.98f, .98f) { a.navigate("profile") }
                    .liquid(shape).padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                UserAvatar(58.dp)
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Text("@${s.username}", fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
                    Text("Lihat dan kelola profil", color = Text2, fontSize = 13.5.sp)
                }
                androidx.compose.material3.Icon(Ico.Chevron, null, Modifier.size(20.dp), tint = Muted)
            }
        }
        SettingsGroup(index = 2) {
            SettingsRow(Ico.Lock, "Akun & keamanan", "Foto profil, password, keluar") { a.navigate("settings/akun") }
            SettingsDivider()
            SettingsRow(Ico.Headphones, "Pemutaran", if (calls) "Tetap putar saat telepon" else "Ikut audio focus sistem") { a.navigate("settings/pemutaran") }
            SettingsDivider()
            SettingsRow(Ico.Discover, "Tampilan & animasi", if (reduce) "Gerakan dikurangi" else "Gerakan penuh") { a.navigate("settings/tampilan") }
            SettingsDivider()
            SettingsRow(
                Ico.SyncIc, "Sinkronisasi & data",
                when (sync) { Sync.State.Idle -> "Tersinkron"; Sync.State.Syncing -> "Menyinkronkan…"; Sync.State.Offline -> "Menunggu koneksi" },
            ) { a.navigate("settings/data") }
        }
        SettingsGroup(index = 3) {
            SettingsRow(Ico.Info, "Tentang", "Versi, lisensi, kode sumber") { a.navigate("settings/tentang") }
        }
    }
}

// ---------- Akun & keamanan ----------
@Composable
private fun AccountSettings() {
    val a = LocalActions.current
    val s by Auth.session.collectAsState()
    val avatar = rememberAvatarActions()
    var pwDialog by remember { mutableStateOf(false) }

    SettingsPage("Akun & keamanan", "Kelola identitas dan akses akunmu.") {
        SettingsGroup("Profil", 1) {
            SettingsRow(Ico.Artist, "Username", "@${s?.username.orEmpty()}", trailing = { Text("Tetap", color = Muted, fontSize = 13.sp) })
            SettingsDivider()
            SettingsRow(Ico.Camera, "Ganti foto profil", "Pilih dari galeri", onClick = avatar.pick)
            if ((s?.avatarVersion ?: 0L) > 0L) {
                SettingsDivider()
                SettingsRow(Ico.Trash, "Hapus foto profil", onClick = avatar.remove)
            }
        }
        SettingsGroup("Keamanan", 2) {
            SettingsRow(Ico.Lock, "Ubah password", "Gunakan minimal 6 karakter") { pwDialog = true }
        }
        SettingsGroup(index = 3) {
            SettingsRow(Ico.Logout, "Keluar", "Datamu tetap tersimpan di akun", tint = Danger) { a.confirmSignOut() }
        }
    }
    if (pwDialog) PasswordDialog { pwDialog = false }
}

@Composable
private fun PasswordDialog(dismiss: () -> Unit) {
    val a = LocalActions.current
    val scope = rememberCoroutineScope()
    var p1 by remember { mutableStateOf("") }
    var p2 by remember { mutableStateOf("") }
    var show by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    val vt = if (show) VisualTransformation.None else PasswordVisualTransformation()
    val kb = KeyboardOptions(keyboardType = KeyboardType.Password)

    fun submit() {
        when {
            p1.length < 6 -> error = "Password minimal 6 karakter."
            p1 != p2 -> error = "Konfirmasi password tidak sama."
            else -> {
                busy = true; error = null
                scope.launch {
                    try {
                        Auth.changePassword(p1); a.toast("Password diperbarui"); dismiss()
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        error = e.message ?: "Gagal mengubah password."
                    } finally {
                        busy = false
                    }
                }
            }
        }
    }

    AlertDialog(
        onDismissRequest = { if (!busy) dismiss() },
        title = { Text("Ubah password") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(p1, { p1 = it; error = null }, singleLine = true, label = { Text("Password baru") }, visualTransformation = vt, keyboardOptions = kb)
                OutlinedTextField(p2, { p2 = it; error = null }, singleLine = true, label = { Text("Ulangi password baru") }, visualTransformation = vt, keyboardOptions = kb)
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(error ?: "", Modifier.weight(1f), color = Danger, fontSize = 13.sp)
                    TextButton(onClick = { show = !show }) { Text(if (show) "Sembunyikan" else "Tampilkan", color = Text2) }
                }
            }
        },
        confirmButton = { TextButton(enabled = !busy && p1.isNotEmpty() && p2.isNotEmpty(), onClick = { submit() }) { Text(if (busy) "Menyimpan…" else "Simpan") } },
        dismissButton = { TextButton(enabled = !busy, onClick = dismiss) { Text("Batal") } },
    )
}

// ---------- Pemutaran ----------
@Composable
private fun PlaybackSettings() {
    val calls by Player.playDuringCallsFlow.collectAsState()
    val unplug by Settings.pauseOnUnplug.collectAsState()
    val quality by Settings.quality.collectAsState()
    val sleepEnd by Player.sleepEnd.collectAsState()

    SettingsPage("Pemutaran", "Suara, kualitas, dan waktu tidur.") {
        SettingsGroup("Suara", 1) {
            SwitchRow(Ico.Volume, "Tetap putar saat telepon", "Abaikan audio focus: lagu tetap bunyi di atas suara telepon.", calls) { Player.setPlayDuringCalls(it) }
            SettingsDivider()
            SwitchRow(Ico.Headphones, "Jeda saat headset dicabut", "Cegah lagu berbunyi keras di speaker secara tiba-tiba.", unplug) {
                Settings.setPauseOnUnplug(it); Player.applyPauseOnUnplug(it)
            }
        }
        SettingsGroup("Kualitas audio", 2) {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Segmented(listOf("Otomatis", "Hemat data", "Tinggi"), quality) { Settings.setQuality(it) }
                Text(
                    when (quality) {
                        1 -> "Bitrate rendah, hemat kuota. Cocok untuk jaringan lambat."
                        2 -> "Bitrate tertinggi yang tersedia. Memakai lebih banyak kuota."
                        else -> "Dipilih otomatis oleh sumber audio."
                    } + " Berlaku mulai lagu berikutnya.",
                    color = Text2, fontSize = 13.sp, lineHeight = 17.sp,
                )
            }
        }
        SettingsGroup("Waktu tidur", 3) {
            SettingsRow(
                Ico.Moon, "Jeda otomatis",
                if (sleepEnd > 0) "Berhenti pukul ${SimpleDateFormat("HH:mm", Locale("id")).format(Date(sleepEnd))}" else "Tidak aktif",
            )
            FlowRow(
                Modifier.padding(start = 14.dp, end = 14.dp, bottom = 14.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                listOf(15, 30, 45, 60).forEach { m -> Chip("$m menit", false) { Player.setSleep(m) } }
                Chip("Matikan", sleepEnd == 0L) { Player.setSleep(0) }
            }
        }
    }
}

// ---------- Tampilan & animasi ----------
@Composable
private fun AppearanceSettings() {
    val reduce by Settings.reduceMotion.collectAsState()
    val spin by Settings.spinCover.collectAsState()
    val haptics by Settings.haptics.collectAsState()
    val themeMode by Settings.theme.collectAsState()

    SettingsPage("Tampilan & animasi", "Sesuaikan gerak dan nuansa aplikasi.") {
        SettingsGroup("Animasi", 1) {
            SwitchRow(Ico.Sliders, "Kurangi gerakan", "Matikan animasi muncul bertahap, hitung naik, dan transisi halaman.", reduce) { Settings.setReduceMotion(it) }
            SettingsDivider()
            SwitchRow(Ico.Album, "Cover berputar", "Putar cover di mini player dan layar lirik saat lagu diputar.", spin) { Settings.setSpinCover(it) }
        }
        SettingsGroup("Sentuhan", 2) {
            SwitchRow(Ico.Sliders, "Getaran halus", "Getar tipis setiap kali menekan tombol.", haptics) { Settings.setHaptics(it) }
        }
        SettingsGroup("Tema", 3) {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                // Urutan tampilan: Gelap, Terang, Sistem  <->  nilai simpanan: 2, 1, 0
                val shown = when (themeMode) { 2 -> 0; 1 -> 1; else -> 2 }
                Segmented(listOf("Gelap", "Terang", "Sistem"), shown) { Settings.setTheme(when (it) { 0 -> 2; 1 -> 1; else -> 0 }) }
                Text(
                    when (themeMode) {
                        1 -> "Latar terang dengan permukaan putih. Layar pemutar tetap gelap."
                        0 -> "Mengikuti pengaturan gelap/terang di perangkat."
                        else -> "Gelap monokrom, sama seperti versi web."
                    },
                    color = Text2, fontSize = 13.sp,
                )
            }
        }
        SettingsGroup("Pratinjau", 4) {
            Row(Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("Rasakan efek tekan dan pantulannya.", Modifier.weight(1f), color = Text2, fontSize = 13.5.sp)
                LyButton("Coba tekan", ghost = true) {}
            }
        }
    }
}

// ---------- Sinkronisasi & data ----------
@Composable
private fun DataSettings() {
    val a = LocalActions.current
    val ctx = LocalContext.current
    val sync by Sync.state.collectAsState()
    val lib by Library.data.collectAsState()
    var cache by remember { mutableLongStateOf(ctx.imageLoader.diskCache?.size ?: 0L) }

    SettingsPage("Sinkronisasi & data", "Data akun dan penyimpanan di perangkat ini.") {
        SettingsGroup("Akun", 1) {
            SettingsRow(
                Ico.SyncIc, "Sinkronkan sekarang",
                when (sync) { Sync.State.Idle -> "Tersinkron dengan akun"; Sync.State.Syncing -> "Sedang menyinkronkan…"; Sync.State.Offline -> "Belum tersinkron, dicoba lagi otomatis" },
            ) { Sync.syncNow(); a.toast("Menyinkronkan…") }
            SettingsDivider()
            SettingsRow(Ico.Info, "Yang disinkronkan", "Favorit, playlist buatan sendiri, riwayat putar dan pencarian, serta antrean terakhir.")
        }
        SettingsGroup("Pembersihan", 2) {
            SettingsRow(Ico.Search, "Hapus riwayat pencarian", "${lib.searches.size} pencarian tersimpan") {
                if (lib.searches.isEmpty()) a.toast("Riwayat pencarian sudah kosong")
                else a.confirm("Hapus riwayat pencarian?", "Riwayat pencarian di akunmu akan dikosongkan.", "Hapus") { Library.forgetSearches(); a.toast("Riwayat pencarian dihapus") }
            }
            SettingsDivider()
            SettingsRow(Ico.Recent, "Hapus riwayat putar", "${lib.recent.size} lagu terakhir diputar") {
                if (lib.recent.isEmpty()) a.toast("Riwayat putar sudah kosong")
                else a.confirm("Hapus riwayat putar?", "Daftar “Terakhir diputar” di akunmu akan dikosongkan.", "Hapus") { Library.forgetRecent(); a.toast("Riwayat putar dihapus") }
            }
            SettingsDivider()
            SettingsRow(Ico.Trash, "Kosongkan cache gambar", "%.1f MB dipakai di perangkat ini".format(Locale("id"), cache / 1_048_576.0)) {
                ctx.imageLoader.memoryCache?.clear()
                ctx.imageLoader.diskCache?.clear()
                cache = ctx.imageLoader.diskCache?.size ?: 0L
                a.toast("Cache gambar dikosongkan")
            }
        }
    }
}

// ---------- Tentang ----------
@Composable
private fun AboutSettings() {
    val a = LocalActions.current
    val ctx = LocalContext.current
    val uri = LocalUriHandler.current
    val version = remember { runCatching { ctx.packageManager.getPackageInfo(ctx.packageName, 0).versionName }.getOrNull() ?: "-" }

    val devPhotoId = remember { ctx.resources.getIdentifier("foto_profil_dev", "drawable", ctx.packageName) }
    val devBrandId = remember { ctx.resources.getIdentifier("logojanuplatforms", "drawable", ctx.packageName) }

    SettingsPage("Tentang", "") {
        Column(Modifier.fillMaxWidth().padding(horizontal = PadX).staggerIn(1), horizontalAlignment = Alignment.CenterHorizontally) {
            Image(
                painterResource(R.drawable.noctera_logo), null,
                Modifier.size(64.dp).clip(RoundedCornerShape(16.dp)).border(1.dp, Line, RoundedCornerShape(16.dp)),
                contentScale = ContentScale.Crop,
            )
            Spacer(Modifier.height(10.dp))
            Text("NOCTERA", fontSize = 32.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = (-0.5).sp)
            Text("Music", color = Text2, fontSize = 15.sp, letterSpacing = 4.sp)
            Text("Versi $version", Modifier.padding(top = 6.dp), color = Muted, fontSize = 13.sp, textAlign = TextAlign.Center)
        }

        Column(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = PadX)
                .padding(top = 20.dp)
                .staggerIn(2)
                .liquid(RoundedCornerShape(24.dp))
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Image(
                painterResource(if (devPhotoId != 0) devPhotoId else R.drawable.noctera_logo),
                "Foto profil pengembang",
                Modifier.size(82.dp).clip(CircleShape).border(1.5.dp, Color(0x4DFFFFFF), CircleShape),
                contentScale = ContentScale.Crop,
            )
            Spacer(Modifier.height(14.dp))
            Text(
                "Halo, aku adalah seorang siswa gapyear yang mengisi waktu luang untuk menciptakan aplikasi yang bermanfaat bagi banyak orang.",
                color = Fg,
                fontSize = 14.sp,
                lineHeight = 20.sp,
                textAlign = TextAlign.Center,
            )
            if (devBrandId != 0) {
                Spacer(Modifier.height(12.dp))
                Image(
                    painterResource(devBrandId),
                    "Janu Platforms",
                    Modifier.height(22.dp),
                    contentScale = ContentScale.Fit,
                )
            }
            Spacer(Modifier.height(16.dp))
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Box(
                    Modifier
                        .weight(1f)
                        .height(42.dp)
                        .glassLite(RoundedCornerShape(14.dp))
                        .pressable(.95f, .95f) { uri.openUri(IgUrl) },
                    contentAlignment = Alignment.Center,
                ) {
                    Text("Instagram", fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold, color = Fg)
                }
                Box(
                    Modifier
                        .weight(1f)
                        .height(42.dp)
                        .glassLite(RoundedCornerShape(14.dp))
                        .pressable(.95f, .95f) { uri.openUri(TiktokUrl) },
                    contentAlignment = Alignment.Center,
                ) {
                    Text("TikTok", fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold, color = Fg)
                }
            }
            Spacer(Modifier.height(10.dp))
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(46.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(Fg)
                    .pressable(.96f, .96f) { uri.openUri(DonateUrl) },
                contentAlignment = Alignment.Center,
            ) {
                Text("Traktir Donasi", fontSize = 14.5.sp, fontWeight = FontWeight.Bold, color = Ink)
            }
        }

        SettingsGroup("Informasi", 3) {
            SettingsRow(Ico.Info, "Lisensi", "GNU General Public License v3.0")
            SettingsDivider()
            SettingsRow(Ico.Lyrics, "Font", "Outfit — SIL Open Font License")
        }
        SettingsGroup("Pengembang", 4) {
            SettingsRow(Ico.Explore, "Diagnostik API", "Lihat respons asli dari server") { a.navigate("diagnostik") }
        }
    }
}
