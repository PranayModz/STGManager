package com.pranay.stgmanager.reminder

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import java.io.File

@Composable
fun AlarmSoundSettingsCard() {

    val context = com.pranay.stgmanager.ui.auth.workspaceContext()

    val scope = rememberCoroutineScope()

    val preferences = remember(context) {
        AlarmSoundPreferences(context)
    }

    val audioPlayer = remember(context) {
        AlarmAudioPlayer(context.applicationContext)
    }

    var settings by remember {
        mutableStateOf(preferences.load())
    }

    var playing by remember {
        mutableStateOf(false)
    }

    var busy by remember {
        mutableStateOf(false)
    }

    var message by remember {
        mutableStateOf("")
    }

    DisposableEffect(Unit) {

        onDispose {
            audioPlayer.stop()
        }
    }

    val audioPicker =
        rememberLauncherForActivityResult(
            ActivityResultContracts.OpenDocument()
        ) { uri ->

            if (uri != null) {

                audioPlayer.stop()
                playing = false
                busy = true

                scope.launch {

                    try {

                        val result =
                            preferences.importAudio(uri)

                        settings = settings.copy(
                            mode = "custom",
                            audioPath = result.first,
                            audioName = result.second
                        )

                        message =
                            "Audio imported. Save to apply."

                    } catch (e: Exception) {

                        message =
                            e.message ?: "Unable to import audio"

                    } finally {

                        busy = false
                    }
                }
            }
        }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        )
    ) {

        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement =
                Arrangement.spacedBy(14.dp)
        ) {

            Row(
                verticalAlignment =
                    Alignment.CenterVertically
            ) {

                Icon(
                    Icons.Default.MusicNote,
                    contentDescription = null,
                    tint = Color(0xFFA78BFA),
                    modifier = Modifier.size(32.dp)
                )

                Spacer(Modifier.width(12.dp))

                Column {

                    Text(
                        "Alarm & Sound",
                        fontSize = 21.sp,
                        fontWeight = FontWeight.Bold
                    )

                    Text(
                        "Your tasks. Your sound.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 12.sp
                    )
                }
            }

            HorizontalDivider()

            val options = listOf(
                "default" to "Default Android Alarm",
                "custom" to "My Custom Tune",
                "silent" to "Silent Reminder"
            )

            options.forEach { (mode, label) ->

                Row(
                    verticalAlignment =
                        Alignment.CenterVertically
                ) {

                    RadioButton(
                        selected = settings.mode == mode,

                        enabled = !busy,

                        onClick = {

                            audioPlayer.stop()
                            playing = false

                            settings =
                                settings.copy(mode = mode)

                            message = ""
                        }
                    )

                    Text(label)
                }
            }

            if (settings.mode == "custom") {

                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(
                        containerColor = Color(0xFF292B43)
                    )
                ) {

                    Column(
                        Modifier.padding(14.dp),
                        verticalArrangement =
                            Arrangement.spacedBy(10.dp)
                    ) {

                        Text(
                            settings.audioName.ifBlank {
                                "No audio selected"
                            },
                            fontWeight = FontWeight.Bold
                        )

                        Text(
                            "MP3, WAV, M4A and supported audio",
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontSize = 11.sp
                        )

                        OutlinedButton(
                            modifier =
                                Modifier.fillMaxWidth(),

                            enabled = !busy,

                            onClick = {

                                audioPicker.launch(
                                    arrayOf("audio/*")
                                )
                            }
                        ) {

                            Icon(
                                Icons.Default.FolderOpen,
                                null
                            )

                            Spacer(Modifier.width(8.dp))

                            Text(
                                if (busy)
                                    "Please wait..."
                                else
                                    "Browse Audio Files"
                            )
                        }
                    }
                }
            }

            if (settings.mode != "silent") {

                OutlinedButton(
                    modifier = Modifier.fillMaxWidth(),

                    enabled = !busy && (
                        settings.mode != "custom" ||
                        File(settings.audioPath).isFile
                    ),

                    onClick = {

                        if (playing) {

                            audioPlayer.stop()
                            playing = false

                        } else {

                            message = ""

                            playing = audioPlayer.play(
                                settings = settings,

                                onFinished = {
                                    playing = false
                                },

                                onError = {
                                    playing = false
                                    message =
                                        "Unable to play this audio"
                                }
                            )
                        }
                    }
                ) {

                    Icon(
                        if (playing)
                            Icons.Default.Stop
                        else
                            Icons.Default.PlayArrow,
                        contentDescription = null
                    )

                    Spacer(Modifier.width(8.dp))

                    Text(
                        if (playing)
                            "Stop Preview"
                        else
                            "Play Preview"
                    )
                }

                HorizontalDivider()

                Row(
                    verticalAlignment =
                        Alignment.CenterVertically
                ) {

                    Icon(Icons.Default.VolumeUp, null)

                    Spacer(Modifier.width(8.dp))

                    Text(
                        "Alarm Volume",
                        modifier = Modifier.weight(1f)
                    )

                    Text(
                        "${settings.volume}%",
                        color = Color(0xFFA78BFA),
                        fontWeight = FontWeight.Bold
                    )
                }

                Slider(
                    value = settings.volume.toFloat(),

                    onValueChange = {

                        audioPlayer.stop()
                        playing = false

                        settings = settings.copy(
                            volume = it.toInt()
                        )
                    },

                    valueRange = 0f..100f,

                    steps = 19
                )

                Text(
                    "Volume is relative to your phone's alarm volume.",
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            HorizontalDivider()

            Row(
                verticalAlignment =
                    Alignment.CenterVertically
            ) {

                Icon(Icons.Default.Vibration, null)

                Spacer(Modifier.width(10.dp))

                Text(
                    "Enable Vibration",
                    modifier = Modifier.weight(1f)
                )

                Switch(
                    checked = settings.vibration,

                    onCheckedChange = {
                        settings = settings.copy(
                            vibration = it
                        )
                    }
                )
            }

            Button(
                modifier = Modifier.fillMaxWidth(),

                enabled = !busy && (
                    settings.mode != "custom" ||
                    File(settings.audioPath).isFile
                ),

                onClick = {

                    busy = true

                    scope.launch {

                        try {

                            preferences.save(settings)

                            message =
                                "Alarm settings saved successfully"

                        } catch (e: Exception) {

                            message = "Unable to save settings"

                        } finally {

                            busy = false
                        }
                    }
                }
            ) {

                Icon(Icons.Default.Save, null)

                Spacer(Modifier.width(8.dp))

                Text("Save Alarm Settings")
            }

            if (message.isNotBlank()) {

                Text(
                    message,
                    fontSize = 12.sp,
                    color = Color(0xFFA78BFA)
                )
            }
        }
    }
}
