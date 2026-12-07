package com.pranay.stgmanager.reminder

import android.Manifest
import android.app.NotificationManager
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner

@Composable
fun AlarmPermissionCard() {

    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    val notificationManager = context.getSystemService(
        NotificationManager::class.java
    )

    var notifications by remember {

        mutableStateOf(
            notificationManager.areNotificationsEnabled()
        )
    }

    var exactAlarm by remember {

        mutableStateOf(
            ReminderScheduler.hasExactPermission(context)
        )
    }

    val launcher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) {
        notifications =
            notificationManager.areNotificationsEnabled()
    }

    DisposableEffect(lifecycleOwner) {

        val observer = LifecycleEventObserver { _, event ->

            if (event == Lifecycle.Event.ON_RESUME) {

                notifications =
                    notificationManager.areNotificationsEnabled()

                exactAlarm =
                    ReminderScheduler.hasExactPermission(context)
            }
        }

        lifecycleOwner.lifecycle.addObserver(observer)

        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(
            containerColor = Color(0xFF1D2037)
        )
    ) {

        Column(
            Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {

            Text(
                "Alarm Permissions",
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold
            )

            Text(
                if (notifications)
                    "Notifications: Allowed"
                else
                    "Notifications: Not allowed",
                color = if (notifications)
                    Color(0xFF34D399)
                else Color(0xFFFBBF24)
            )

            if (!notifications && Build.VERSION.SDK_INT >= 33) {

                OutlinedButton(
                    modifier = Modifier.fillMaxWidth(),
                    onClick = {
                        launcher.launch(
                            Manifest.permission.POST_NOTIFICATIONS
                        )
                    }
                ) {
                    Text("Allow Notifications")
                }
            }

            OutlinedButton(
                modifier = Modifier.fillMaxWidth(),
                onClick = {

                    val intent = Intent(
                        Settings.ACTION_APP_NOTIFICATION_SETTINGS
                    ).putExtra(
                        Settings.EXTRA_APP_PACKAGE,
                        context.packageName
                    )

                    runCatching {
                        context.startActivity(intent)
                    }
                }
            ) {
                Text("Notification Settings")
            }

            HorizontalDivider()

            Text(
                if (exactAlarm)
                    "Exact alarms: Allowed"
                else
                    "Exact alarms: Not allowed",
                color = if (exactAlarm)
                    Color(0xFF34D399)
                else Color(0xFFFBBF24)
            )

            if (!exactAlarm && Build.VERSION.SDK_INT >= 31) {

                Button(
                    modifier = Modifier.fillMaxWidth(),
                    onClick = {

                        val intent = Intent(
                            Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,
                            Uri.parse(
                                "package:${context.packageName}"
                            )
                        )

                        runCatching {
                            context.startActivity(intent)
                        }
                    }
                ) {
                    Text("Allow Exact Alarms")
                }

                Text(
                    "Without this permission, reminders may arrive late.",
                    fontSize = 12.sp,
                    color = Color(0xFF9CA3AF)
                )
            }
        }
    }
}
