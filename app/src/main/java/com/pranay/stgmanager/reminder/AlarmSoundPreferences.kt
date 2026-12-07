package com.pranay.stgmanager.reminder

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import java.io.File
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class AlarmSoundSettings(
    val mode: String = "default",
    val audioPath: String = "",
    val audioName: String = "",
    val volume: Int = 80,
    val vibration: Boolean = true
)

class AlarmSoundPreferences(context: Context) {

    private val app = context.applicationContext

    private val prefs = app.getSharedPreferences(
        "stg_alarm_sound",
        Context.MODE_PRIVATE
    )

    fun load(): AlarmSoundSettings {

        return AlarmSoundSettings(
            mode = prefs.getString(
                "mode", "default"
            ) ?: "default",

            audioPath = prefs.getString(
                "audio_path", ""
            ) ?: "",

            audioName = prefs.getString(
                "audio_name", ""
            ) ?: "",

            volume = prefs.getInt("volume", 80),

            vibration = prefs.getBoolean(
                "vibration", true
            )
        )
    }

    suspend fun save(settings: AlarmSoundSettings) =
        withContext(Dispatchers.IO) {

            check(
                prefs.edit()
                    .putString("mode", settings.mode)
                    .putString("audio_path", settings.audioPath)
                    .putString("audio_name", settings.audioName)
                    .putInt("volume", settings.volume)
                    .putBoolean("vibration", settings.vibration)
                    .commit()
            ) {
                "Unable to save alarm settings"
            }
        }

    suspend fun importAudio(uri: Uri): Pair<String, String> =
        withContext(Dispatchers.IO) {

            val name = app.contentResolver.query(
                uri,
                arrayOf(OpenableColumns.DISPLAY_NAME),
                null, null, null
            )?.use { cursor ->

                if (cursor.moveToFirst())
                    cursor.getString(0)
                else null

            } ?: "Custom Alarm"

            val folder = File(
                app.filesDir,
                "alarm_tones"
            ).apply {
                mkdirs()
            }

            val file = File(
                folder,
                UUID.randomUUID().toString() + ".audio"
            )

            try {

                val input = app.contentResolver
                    .openInputStream(uri)
                    ?: error("Unable to open audio file")

                input.use { source ->

                    file.outputStream().use { output ->

                        val buffer = ByteArray(8192)
                        var total = 0L

                        while (true) {

                            val count = source.read(buffer)

                            if (count == -1) break

                            total += count

                            require(total <= 30L * 1024 * 1024) {
                                "Audio file exceeds 30 MB"
                            }

                            output.write(buffer, 0, count)
                        }
                    }
                }

                require(file.length() > 0)

                Pair(file.absolutePath, name)

            } catch (e: Exception) {

                file.delete()
                throw e
            }
        }
}
