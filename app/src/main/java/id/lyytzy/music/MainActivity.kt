package com.januplatforms.noctera

import android.Manifest
import android.content.ComponentName
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.google.common.util.concurrent.ListenableFuture
import com.januplatforms.noctera.data.Auth
import com.januplatforms.noctera.data.Library
import com.januplatforms.noctera.data.Settings
import com.januplatforms.noctera.data.Sync
import com.januplatforms.noctera.player.PlaybackService
import com.januplatforms.noctera.player.Player
import com.januplatforms.noctera.ui.App
import com.januplatforms.noctera.ui.LyytzyTheme

class MainActivity : ComponentActivity() {
    private var controller: ListenableFuture<MediaController>? = null

    private val notifPermission = registerForActivityResult(ActivityResultContracts.RequestPermission()) { }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        Settings.init(this)
        Library.init(this)
        Auth.init(this)
        Sync.init(this)
        Player.init(this)

        // Menyambung ke PlaybackService supaya Media3 menjalankannya sebagai foreground service
        // (notifikasi + playback di latar belakang) begitu lagu diputar.
        controller = MediaController.Builder(
            this,
            SessionToken(this, ComponentName(this, PlaybackService::class.java))
        ).buildAsync()

        if (Build.VERSION.SDK_INT >= 33) notifPermission.launch(Manifest.permission.POST_NOTIFICATIONS)

        setContent { LyytzyTheme { App() } }
    }

    override fun onStart() {
        super.onStart()
        Sync.refresh()   // ambil perubahan terbaru dari perangkat lain
    }

    override fun onDestroy() {
        controller?.let { MediaController.releaseFuture(it) }
        controller = null
        super.onDestroy()
    }
}
