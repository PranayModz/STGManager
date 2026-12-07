package com.pranay.stgmanager.reminder

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.*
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner

@Composable
fun AutomaticAlarmPermissionSetup(
    forceShow: Boolean = false,
    onClose: () -> Unit = {}
) {

    val context = LocalContext.current

    val lifecycleOwner = LocalLifecycleOwner.current

    val manager = AlarmPermissionManager

    val prefs = remember {
        context.getSharedPreferences(
            "stg_permission_setup",
            android.content.Context.MODE_PRIVATE
        )
    }

    var notifications by remember {
        mutableStateOf(
            manager.notificationsAllowed(context)
        )
    }

    var exactAlarms by remember {
        mutableStateOf(
            manager.exactAlarmsAllowed(context)
        )
    }

    var fullScreen by remember {
        mutableStateOf(
            manager.fullScreenAllowed(context)
        )
    }

    var battery by remember {
        mutableStateOf(
            manager.batteryUnrestricted(context)
        )
    }

    val xiaomi = remember {
        manager.isXiaomiDevice()
    }

    var deviceSetupDone by remember {
        mutableStateOf(
            prefs.getBoolean(
                "device_setup_done",
                false
            )
        )
    }

    var skipped by remember {
        mutableStateOf(false)
    }

    fun refresh() {

        notifications =
            manager.notificationsAllowed(context)

        exactAlarms =
            manager.exactAlarmsAllowed(context)

        fullScreen =
            manager.fullScreenAllowed(context)

        battery =
            manager.batteryUnrestricted(context)
    }

    val notificationLauncher =
        rememberLauncherForActivityResult(
            ActivityResultContracts.RequestPermission()
        ) {
            refresh()
        }

    fun requestNotifications() {

        if (Build.VERSION.SDK_INT >= 33 &&
            !prefs.getBoolean(
                "notification_requested",
                false
            )
        ) {

            prefs.edit()
                .putBoolean(
                    "notification_requested",
                    true
                )
                .apply()

            notificationLauncher.launch(
                Manifest.permission.POST_NOTIFICATIONS
            )

        } else {

            manager.requestNotificationSettings(
                context
            )
        }
    }

    DisposableEffect(lifecycleOwner) {

        val observer = LifecycleEventObserver { _, event ->

            if (event == Lifecycle.Event.ON_RESUME) {
                refresh()
            }
        }

        lifecycleOwner.lifecycle.addObserver(observer)

        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    val coreReady =
        notifications && exactAlarms && fullScreen

    val show = !skipped && (
        forceShow ||
        !coreReady ||
        (xiaomi && !deviceSetupDone)
    )

    if (show) {

        Dialog(
            onDismissRequest = {},
            properties = DialogProperties(
                dismissOnBackPress = false,
                dismissOnClickOutside = false,
                usePlatformDefaultWidth = false
            )
        ) {

            Surface(
                modifier = Modifier
                    .fillMaxWidth(0.93f)
                    .fillMaxHeight(0.88f),

                shape = RoundedCornerShape(28.dp),

                color = Color(0xFF111425),

                contentColor = Color.White
            ) {

                Column(
                    Modifier.padding(20.dp)
                ) {

                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .verticalScroll(
                                rememberScrollState()
                            ),

                        horizontalAlignment =
                            Alignment.CenterHorizontally,

                        verticalArrangement =
                            Arrangement.spacedBy(12.dp)
                    ) {

                        Icon(
                            Icons.Default.Security,
                            contentDescription = null,
                            tint = Color(0xFFA78BFA),
                            modifier = Modifier.size(58.dp)
                        )

                        Text(
                            "Alarm Permission Setup",
                            fontSize = 24.sp,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center
                        )

                        Text(
                            "Enable access for reliable reminders and lock screen alarms.",
                            color = Color(0xFF9CA3AF),
                            fontSize = 13.sp,
                            textAlign = TextAlign.Center
                        )

                        LinearProgressIndicator(
                            progress = {
                                listOf(
                                    notifications,
                                    exactAlarms,
                                    fullScreen
                                ).count { it } / 3f
                            },
                            modifier = Modifier.fillMaxWidth(),
                            color = Color(0xFFA78BFA)
                        )

                        PermissionSetupItem(
                            title = "Notifications",
                            description =
                                "Receive task and sleep reminders",
                            granted = notifications,
                            onRequest = {
                                requestNotifications()
                            }
                        )

                        PermissionSetupItem(
                            title = "Exact Alarms",
                            description =
                                "Ring at your scheduled time",
                            granted = exactAlarms,
                            onRequest = {
                                manager.requestExactAlarm(context)
                            }
                        )

                        PermissionSetupItem(
                            title = "Full Screen Alarms",
                            description =
                                "Show alarms on the lock screen",
                            granted = fullScreen,
                            onRequest = {
                                manager.requestFullScreen(context)
                            }
                        )

                        PermissionSetupItem(
                            title = "Battery Optimization",
                            description =
                                "Optional background reliability setting",
                            granted = battery,
                            onRequest = {
                                manager.requestBatterySettings(
                                    context
                                )
                            }
                        )

                        if (xiaomi) {

                            Card(
                                colors = CardDefaults.cardColors(
                                    containerColor =
                                        Color(0xFF24273D)
                                ),
                                modifier = Modifier.fillMaxWidth()
                            ) {

                                Column(
                                    Modifier.padding(14.dp),
                                    verticalArrangement =
                                        Arrangement.spacedBy(8.dp)
                                ) {

                                    Text(
                                        "Redmi / Xiaomi Setup",
                                        fontWeight = FontWeight.Bold,
                                        color = Color(0xFFA78BFA)
                                    )

                                    Text(
                                        "Allow Show on Lock Screen, background pop-up windows and background autostart wherever available.",
                                        fontSize = 12.sp
                                    )

                                    OutlinedButton(
                                        modifier =
                                            Modifier.fillMaxWidth(),
                                        onClick = {
                                            manager.openAppInfo(
                                                context
                                            )
                                        }
                                    ) {
                                        Text("Open Device Permissions")
                                    }

                                    Row(
                                        verticalAlignment =
                                            Alignment.CenterVertically
                                    ) {

                                        Checkbox(
                                            checked = deviceSetupDone,

                                            onCheckedChange = {

                                                deviceSetupDone = it

                                                prefs.edit()
                                                    .putBoolean(
                                                        "device_setup_done",
                                                        it
                                                    )
                                                    .apply()
                                            }
                                        )

                                        Text(
                                            "I have checked device permissions",
                                            fontSize = 12.sp
                                        )
                                    }
                                }
                            }
                        }
                    }

                    Spacer(Modifier.height(12.dp))

                    Button(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp),

                        onClick = {

                            when {

                                !notifications ->
                                    requestNotifications()

                                !exactAlarms ->
                                    manager.requestExactAlarm(context)

                                !fullScreen ->
                                    manager.requestFullScreen(context)

                                xiaomi && !deviceSetupDone ->
                                    manager.openAppInfo(context)

                                else -> {
                                    skipped = true
                                    onClose()
                                }
                            }
                        }
                    ) {

                        Text(
                            if (
                                coreReady &&
                                (!xiaomi || deviceSetupDone)
                            )
                                "Finish Setup"
                            else
                                "Continue Setup"
                        )
                    }

                    TextButton(
                        modifier = Modifier.fillMaxWidth(),

                        onClick = {

                            skipped = true

                            onClose()
                        }
                    ) {

                        Text("Set Up Later")
                    }
                }
            }
        }
    }
}

@Composable
private fun PermissionSetupItem(
    title: String,
    description: String,
    granted: Boolean,
    onRequest: () -> Unit
) {

    Card(
        modifier = Modifier.fillMaxWidth(),

        colors = CardDefaults.cardColors(
            containerColor = Color(0xFF24273D)
        ),

        shape = RoundedCornerShape(16.dp)
    ) {

        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement =
                Arrangement.spacedBy(8.dp)
        ) {

            Row(
                verticalAlignment =
                    Alignment.CenterVertically
            ) {

                Icon(
                    if (granted)
                        Icons.Default.CheckCircle
                    else
                        Icons.Default.Warning,

                    contentDescription = null,

                    tint = if (granted)
                        Color(0xFF34D399)
                    else
                        Color(0xFFFBBF24)
                )

                Spacer(Modifier.width(10.dp))

                Column(
                    Modifier.weight(1f)
                ) {

                    Text(
                        title,
                        color = Color.White,
                        fontWeight = FontWeight.Bold
                    )

                    Text(
                        description,
                        color = Color(0xFF9CA3AF),
                        fontSize = 11.sp
                    )
                }
            }

            if (granted) {

                Text(
                    "Allowed",
                    color = Color(0xFF34D399),
                    fontSize = 12.sp
                )

            } else {

                OutlinedButton(
                    onClick = onRequest,
                    modifier = Modifier.fillMaxWidth()
                ) {

                    Text("Allow Access")
                }
            }
        }
    }
}
