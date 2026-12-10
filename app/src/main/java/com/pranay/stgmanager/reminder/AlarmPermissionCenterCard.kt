package com.pranay.stgmanager.reminder

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun AlarmPermissionCenterCard() {

    var open by remember {
        mutableStateOf(false)
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        )
    ) {

        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement =
                Arrangement.spacedBy(12.dp)
        ) {

            Text(
                "Permission Center",
                fontSize = 21.sp,
                fontWeight = FontWeight.Bold
            )

            Text(
                "Manage all permissions required for reliable alarms.",
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Button(
                modifier = Modifier.fillMaxWidth(),
                onClick = {
                    open = true
                }
            ) {
                Text("Check All Alarm Permissions")
            }
        }
    }

    if (open) {

        AutomaticAlarmPermissionSetup(
            forceShow = true,
            onClose = {
                open = false
            }
        )
    }
}
