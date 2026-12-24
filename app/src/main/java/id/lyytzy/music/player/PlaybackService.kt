package com.januplatforms.noctera.player

import android.app.PendingIntent
import android.content.Intent
import androidx.media3.session.DefaultMediaNotificationProvider
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import com.januplatforms.noctera.MainActivity
import com.januplatforms.noctera.R

/**
 * Service foreground standar Media3: notifikasi media, kontrol layar kunci/Bluetooth,
 * dan playback tetap jalan di latar belakang. ExoPlayer dimiliki [Player] dan hanya dibungkus sesi di sini.
 */
class PlaybackService : MediaSessionService() {
    private var session: MediaSession? = null

    override fun onCreate() {
        super.onCreate()
        Player.init(this)
        setMediaNotificationProvider(DefaultMediaNotificationProvider(this).apply { setSmallIcon(R.drawable.ic_notif) })
        session = MediaSession.Builder(this, QueuePlayer(Player.exoPlayer))
            .setSessionActivity(
                PendingIntent.getActivity(
                    this, 0, Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
                    PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
                ),
            ).build()
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? = session

    override fun onTaskRemoved(rootIntent: Intent?) {
        // Geser app dari recents: berhenti hanya bila tidak sedang memutar.
        val p = Player.exoPlayer
        if (!p.playWhenReady || p.mediaItemCount == 0) stopSelf()
    }

    override fun onDestroy() {
        session?.release() // tidak melepas ExoPlayer; itu milik Player
        session = null
        super.onDestroy()
    }
}
