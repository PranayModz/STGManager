package com.pranay.stgmanager.ui.settings

import com.pranay.stgmanager.reminder.FullScreenAlarmPermissionCard

import com.pranay.stgmanager.reminder.AlarmSoundSettingsCard

import com.pranay.stgmanager.reminder.AlarmPermissionCard

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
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
import com.pranay.stgmanager.data.repository.SchedulePreferences
import com.pranay.stgmanager.data.repository.SleepSettings
import com.pranay.stgmanager.ui.components.ClockField
import com.pranay.stgmanager.utils.TimeUtils
import kotlinx.coroutines.launch
import java.time.LocalTime

@Composable
fun PersonalSettingsScreen() {

    val context = com.pranay.stgmanager.ui.auth.workspaceContext()
    val scope = rememberCoroutineScope()

    val prefs = remember(context) {
        SchedulePreferences(context)
    }

    val saved by prefs.settings.collectAsState(
        initial = null
    )

    var enabled by remember { mutableStateOf(true) }
    var sleep by remember { mutableStateOf("23:00") }
    var wake by remember { mutableStateOf("07:00") }
    var message by remember { mutableStateOf("") }
    var saving by remember { mutableStateOf(false) }

    LaunchedEffect(saved) {
        saved?.let {
            enabled = it.enabled
            sleep = it.sleepTime
            wake = it.wakeTime
        }
    }

    val sleepMinute =
        LocalTime.parse(sleep).toSecondOfDay() / 60

    val wakeMinute =
        LocalTime.parse(wake).toSecondOfDay() / 60

    val duration =
        (wakeMinute - sleepMinute + 1440) % 1440

    if (saved == null) {

        Box(
            Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center
        ) {
            CircularProgressIndicator()
        }

        return
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {

        Text(
            "Settings",
            fontSize = 28.sp,
            fontWeight = FontWeight.Bold
        )

        Text(
            "Make your schedule work for you.",
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        BrandAboutCard()

        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surface
            )
        ) {

            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {

                Row(
                    verticalAlignment = Alignment.CenterVertically
                ) {

                    Icon(
                        Icons.Default.Bedtime,
                        null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(32.dp)
                    )

                    Spacer(Modifier.width(10.dp))

                    Column(Modifier.weight(1f)) {

                        Text(
                            "Sleep Protection",
                            fontWeight = FontWeight.Bold,
                            fontSize = 18.sp
                        )

                        Text(
                            "Avoid scheduling during sleep",
                            fontSize = 12.sp
                        )
                    }

                    Switch(
                        checked = enabled,
                        onCheckedChange = {
                            enabled = it
                            message = ""
                        }
                    )
                }

                HorizontalDivider()

                ClockField("Bedtime", sleep) {
                    sleep = it
                    message = ""
                }

                ClockField("Wake-up time", wake) {
                    wake = it
                    message = ""
                }

                Text(
                    "Sleeping window",
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Text(
                    TimeUtils.formatDuration(duration),
                    color = MaterialTheme.colorScheme.primary,
                    fontSize = 30.sp,
                    fontWeight = FontWeight.Bold
                )

                LinearProgressIndicator(
                    progress = { duration / 1440f },
                    modifier = Modifier.fillMaxWidth()
                )

                Text(
                    if (enabled)
                        "Smart suggestions will avoid this window."
                    else
                        "Sleep protection is turned off.",
                    fontSize = 13.sp
                )

                if (duration == 0) {
                    Text(
                        "Bedtime and wake-up time must be different.",
                        color = MaterialTheme.colorScheme.error
                    )
                }

                Button(
                    modifier = Modifier.fillMaxWidth(),
                    enabled = duration > 0 && !saving,
                    onClick = {

                        saving = true

                        scope.launch {

                            try {

                                prefs.save(
                                    SleepSettings(
                                        enabled, sleep, wake
                                    )
                                )

                                message = "Settings saved successfully"

                            } catch (e: Exception) {

                                message = "Unable to save settings"

                            } finally {
                                saving = false
                            }
                        }
                    }
                ) {

                    Icon(Icons.Default.Save, null)
                    Spacer(Modifier.width(8.dp))
                    Text(if (saving) "Saving..." else "Save Settings")
                }

                if (message.isNotEmpty()) {
                    Text(message)
                }
            }
        }

        com.pranay.stgmanager.ui.auth.OfflineAccountCard()

        com.pranay.stgmanager.ui.theme.AppearanceSettingsCard()

        com.pranay.stgmanager.reminder.AlarmPermissionCenterCard()

        AlarmSoundSettingsCard()

        BackupRestoreCard()

        

        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(18.dp)
        ) {

            Column(
                Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {

                Text(
                    "Smart Scheduling",
                    fontWeight = FontWeight.Bold
                )

                Text(
                    "Conflicts are detected before saving tasks. " +
                    "Suggested times never move existing tasks " +
                    "without your approval.",
                    fontSize = 13.sp
                )
            }
        }
    }
}
