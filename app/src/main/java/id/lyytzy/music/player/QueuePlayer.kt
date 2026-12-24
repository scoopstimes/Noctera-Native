package com.januplatforms.noctera.player

import androidx.media3.common.ForwardingPlayer
import androidx.media3.common.Player as M3Player
import androidx.media3.exoplayer.ExoPlayer

/**
 * ExoPlayer hanya memegang satu lagu; antrean dikelola [Player].
 * Pembungkus ini membuat tombol next/previous di notifikasi, layar kunci, dan headset
 * memanggil antrean kita.
 */
class QueuePlayer(player: ExoPlayer) : ForwardingPlayer(player) {
    override fun getAvailableCommands(): M3Player.Commands =
        super.getAvailableCommands().buildUpon()
            .addAll(
                M3Player.COMMAND_SEEK_TO_NEXT, M3Player.COMMAND_SEEK_TO_PREVIOUS,
                M3Player.COMMAND_SEEK_TO_NEXT_MEDIA_ITEM, M3Player.COMMAND_SEEK_TO_PREVIOUS_MEDIA_ITEM,
            ).build()

    override fun isCommandAvailable(command: Int) = availableCommands.contains(command)
    override fun hasNextMediaItem() = true
    override fun hasPreviousMediaItem() = true
    override fun seekToNext() = Player.next()
    override fun seekToNextMediaItem() = Player.next()
    override fun seekToPrevious() = Player.prev()
    override fun seekToPreviousMediaItem() = Player.prev()
}
