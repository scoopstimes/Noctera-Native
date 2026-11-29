package id.lyytzy.music.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import id.lyytzy.music.data.Auth
import id.lyytzy.music.data.AvatarImage
import id.lyytzy.music.data.Sync
import id.lyytzy.music.player.Player
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun ProfileScreen() {
    val a = LocalActions.current
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val session by Auth.session.collectAsState()
    val sync by Sync.state.collectAsState()
    var busy by remember { mutableStateOf(false) }
    val s = session ?: return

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

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottomPad())) {
        PageHead("Profil", "Riwayat, favorit, dan playlist tersimpan di akun ini.")
        Column(Modifier.fillMaxWidth().padding(horizontal = PadX), horizontalAlignment = Alignment.CenterHorizontally) {
            UserAvatar(120.dp)
            Text("@${s.username}", Modifier.padding(top = 16.dp), fontSize = 22.sp, fontWeight = FontWeight.Bold)
            Text(
                when (sync) {
                    Sync.State.Idle -> "Tersinkron dengan akun"
                    Sync.State.Syncing -> "Menyinkronkan…"
                    Sync.State.Offline -> "Belum tersinkron — dicoba lagi otomatis"
                },
                Modifier.padding(top = 4.dp, bottom = 26.dp), color = Text2, fontSize = 14.sp, textAlign = TextAlign.Center,
            )
            LyButton("Ganti foto profil", Modifier.fillMaxWidth(), ghost = true, enabled = !busy) {
                picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
            }
            if (s.avatarVersion > 0) {
                Spacer(Modifier.height(10.dp))
                LyButton("Hapus foto profil", Modifier.fillMaxWidth(), ghost = true, enabled = !busy) {
                    run("Gagal menghapus foto.", "Foto profil dihapus") { Auth.removeAvatar() }
                }
            }
            Spacer(Modifier.height(10.dp))
            LyButton("Sinkronkan sekarang", Modifier.fillMaxWidth(), ghost = true, enabled = sync != Sync.State.Syncing) {
                Sync.syncNow(); a.toast("Menyinkronkan…")
            }
            Spacer(Modifier.height(10.dp))
            LyButton("Keluar", Modifier.fillMaxWidth(), ghost = true) {
                a.confirm(
                    "Keluar dari akun?",
                    "Datamu aman di server. Masuk lagi dengan username dan password untuk memulihkannya di HP mana pun.",
                    "Keluar",
                ) { Player.pause(); Auth.signOut() }
            }
        }
    }
}
