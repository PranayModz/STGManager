package com.pranay.stgmanager.reminder

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.RingtoneManager
import android.os.PowerManager
import java.io.File

class AlarmAudioPlayer(
    private val context: Context
) {

    private var player: MediaPlayer? = null

    fun play(
        settings: AlarmSoundSettings,
        loop: Boolean = false,
        onFinished: () -> Unit = {},
        onError: () -> Unit = {}
    ): Boolean {

        stop()

        if (settings.mode == "silent") {
            return false
        }

        val media = MediaPlayer()

        player = media

        return try {

            media.setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ALARM)
                    .setContentType(
                        AudioAttributes.CONTENT_TYPE_MUSIC
                    )
                    .build()
            )

            val customFile = File(settings.audioPath)

            if (
                settings.mode == "custom" &&
                customFile.isFile
            ) {

                media.setDataSource(
                    customFile.absolutePath
                )

            } else {

                val uri = RingtoneManager.getDefaultUri(
                    RingtoneManager.TYPE_ALARM
                )

                media.setDataSource(context, uri)
            }

            val volume =
                settings.volume.coerceIn(0, 100) / 100f

            media.setVolume(volume, volume)

            media.isLooping = loop

            media.setWakeMode(
                context,
                PowerManager.PARTIAL_WAKE_LOCK
            )

            media.setOnPreparedListener {

                if (player === it) {
                    it.start()
                }
            }

            media.setOnCompletionListener {

                stop()
                onFinished()
            }

            media.setOnErrorListener { _, _, _ ->

                stop()
                onError()
                true
            }

            media.prepareAsync()

            true

        } catch (e: Exception) {

            stop()
            onError()
            false
        }
    }

    fun stop() {

        player?.let {

            runCatching {
                it.stop()
            }

            runCatching {
                it.release()
            }
        }

        player = null
    }
}
