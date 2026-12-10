package com.nulldpi.client.service

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import com.nulldpi.client.R
import com.nulldpi.client.core.AppState
import com.nulldpi.client.core.Prefs

/**
 * Chime played when the tunnel comes up, so a connection that finishes while the
 * phone is face-down is still noticed. `USAGE_NOTIFICATION_EVENT` lets it sound
 * even when the ringer is muted.
 */
object ConnectSound {
    /**
     * The player has to outlive this call. MediaPlayer plays on its native
     * side, but nothing else referenced it: with only the local variable and
     * the listener's own back-reference (a cycle the collector is free to
     * reclaim) the chime could be finalized and cut off mid-note.
     */
    private var playing: MediaPlayer? = null

    @Synchronized
    fun ping(context: Context) {
        if (!Prefs.connectSound) return
        // A second chime replaces the first rather than overlapping it.
        runCatching { playing?.release() }
        playing = null
        val player = MediaPlayer()
        playing = player
        runCatching {
            // Attributes must be set while the player is still idle: on a player
            // built by MediaPlayer.create() they are silently ignored, and the
            // chime then lands on a stream the device may have turned down.
            player.setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_NOTIFICATION_EVENT)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()
            )
            context.resources.openRawResourceFd(R.raw.connected).use { fd ->
                player.setDataSource(fd.fileDescriptor, fd.startOffset, fd.length)
            }
            player.setOnCompletionListener {
                it.release()
                if (playing === it) playing = null
            }
            player.setOnErrorListener { failed, what, extra ->
                failed.release()
                if (playing === failed) playing = null
                AppState.log("connect sound stopped: what=$what extra=$extra")
                true
            }
            player.prepare()
            player.start()
            AppState.log("connect chime started")
        }.onFailure {
            runCatching { player.release() }
            if (playing === player) playing = null
            AppState.log("connect sound failed: ${it.message ?: it.javaClass.simpleName}")
        }
    }
}
