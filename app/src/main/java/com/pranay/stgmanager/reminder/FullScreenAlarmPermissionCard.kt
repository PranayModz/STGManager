package com.pranay.stgmanager.reminder

import android.app.NotificationManager
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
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
fun FullScreenAlarmPermissionCard() {

    val context = LocalContext.current

    val lifecycleOwner = LocalLifecycleOwner.current

    val manager = context.getSystemService(
        NotificationManager::class.java
    )

    fun allowed(): Boolean {

        return Build.VERSION.SDK_INT < 34 ||
            manager.canUseFullScreenIntent()
    }

    var permission by remember {
        mutableStateOf(allowed())
    }

    DisposableEffect(lifecycleOwner) {

        val observer = LifecycleEventObserver { _, event ->

            if (event == Lifecycle.Event.ON_RESUME) {
                permission = allowed()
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
            modifier = Modifier.padding(18.dp),

            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {

            Text(
                "Full Screen Alarm",
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold
            )

            Text(
                "Display alarms on your lock screen like a real clock.",
                color = Color(0xFF9CA3AF),
                fontSize = 13.sp
            )

            Text(
                if (permission)
                    "Full Screen Access: Allowed"
                else
                    "Full Screen Access: Not Allowed",

                color = if (permission)
                    Color(0xFF34D399)
                else
                    Color(0xFFFBBF24)
            )

            if (!permission && Build.VERSION.SDK_INT >= 34) {

                Button(
                    modifier = Modifier.fillMaxWidth(),

                    onClick = {

                        runCatching {

                            context.startActivity(
                                Intent(
                                    Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT,
                                    Uri.parse(
                                        "package:${context.packageName}"
                                    )
                                )
                            )
                        }
                    }
                ) {

                    Text("Allow Full Screen Alarms")
                }
            }
        }
    }
}
