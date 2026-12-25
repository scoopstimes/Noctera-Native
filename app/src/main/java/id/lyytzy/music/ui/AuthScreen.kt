package com.januplatforms.noctera.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.januplatforms.noctera.R
import com.januplatforms.noctera.data.Auth
import com.januplatforms.noctera.data.AvatarImage
import com.januplatforms.noctera.data.Config
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private val ErrorRed = Color(0xFFFF7A7A)
private val UserRule = Regex("^[A-Za-z0-9_.]{3,20}$")

/** Pintu masuk: belum login → daftar/masuk; baru daftar → foto profil (opsional); selebihnya → aplikasi. */
@Composable
fun AuthRoot(main: @Composable () -> Unit) {
    val session by Auth.session.collectAsState()
    val step by Auth.avatarStep.collectAsState()
    when {
        session == null -> AuthScreen()
        step -> AvatarStepScreen()
        else -> main()
    }
}

@Composable
private fun AuthShell(content: @Composable ColumnScope.() -> Unit) {
    CompositionLocalProvider(LocalContentColor provides Fg) {
        Box(Modifier.fillMaxSize().ambient()) {
            Column(
                Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().imePadding()
                    .verticalScroll(rememberScrollState()).padding(horizontal = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                content = content,
            )
        }
    }
}

@Composable
private fun AuthField(
    value: String, onChange: (String) -> Unit, label: String,
    password: Boolean = false, show: Boolean = false, onToggle: () -> Unit = {},
    ime: ImeAction = ImeAction.Next, onDone: () -> Unit = {},
) {
    val focus = LocalFocusManager.current
    OutlinedTextField(
        value, onChange, Modifier.fillMaxWidth(), label = { Text(label) }, singleLine = true,
        shape = RoundedCornerShape(16.dp),
        visualTransformation = if (password && !show) PasswordVisualTransformation() else VisualTransformation.None,
        keyboardOptions = KeyboardOptions(
            keyboardType = if (password) KeyboardType.Password else KeyboardType.Ascii,
            capitalization = KeyboardCapitalization.None, imeAction = ime,
        ),
        keyboardActions = KeyboardActions(onNext = { focus.moveFocus(FocusDirection.Down) }, onDone = { onDone() }),
        trailingIcon = if (password) {
            { IconButton(onClick = onToggle) { Icon(if (show) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility, "Tampilkan password", tint = Text2) } }
        } else null,
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = Fg, unfocusedBorderColor = Line,
            focusedLabelColor = Fg, unfocusedLabelColor = Text2, cursorColor = Fg,
            focusedContainerColor = Surface, unfocusedContainerColor = Surface,
        ),
    )
}

// ---------- Daftar / Masuk ----------
@Composable
fun AuthScreen() {
    val scope = rememberCoroutineScope()
    val focus = LocalFocusManager.current
    var register by rememberSaveable { mutableStateOf(true) }
    var username by rememberSaveable { mutableStateOf("") }
    var password by rememberSaveable { mutableStateOf("") }
    var confirm by rememberSaveable { mutableStateOf("") }
    var show by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val notice by Auth.notice.collectAsState()

    fun submit() {
        if (busy) return
        val u = username.trim()
        error = when {
            register && !UserRule.matches(u) -> "Username 3–20 karakter: huruf, angka, titik, atau garis bawah."
            register && password.length < 6 -> "Password minimal 6 karakter."
            register && password != confirm -> "Konfirmasi password tidak sama."
            u.isEmpty() || password.isEmpty() -> "Isi username dan password."
            else -> null
        }
        if (error != null) return
        focus.clearFocus()
        busy = true
        scope.launch {
            try {
                if (register) Auth.register(u, password) else Auth.login(u, password)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                error = e.message ?: "Gagal, coba lagi."
            } finally {
                busy = false
            }
        }
    }

    AuthShell {
        Spacer(Modifier.height(48.dp))
        Image(
            painterResource(R.drawable.noctera_logo), null,
            Modifier.size(88.dp).clip(RoundedCornerShape(22.dp)).border(1.dp, Line, RoundedCornerShape(22.dp)),
            contentScale = ContentScale.Crop,
        )
        Text("NOCTERA", Modifier.padding(top = 14.dp), fontSize = 28.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 2.sp)
        Text("Music", fontSize = 14.sp, fontWeight = FontWeight.Light, color = Text2, letterSpacing = 4.sp)
        Spacer(Modifier.height(32.dp))
        Text(if (register) "Buat akunmu" else "Masuk ke akunmu", fontSize = 24.sp, fontWeight = FontWeight.Bold)
        Text(
            if (register) "Riwayat, favorit, dan playlist tersimpan di akunmu — tetap ada walau ganti HP."
            else "Masuk untuk memulihkan riwayat, favorit, dan playlistmu.",
            Modifier.padding(top = 6.dp, bottom = 22.dp), color = Text2, textAlign = TextAlign.Center,
        )
        notice?.let { Text(it, Modifier.padding(bottom = 14.dp), color = Text2, textAlign = TextAlign.Center) }

        AuthField(username, { username = it.take(20) }, "Username")
        Spacer(Modifier.height(12.dp))
        AuthField(
            password, { password = it.take(72) }, "Password", password = true, show = show, onToggle = { show = !show },
            ime = if (register) ImeAction.Next else ImeAction.Done, onDone = ::submit,
        )
        if (register) {
            Spacer(Modifier.height(12.dp))
            AuthField(confirm, { confirm = it.take(72) }, "Ulangi password", password = true, show = show, onToggle = { show = !show }, ime = ImeAction.Done, onDone = ::submit)
        }
        error?.let { Text(it, Modifier.padding(top = 12.dp), color = ErrorRed, fontSize = 14.sp, textAlign = TextAlign.Center) }

        Spacer(Modifier.height(22.dp))
        LyButton(if (busy) "Memproses…" else if (register) "Daftar" else "Masuk", Modifier.fillMaxWidth(), enabled = !busy) { submit() }
        TextButton(onClick = { register = !register; error = null }, enabled = !busy, modifier = Modifier.padding(top = 8.dp)) {
            Text(if (register) "Sudah punya akun? Masuk" else "Belum punya akun? Daftar", color = Text2)
        }
        Spacer(Modifier.height(24.dp))
    }
}

// ---------- Foto profil setelah daftar (opsional) ----------
@Composable
fun AvatarStepScreen() {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val session by Auth.session.collectAsState()
    var picked by remember { mutableStateOf<ByteArray?>(null) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) scope.launch {
            val bytes = withContext(Dispatchers.IO) { AvatarImage.prepare(ctx, uri) }
            if (bytes == null) error = "Gambar tidak bisa dibaca, coba foto lain." else { picked = bytes; error = null }
        }
    }
    fun pick() = picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))

    val preview = remember(picked) { picked?.let { AvatarImage.toBitmap(it)?.asImageBitmap() } }

    AuthShell {
        Spacer(Modifier.height(64.dp))
        Text("Foto profil", fontSize = 26.sp, fontWeight = FontWeight.Bold)
        Text("Opsional — bisa ditambahkan atau diganti kapan saja.", Modifier.padding(top = 6.dp, bottom = 28.dp), color = Text2, textAlign = TextAlign.Center)

        Box(
            Modifier.size(160.dp).clip(CircleShape).background(Surface3).border(1.dp, Line, CircleShape).clickable(enabled = !busy) { pick() },
            contentAlignment = Alignment.Center,
        ) {
            if (preview != null) Image(preview, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            else Text(session?.username?.take(1)?.uppercase().orEmpty(), fontSize = 64.sp, fontWeight = FontWeight.Bold, color = Text2)
        }
        Text("@${session?.username.orEmpty()}", Modifier.padding(top = 16.dp), fontWeight = FontWeight.Medium, color = Text2)
        error?.let { Text(it, Modifier.padding(top = 12.dp), color = ErrorRed, fontSize = 14.sp, textAlign = TextAlign.Center) }

        Spacer(Modifier.height(32.dp))
        if (picked == null) {
            LyButton("Pilih foto", Modifier.fillMaxWidth(), icon = Ico.Plus, enabled = !busy) { pick() }
            TextButton(onClick = { Auth.finishAvatarStep() }, Modifier.padding(top = 8.dp)) { Text("Lewati dulu", color = Text2) }
        } else {
            LyButton(if (busy) "Menyimpan…" else "Simpan & lanjut", Modifier.fillMaxWidth(), enabled = !busy) {
                busy = true
                scope.launch {
                    try {
                        Auth.uploadAvatar(picked!!)
                        Auth.finishAvatarStep()
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        error = (e.message ?: "Gagal menyimpan foto.") + " Kamu bisa melewatinya dan mencoba lagi di Profil."
                    } finally {
                        busy = false
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
            LyButton("Ganti foto", Modifier.fillMaxWidth(), ghost = true, enabled = !busy) { pick() }
            TextButton(onClick = { Auth.finishAvatarStep() }, enabled = !busy, modifier = Modifier.padding(top = 8.dp)) { Text("Lewati", color = Text2) }
        }
        Spacer(Modifier.height(24.dp))
    }
}

// ---------- Avatar pengguna (dipakai di top bar & profil) ----------
@Composable
fun UserAvatar(size: Dp, modifier: Modifier = Modifier) {
    val ses = Auth.session.collectAsState().value ?: return
    val ctx = LocalContext.current
    Box(
        modifier.size(size).clip(CircleShape).background(Surface3).border(1.dp, Line, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        if (ses.avatarVersion > 0) {
            AsyncImage(
                model = ImageRequest.Builder(ctx)
                    .data(Auth.avatarUrl(ses))
                    .addHeader("apikey", Config.SUPABASE_ANON_KEY)
                    .addHeader("Authorization", "Bearer ${ses.accessToken}")
                    .crossfade(true).build(),
                contentDescription = "Foto profil", contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize(),
            )
        } else {
            Text(ses.username.take(1).uppercase(), fontSize = (size.value * .42f).sp, fontWeight = FontWeight.Bold, color = Text2)
        }
    }
}
